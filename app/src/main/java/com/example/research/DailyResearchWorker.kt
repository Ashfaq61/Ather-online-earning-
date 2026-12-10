package com.example.research

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import com.example.data.local.AetherDatabase
import com.example.data.preferences.AppSettingsDataStore
import com.example.finance.FinancialNotificationHelper
import com.example.github.GitHubAutonomousClient
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Daily GitHub + Hugging Face research cycle.
 * Discovers and records candidates; it never installs code or changes the running APK.
 */
class DailyResearchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication
        val db = app?.database ?: AetherDatabase.getInstance(applicationContext)
        val dao = db.dao()
        val settings = (app?.settingsStore ?: AppSettingsDataStore(applicationContext))
            .settingsFlow.first()

        // Respect both the global kill switch and the user's autonomous-mode setting.
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) return Result.success()

        return try {
            val engine = app?.marketResearchEngine
                ?: MarketResearchEngine(dao, com.example.data.network.OpenSourceResearchClient())
            // Reuse the GitHub PAT only from the encrypted Android Keystore vault.
            // If it is not configured, public unauthenticated discovery still runs.
            val githubToken = app?.vault?.getSecret(GitHubAutonomousClient.GITHUB_PAT_ALIAS)
            val opportunities = engine.researchAllCoreDomains(
                pakistanFocus = settings.pakistanFocusEnabled,
                githubToken = githubToken
            )
            val evidenceCount = opportunities.count { it.epistemicTag == "VERIFIED_FACT" }
            val unknownCount = opportunities.count { it.epistemicTag == "UNKNOWN" }

            FinancialNotificationHelper.emitAlert(
                dao = dao,
                context = applicationContext,
                alertType = "DAILY_OPEN_SOURCE_RESEARCH",
                title = "AETHER daily research completed",
                message = "Daily scan completed: ${opportunities.size} research reports (including freelance marketplace API/MCP options), $evidenceCount with live evidence, $unknownCount needing verification. Encrypted GitHub token used if configured. Candidates saved for review; no code was auto-installed.",
                severity = "INFO"
            )
            Result.success()
        } catch (error: Exception) {
            runCatching {
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = applicationContext,
                    alertType = "DAILY_OPEN_SOURCE_RESEARCH_FAILED",
                    title = "AETHER research needs attention",
                    message = "Daily GitHub/Hugging Face scan failed: ${error.message ?: "network or API error"}. It will retry.",
                    severity = "WARNING"
                )
            }
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "aether_daily_github_huggingface_research"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyResearchWorker>(24, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
