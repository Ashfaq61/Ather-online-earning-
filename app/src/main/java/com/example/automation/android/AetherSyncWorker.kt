package com.example.automation.android

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import com.example.ai.UnifiedAiGateway
import com.example.core.security.KeystoreVault
import com.example.core.security.PolicyTier
import com.example.data.local.AetherDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.network.CloudBackendClient
import com.example.data.network.OpenSourceResearchClient
import com.example.data.preferences.AppSettingsDataStore
import com.example.observability.ObservabilityTracker
import com.example.orchestrator.CeoOrchestratorEngine
import com.example.protocol.McpAndA2aBus
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

class AetherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication
        val db = app?.database ?: AetherDatabase.getInstance(applicationContext)
        val dao = db.dao()
        val settingsStore = app?.settingsStore ?: AppSettingsDataStore(applicationContext)
        val settings = settingsStore.settingsFlow.first()

        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) {
            val skipMsg = if (settings.emergencyStopActive) {
                "WorkManager skipped: Emergency Stop active."
            } else {
                "WorkManager idle: Autonomous mode is OFF."
            }
            AutomationTelemetryBus.updateLastActionStatus(skipMsg)
            return Result.success()
        }

        val vault = app?.vault ?: KeystoreVault(applicationContext)
        val aiGateway = app?.aiGateway ?: UnifiedAiGateway(
            dao = dao,
            vault = vault,
            observability = ObservabilityTracker(dao),
            settingsStore = settingsStore
        )
        val ceo = app?.ceoOrchestrator ?: CeoOrchestratorEngine(
            dao = dao,
            aiRepository = aiGateway,
            researchClient = OpenSourceResearchClient(),
            vault = vault,
            mcpBus = McpAndA2aBus(dao)
        )

        val recovered = ceo.recoverInterruptedTasksOnStartup()
        val dispatched = ceo.dispatchQueuedTasks(
            maxConcurrency = settings.maxConcurrency,
            allowFailover = settings.autoFailoverEnabled,
            prioritizeFree = settings.prioritizeFreeModels,
            monthlySpendLimitUsd = settings.monthlySpendLimitUsd,
            emergencyStopActive = settings.emergencyStopActive,
            otlpEndpoint = settings.telemetryOtlpUrl
        )
        settingsStore.updateLastSuccessfulRunAt()

        val cloudStatus = if (settings.cloudBackendUrl.isNotBlank()) {
            CloudBackendClient().checkHealth(settings.cloudBackendUrl)
        } else {
            null
        }
        val remainingRecovering = dao.getAllTasksOnce().count { it.status == "RECOVERING" }

        val summary = buildString {
            append("WorkManager autonomous cycle: recovered=$recovered, dispatched=$dispatched, pendingRetry=$remainingRecovering.")
            if (cloudStatus != null) {
                append(" Cloud backend: ${cloudStatus.serviceName} (${cloudStatus.details})")
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "WorkManager Scheduler",
                action = "WORKER_RECOVERY_DISPATCH",
                target = "TaskQueue & CloudEngine",
                policyResult = "ALLOWED",
                policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name,
                details = summary
            )
        )
        AutomationTelemetryBus.updateLastActionStatus(summary)
        return if (remainingRecovering > 0) Result.retry() else Result.success()
    }

    companion object {
        private const val WORK_NAME = "aether_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "aether_immediate_recovery"
        const val WORK_TAG = "aether_autonomous_work"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AetherSyncWorker>(15, TimeUnit.MINUTES)
                .addTag(WORK_TAG)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueueImmediateRecovery(context: Context) {
            val request = OneTimeWorkRequestBuilder<AetherSyncWorker>()
                .addTag(WORK_TAG)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelAllWorkByTag(WORK_TAG)
            wm.cancelUniqueWork(WORK_NAME)
            wm.cancelUniqueWork(IMMEDIATE_WORK_NAME)
        }
    }
}
