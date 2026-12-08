package com.example.upgrade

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
import com.example.data.local.ApprovalRequestEntity
import com.example.finance.FinancialNotificationHelper
import com.example.github.GitHubAutonomousClient
import com.example.github.GitHubCallStatus
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.local.AetherDatabase
import com.example.data.local.AuditLogEntity
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Daily, approval-gated release monitor.
 *
 * It reads the latest private GitHub release using the encrypted github_pat, validates
 * release-info.json against the installed package and permanent signing identity, creates
 * an encrypted pre-update backup, and queues a human approval request.
 *
 * It NEVER downloads, installs, or silently replaces the APK. Android's Package Installer
 * must perform the final user-confirmed install and independently enforce signing continuity.
 */
class ReleaseUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication
            ?: return Result.failure()
        val dao = app.database.dao()
        val settings = app.settingsStore.settingsFlow.first()
        if (settings.emergencyStopActive) return Result.success()

        return try {
            val installed = SelfUpgradingEngine.inspectInstalledApk(applicationContext)
            if (installed.packageName != SelfUpgradingEngine.EXPECTED_APPLICATION_ID ||
                !installed.matchesLockedReleaseIdentity
            ) {
                FinancialNotificationHelper.emitAlert(
                    dao, applicationContext,
                    "AETHER_UPDATE_BLOCKED_SIGNING",
                    "AETHER update blocked",
                    "Installed package/signing identity does not match the permanent AETHER release identity. No update will be offered.",
                    "CRITICAL"
                )
                return Result.success()
            }

            val fetched = app.githubClient.fetchLatestVerifiedReleaseInfo(
                GitHubAutonomousClient.DEFAULT_REPOSITORY
            )
            val metadata = fetched.metadata
            if (fetched.status != GitHubCallStatus.OK || metadata == null) {
                FinancialNotificationHelper.emitAlert(
                    dao, applicationContext,
                    "AETHER_UPDATE_CHECK_UNAVAILABLE",
                    "AETHER update check needs attention",
                    fetched.message,
                    "WARNING"
                )
                return if (fetched.status == GitHubCallStatus.PAT_NOT_CONFIGURED ||
                    fetched.status == GitHubCallStatus.UNAUTHORIZED
                ) Result.success() else Result.retry()
            }

            val comparison = SigningFingerprintVerifier.compareReleaseInfoWithRuntime(
                dao = dao,
                installed = installed,
                releaseInfo = metadata
            )
            if (comparison.status != FingerprintComparisonStatus.MATCH ||
                comparison.releaseBlocked ||
                !metadata.verified ||
                metadata.applicationId != installed.packageName
            ) {
                FinancialNotificationHelper.emitAlert(
                    dao, applicationContext,
                    "AETHER_UPDATE_BLOCKED_VERIFICATION",
                    "AETHER update blocked by verification",
                    "Release v${metadata.versionName} did not pass package/signature verification: ${comparison.localizedWarning}",
                    "CRITICAL"
                )
                return Result.success()
            }

            if (metadata.versionCode <= installed.versionCode) return Result.success()

            val requestId = "apr_self_update_${metadata.versionCode}"
            val alreadyPending = dao.getApprovalsOnce().any {
                it.id == requestId && it.status == "PENDING"
            }
            if (!alreadyPending) {
                val backup = SelfUpgradingEngine.createPreUpdateBackup(app.backupManager, dao)
                    ?: throw IllegalStateException("Encrypted pre-update backup could not be verified.")
                if (!backup.verifiedRestore || !backup.encrypted) {
                    throw IllegalStateException("Pre-update backup is not encrypted and restore-verified.")
                }

                val releaseUrl = metadata.artifactLink.ifBlank {
                    "https://github.com/${GitHubAutonomousClient.DEFAULT_REPOSITORY}/releases"
                }
                dao.upsertApproval(
                    ApprovalRequestEntity(
                        id = requestId,
                        actionType = "APP_UPDATE_INSTALL",
                        title = "Approve AETHER update v${metadata.versionName}?",
                        summary = "Verified newer release found. Encrypted backup ${backup.id} is ready. Review the release page and approve installation manually.",
                        requestedByAgent = "AETHER Release Monitor",
                        payloadPreview = "Version code ${installed.versionCode} -> ${metadata.versionCode} | SHA-1 ${metadata.sha1Colon} | Backup ${backup.id} | $releaseUrl",
                        status = "PENDING"
                    )
                )
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        actor = "AETHER Release Monitor",
                        action = "VERIFIED_UPDATE_QUEUED_FOR_HUMAN_APPROVAL",
                        target = "v${metadata.versionName} (${metadata.versionCode})",
                        policyResult = "PENDING_HUMAN_APPROVAL",
                        policyTier = "B_CONTROLLED",
                        details = "Verified package and permanent signer; encrypted restore-verified backup=${backup.id}. No APK was installed."
                    )
                )
                FinancialNotificationHelper.emitAlert(
                    dao, applicationContext,
                    "AETHER_UPDATE_APPROVAL_REQUIRED",
                    "AETHER update ready for your approval",
                    "Verified v${metadata.versionName} is available. Encrypted backup is ready. Open AETHER Approvals, review the release page, then install manually. No automatic installation occurred.",
                    "INFO",
                    requestId
                )
            }
            Result.success()
        } catch (error: Exception) {
            runCatching {
                FinancialNotificationHelper.emitAlert(
                    dao, applicationContext,
                    "AETHER_UPDATE_CHECK_FAILED",
                    "AETHER update check failed",
                    error.message ?: "Unknown update-check error",
                    "WARNING"
                )
            }
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "aether_verified_release_update_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReleaseUpdateWorker>(24, TimeUnit.HOURS)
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
