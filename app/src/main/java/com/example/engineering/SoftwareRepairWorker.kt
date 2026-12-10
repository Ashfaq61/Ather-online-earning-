package com.example.engineering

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
import com.example.finance.FinancialNotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Checks failed GitHub Actions runs on AETHER's own feature branches and makes
 * one bounded, auditable repair attempt per failed run. New commits trigger CI again.
 * WorkManager is best-effort; it is not a 24/7 server guarantee.
 */
class SoftwareRepairWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication ?: return Result.failure()
        val settings = app.settingsStore.settingsFlow.first()
        // Never repair code in the background when autonomy is disabled or stopped.
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) return Result.success()

        return try {
            val ownerRepo = DEFAULT_REPOSITORY
            val workflowResult = app.githubClient.fetchWorkflowRuns(ownerRepo, perPage = 15)
            if (workflowResult.status != com.example.github.GitHubCallStatus.OK) {
                return if (workflowResult.status == com.example.github.GitHubCallStatus.PAT_NOT_CONFIGURED) {
                    Result.success()
                } else Result.retry()
            }

            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val processed = prefs.getStringSet(KEY_PROCESSED_RUNS, emptySet()).orEmpty().toMutableSet()
            val failed = workflowResult.runs
                .filter {
                    it.branch.startsWith("ceo/") &&
                        it.conclusion.equals("FAILURE", ignoreCase = true) &&
                        it.runId > 0L &&
                        it.runId.toString() !in processed
                }
                .sortedBy { it.runId }
                .take(MAX_REPAIRS_PER_CYCLE)

            for (run in failed) {
                if (settings.emergencyStopActive || !settings.autonomousModeEnabled) break
                // Mark before attempting to guarantee no infinite repair loop on one run.
                processed += run.runId.toString()
                prefs.edit().putStringSet(KEY_PROCESSED_RUNS, processed).apply()

                val result = app.softwareEngineer.repairFailedWorkflow(
                    runId = run.runId,
                    branch = run.branch,
                    ownerRepo = ownerRepo,
                    emergencyStopActive = settings.emergencyStopActive,
                    monthlySpendLimitUsd = settings.monthlySpendLimitUsd
                )
                if (result.success) {
                    FinancialNotificationHelper.emitAlert(
                        dao = app.database.dao(),
                        context = applicationContext,
                        alertType = "AETHER_CI_SELF_REPAIR_COMMITTED",
                        title = "AETHER repaired a CI failure",
                        message = "Run #${run.runId}: ${result.summary} Files: ${result.changedFiles.joinToString()}",
                        severity = "INFO"
                    )
                } else {
                    FinancialNotificationHelper.emitAlert(
                        dao = app.database.dao(),
                        context = applicationContext,
                        alertType = "AETHER_CI_SELF_REPAIR_BLOCKED",
                        title = "AETHER CI repair needs review",
                        message = "Run #${run.runId}: ${result.status} — ${result.summary}",
                        severity = "WARNING"
                    )
                }
            }

            // Keep the preference set bounded to recent run IDs.
            if (processed.size > 300) {
                prefs.edit().putStringSet(KEY_PROCESSED_RUNS, processed.sorted().takeLast(200).toSet()).apply()
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val DEFAULT_REPOSITORY = "Ashfaq61/Ather-online-earning-"
        private const val PREFS_NAME = "aether_software_repair_worker"
        private const val KEY_PROCESSED_RUNS = "processed_failed_run_ids"
        private const val MAX_REPAIRS_PER_CYCLE = 2
        const val WORK_NAME = "aether_github_ci_self_repair"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SoftwareRepairWorker>(15, TimeUnit.MINUTES)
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
