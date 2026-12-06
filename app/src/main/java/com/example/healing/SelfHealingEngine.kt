package com.example.healing

import android.os.Build
import com.example.ceo.CeoLanguageFormatter
import com.example.continuity.ResourceAutonomyMonitor
import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.HealingIncidentEntity
import com.example.data.preferences.CeoLanguage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.UUID

data class HealingIncident(
    val id: String,
    val component: String,
    val category: String = "RUNTIME",
    val errorMessage: String,
    val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
    val retryCount: Int,
    val maxRetries: Int = 3,
    val status: String, // DETECTED, RECOVERING, VERIFIED_RECOVERED, ESCALATED_FAILED
    val healthCheckVerified: Boolean = false,
    val recoveryAction: String = "",
    val romanUrduReport: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class DiagnosticSweepResult(
    val overallHealth: String, // HEALTHY, DEGRADED, CRITICAL
    val dbHealthy: Boolean,
    val freeStorageMb: Long,
    val freeHeapMb: Double,
    val unconfiguredEnabledApiSlots: List<String>,
    val activeFailedIncidents: Int,
    val verifiedRecoveredIncidents: Int,
    val summaryReport: String
)

/**
 * Self-Healing Engine:
 * - Persists every failure incident in Room (`healing_incidents`)
 * - Executes bounded retries with real exponential backoff (500ms -> 1000ms -> 2000ms)
 * - Enforces a genuine post-recovery health-check gate before marking VERIFIED_RECOVERED
 * - Escalates failures cleanly to ESCALATED_FAILED without fabricating recovery
 */
class SelfHealingEngine(
    private val dao: AetherDao,
    private val resourceMonitor: ResourceAutonomyMonitor? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val delayFn: suspend (Long) -> Unit = { ms -> delay(ms) }
) {

    private val _incidents = MutableStateFlow<List<HealingIncident>>(emptyList())
    val incidents: StateFlow<List<HealingIncident>> = _incidents.asStateFlow()

    private val _systemHealth = MutableStateFlow("HEALTHY")
    val systemHealth: StateFlow<String> = _systemHealth.asStateFlow()

    val persistedIncidents: Flow<List<HealingIncidentEntity>> = dao.observeHealingIncidents()

    @Volatile
    private var crashHandlerInstalled = false

    fun installGlobalCrashHandler() {
        if (crashHandlerInstalled) return
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                runBlocking(ioDispatcher) {
                    val entity = HealingIncidentEntity(
                        id = "crash_${UUID.randomUUID().toString().take(8)}",
                        component = "Thread:${thread.name}",
                        category = "CRASH",
                        severity = "CRITICAL",
                        errorMessage = "${throwable.javaClass.simpleName}: ${throwable.message ?: "Uncaught exception"}",
                        diagnosticDetails = throwable.stackTraceToString().take(800),
                        retryCount = 0,
                        maxRetries = 0,
                        backoffDelayMs = 0L,
                        status = "ESCALATED_FAILED",
                        recoveryAction = "Captured uncaught crash snapshot for next launch diagnostics.",
                        healthCheckVerified = false,
                        localizedReport = CeoLanguageFormatter.formatHealingReport(
                            language = CeoLanguage.URDU,
                            component = "Thread:${thread.name}",
                            errorMessage = throwable.message ?: throwable.javaClass.simpleName,
                            recovered = false,
                            attempts = 0
                        )
                    )
                    dao.upsertHealingIncident(entity)
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
        crashHandlerInstalled = true
    }

    suspend fun reportAndHeal(
        component: String,
        error: Throwable,
        severity: String = "MEDIUM",
        category: String = classifyErrorCategory(component, error),
        maxRetries: Int = 3,
        language: CeoLanguage = CeoLanguage.URDU,
        recoveryActionDescription: String = "Exponential backoff retry + state/resource verification",
        recoveryAction: suspend (attempt: Int) -> Boolean = { true },
        healthCheck: suspend () -> Boolean = { runCatching { dao.getAgentsOnce(); true }.getOrDefault(false) }
    ): HealingIncident = withContext(ioDispatcher) {
        val errorMessage = (error.localizedMessage ?: error.message ?: error.javaClass.simpleName)
            .ifBlank { error.javaClass.simpleName }
        val incidentId = "inc_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()

        val initialEntity = HealingIncidentEntity(
            id = incidentId,
            component = component,
            category = category,
            severity = severity,
            errorMessage = errorMessage,
            diagnosticDetails = error.stackTraceToString().take(600),
            retryCount = 0,
            maxRetries = maxRetries.coerceAtLeast(1),
            backoffDelayMs = 0L,
            status = "DETECTED",
            recoveryAction = recoveryActionDescription,
            healthCheckVerified = false,
            localizedReport = CeoLanguageFormatter.formatHealingReport(
                language = language,
                component = component,
                errorMessage = errorMessage,
                recovered = false,
                attempts = 0
            ),
            createdAt = now
        )
        dao.upsertHealingIncident(initialEntity)
        updateInMemoryIncident(initialEntity.toDomain())

        var recovered = false
        var verified = false
        var attempts = 0
        var totalBackoffMs = 0L
        var lastAttemptError = errorMessage

        val boundedMax = maxRetries.coerceIn(1, 5)
        for (attempt in 1..boundedMax) {
            attempts = attempt
            val backoffMs = 500L shl (attempt - 1) // 500ms, 1000ms, 2000ms...
            totalBackoffMs += backoffMs
            delayFn(backoffMs)

            val recoveringEntity = initialEntity.copy(
                retryCount = attempt,
                backoffDelayMs = totalBackoffMs,
                status = "RECOVERING"
            )
            dao.upsertHealingIncident(recoveringEntity)
            updateInMemoryIncident(recoveringEntity.toDomain())

            val actionOk = runCatching { recoveryAction(attempt) }.getOrElse { ex ->
                lastAttemptError = ex.message ?: ex.javaClass.simpleName
                false
            }
            if (actionOk) {
                val healthOk = runCatching { healthCheck() }.getOrElse { ex ->
                    lastAttemptError = "Health check error: ${ex.message ?: ex.javaClass.simpleName}"
                    false
                }
                if (healthOk) {
                    recovered = true
                    verified = true
                    break
                } else {
                    lastAttemptError = "Recovery ran but post-recovery health check failed"
                }
            }
        }

        val finalStatus = if (recovered && verified) "VERIFIED_RECOVERED" else "ESCALATED_FAILED"
        val localizedReport = CeoLanguageFormatter.formatHealingReport(
            language = language,
            component = component,
            errorMessage = lastAttemptError,
            recovered = recovered && verified,
            attempts = attempts
        )
        val finalEntity = initialEntity.copy(
            errorMessage = lastAttemptError,
            retryCount = attempts,
            backoffDelayMs = totalBackoffMs,
            status = finalStatus,
            healthCheckVerified = verified,
            localizedReport = localizedReport,
            resolvedAt = if (verified) System.currentTimeMillis() else null
        )
        dao.upsertHealingIncident(finalEntity)
        val finalDomain = finalEntity.toDomain()
        updateInMemoryIncident(finalDomain)
        recomputeSystemHealth()

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Self-Healing Engine",
                action = if (verified) "COMPONENT_VERIFIED_RECOVERED" else "COMPONENT_RECOVERY_ESCALATED",
                target = component,
                policyResult = finalStatus,
                details = "Category=$category | Attempts=$attempts | Backoff=${totalBackoffMs}ms | Verified=$verified | $lastAttemptError"
            )
        )

        finalDomain
    }

    suspend fun runFullDiagnostics(
        monthlySpendLimitUsd: Double = 5.0,
        language: CeoLanguage = CeoLanguage.URDU
    ): DiagnosticSweepResult = withContext(ioDispatcher) {
        val dbOk = runCatching {
            dao.getAgentsOnce()
            dao.getAllTasksOnce()
            true
        }.getOrDefault(false)

        val telemetry = resourceMonitor?.captureSnapshot(monthlySpendLimitUsd)
        val freeStorageMb = telemetry?.storageFreeMb ?: 0L
        val freeHeapMb = telemetry?.let { (it.heapMaxMb - it.heapUsedMb).coerceAtLeast(0.0) } ?: 0.0

        val enabledSlots = runCatching { dao.getEnabledApiSlotsOnce() }.getOrDefault(emptyList())
        val failingSlots = enabledSlots.filter {
            it.lastTestStatus.contains("FAIL", ignoreCase = true) ||
                it.lastTestStatus.contains("ERROR", ignoreCase = true)
        }.map { it.label }

        if (telemetry != null && freeStorageMb in 1L..99L) {
            dao.upsertHealingIncident(
                HealingIncidentEntity(
                    id = "inc_low_storage",
                    component = "DeviceStorage",
                    category = "STORAGE_MEMORY",
                    severity = "HIGH",
                    errorMessage = "Low device storage: ${freeStorageMb}MB free",
                    retryCount = 0,
                    maxRetries = 1,
                    status = "ESCALATED_FAILED",
                    recoveryAction = "Free storage space to avoid SQLite write failure",
                    healthCheckVerified = false,
                    localizedReport = when (language) {
                        CeoLanguage.URDU -> "اسٹوریج کم ہے (${freeStorageMb}MB باقی)۔ ڈیٹا بیس کو محفوظ رکھنے کے لیے جگہ خالی کریں۔"
                        CeoLanguage.ROMAN_URDU -> "Storage kam hai (${freeStorageMb}MB baqi). Database ko safe rakhne ke liye space khali karein."
                        CeoLanguage.ENGLISH -> "Low device storage (${freeStorageMb}MB free). Free space to protect SQLite persistence."
                    }
                )
            )
        }

        val allIncidents = runCatching { dao.getHealingIncidentsOnce() }.getOrDefault(emptyList())
        val activeFailed = allIncidents.count { it.status == "ESCALATED_FAILED" || it.status == "DETECTED" }
        val verifiedRecovered = allIncidents.count { it.status == "VERIFIED_RECOVERED" }

        val overall = when {
            !dbOk || activeFailed > 2 -> "CRITICAL"
            activeFailed > 0 || failingSlots.isNotEmpty() || (freeStorageMb in 1L..99L) -> "DEGRADED"
            else -> "HEALTHY"
        }
        _systemHealth.value = overall

        val summary = when (language) {
            CeoLanguage.URDU -> "Self-Healing معائنہ ($overall): DB=${if (dbOk) "ٹھیک" else "خراب"} | باقی اسٹوریج=${freeStorageMb}MB | ناکام واقعات=$activeFailed | تصدیق شدہ بحال=$verifiedRecovered"
            CeoLanguage.ROMAN_URDU -> "Self-Healing Diagnostics ($overall): DB=${if (dbOk) "OK" else "FAIL"} | Storage=${freeStorageMb}MB | Unresolved=$activeFailed | Verified Recovered=$verifiedRecovered"
            CeoLanguage.ENGLISH -> "Self-Healing Diagnostics ($overall): DB=${if (dbOk) "OK" else "FAIL"} | Storage=${freeStorageMb}MB free | Unresolved=$activeFailed | Verified Recovered=$verifiedRecovered"
        }

        DiagnosticSweepResult(
            overallHealth = overall,
            dbHealthy = dbOk,
            freeStorageMb = freeStorageMb,
            freeHeapMb = freeHeapMb,
            unconfiguredEnabledApiSlots = failingSlots,
            activeFailedIncidents = activeFailed,
            verifiedRecoveredIncidents = verifiedRecovered,
            summaryReport = summary
        )
    }

    suspend fun runHealthCheck(language: CeoLanguage = CeoLanguage.URDU): String {
        return runFullDiagnostics(language = language).summaryReport
    }

    private fun updateInMemoryIncident(item: HealingIncident) {
        val current = _incidents.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            current[idx] = item
        } else {
            current.add(0, item)
        }
        _incidents.value = current
    }

    private suspend fun recomputeSystemHealth() {
        val all = runCatching { dao.getHealingIncidentsOnce() }.getOrDefault(emptyList())
        val failed = all.count { it.status == "ESCALATED_FAILED" || it.status == "DETECTED" }
        _systemHealth.value = when {
            failed > 2 -> "CRITICAL"
            failed > 0 -> "DEGRADED"
            else -> "HEALTHY"
        }
    }

    private fun classifyErrorCategory(component: String, error: Throwable): String {
        val c = component.lowercase()
        val m = (error.message ?: "").lowercase()
        return when {
            "sqlite" in m || "room" in m || "database" in c -> "DATABASE"
            "timeout" in m || "unknownhost" in m || "connect" in m || "network" in c -> "NETWORK"
            "401" in m || "403" in m || "429" in m || "500" in m || "api" in c -> "API_ERROR"
            "github" in c || "gradle" in m -> "GITHUB_CI"
            "worker" in c || "schedule" in c -> "WORKER"
            "agent" in c -> "AGENT_FAILURE"
            "config" in c || "key" in m -> "CONFIG"
            else -> "RUNTIME"
        }
    }

    private fun HealingIncidentEntity.toDomain() = HealingIncident(
        id = id,
        component = component,
        category = category,
        errorMessage = errorMessage,
        severity = severity,
        retryCount = retryCount,
        maxRetries = maxRetries,
        status = status,
        healthCheckVerified = healthCheckVerified,
        recoveryAction = recoveryAction,
        romanUrduReport = localizedReport,
        timestamp = createdAt
    )
}
