package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "aether_settings")

data class AetherSettings(
    val cloudBackendUrl: String = "",
    val telemetryOtlpUrl: String = "",
    val pakistanFocusEnabled: Boolean = true,
    val autoFailoverEnabled: Boolean = true,
    val prioritizeFreeModels: Boolean = true,
    val preferLocalOllamaFallback: Boolean = true,
    val backgroundSyncEnabled: Boolean = false,
    val emergencyStopActive: Boolean = false,
    val monthlySpendLimitUsd: Double = 5.0,
    val ceoDirective: String = "Discover verified, Pakistan-eligible AI & software earning opportunities with zero policy risk.",
    val paperclipEnabled: Boolean = true,
    val paperclipBudgetMonthlyCents: Int = 5000,
    val paperclipDefaultAdapter: String = "OPENROUTER_WORKER",
    val activePrimarySlotId: String = "",
    val maxConcurrency: Int = 4
)

class AppSettingsDataStore(private val context: Context) {
    private object Keys {
        val CLOUD_BACKEND_URL = stringPreferencesKey("cloud_backend_url")
        val TELEMETRY_OTLP_URL = stringPreferencesKey("telemetry_otlp_url")
        val PAKISTAN_FOCUS = booleanPreferencesKey("pakistan_focus")
        val AUTO_FAILOVER = booleanPreferencesKey("auto_failover")
        val PRIORITIZE_FREE = booleanPreferencesKey("prioritize_free")
        val LOCAL_FALLBACK = booleanPreferencesKey("local_fallback")
        val BACKGROUND_SYNC = booleanPreferencesKey("background_sync")
        val EMERGENCY_STOP = booleanPreferencesKey("emergency_stop")
        val SPEND_LIMIT = doublePreferencesKey("spend_limit_usd")
        val CEO_DIRECTIVE = stringPreferencesKey("ceo_directive")
        val PAPERCLIP_ENABLED = booleanPreferencesKey("paperclip_enabled")
        val PAPERCLIP_BUDGET_CENTS = intPreferencesKey("paperclip_budget_cents")
        val PAPERCLIP_ADAPTER = stringPreferencesKey("paperclip_adapter")
        val ACTIVE_PRIMARY_SLOT_ID = stringPreferencesKey("active_primary_slot_id")
        val MAX_CONCURRENCY = intPreferencesKey("max_concurrency")
    }

    val settingsFlow: Flow<AetherSettings> = context.applicationContext.dataStore.data.map { prefs ->
        AetherSettings(
            cloudBackendUrl = prefs[Keys.CLOUD_BACKEND_URL].orEmpty(),
            telemetryOtlpUrl = prefs[Keys.TELEMETRY_OTLP_URL].orEmpty(),
            pakistanFocusEnabled = prefs[Keys.PAKISTAN_FOCUS] ?: true,
            autoFailoverEnabled = prefs[Keys.AUTO_FAILOVER] ?: true,
            prioritizeFreeModels = prefs[Keys.PRIORITIZE_FREE] ?: true,
            preferLocalOllamaFallback = prefs[Keys.LOCAL_FALLBACK] ?: true,
            backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC] ?: false,
            emergencyStopActive = prefs[Keys.EMERGENCY_STOP] ?: false,
            monthlySpendLimitUsd = prefs[Keys.SPEND_LIMIT] ?: 5.0,
            ceoDirective = prefs[Keys.CEO_DIRECTIVE]
                ?: "Discover verified, Pakistan-eligible AI & software earning opportunities with zero policy risk.",
            paperclipEnabled = prefs[Keys.PAPERCLIP_ENABLED] ?: true,
            paperclipBudgetMonthlyCents = prefs[Keys.PAPERCLIP_BUDGET_CENTS] ?: 5000,
            paperclipDefaultAdapter = prefs[Keys.PAPERCLIP_ADAPTER] ?: "OPENROUTER_WORKER",
            activePrimarySlotId = prefs[Keys.ACTIVE_PRIMARY_SLOT_ID].orEmpty(),
            maxConcurrency = prefs[Keys.MAX_CONCURRENCY] ?: 4
        )
    }

    suspend fun updateCloudBackendUrl(url: String) {
        context.applicationContext.dataStore.edit { it[Keys.CLOUD_BACKEND_URL] = url.trim() }
    }

    suspend fun updateTelemetryUrl(url: String) {
        context.applicationContext.dataStore.edit { it[Keys.TELEMETRY_OTLP_URL] = url.trim() }
    }

    suspend fun updatePakistanFocus(enabled: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.PAKISTAN_FOCUS] = enabled }
    }

    suspend fun updateAutoFailover(enabled: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.AUTO_FAILOVER] = enabled }
    }

    suspend fun updatePrioritizeFree(enabled: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.PRIORITIZE_FREE] = enabled }
    }

    suspend fun updateLocalFallback(enabled: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.LOCAL_FALLBACK] = enabled }
    }

    suspend fun updateBackgroundSync(enabled: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.BACKGROUND_SYNC] = enabled }
    }

    suspend fun setEmergencyStop(active: Boolean) {
        context.applicationContext.dataStore.edit { it[Keys.EMERGENCY_STOP] = active }
    }

    suspend fun updateSpendLimit(limitUsd: Double) {
        context.applicationContext.dataStore.edit { it[Keys.SPEND_LIMIT] = limitUsd.coerceAtLeast(0.0) }
    }

    suspend fun updateCeoDirective(directive: String) {
        context.applicationContext.dataStore.edit { it[Keys.CEO_DIRECTIVE] = directive }
    }

    suspend fun updateActivePrimarySlot(slotId: String) {
        context.applicationContext.dataStore.edit { it[Keys.ACTIVE_PRIMARY_SLOT_ID] = slotId.trim() }
    }

    suspend fun updateMaxConcurrency(limit: Int) {
        context.applicationContext.dataStore.edit { it[Keys.MAX_CONCURRENCY] = limit.coerceIn(1, 16) }
    }

    suspend fun updatePaperclipSettings(enabled: Boolean, budgetMonthlyCents: Int, defaultAdapter: String) {
        context.applicationContext.dataStore.edit {
            it[Keys.PAPERCLIP_ENABLED] = enabled
            it[Keys.PAPERCLIP_BUDGET_CENTS] = budgetMonthlyCents.coerceAtLeast(0)
            it[Keys.PAPERCLIP_ADAPTER] = defaultAdapter
        }
    }
}
