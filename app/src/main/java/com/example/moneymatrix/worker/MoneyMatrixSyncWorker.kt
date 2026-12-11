package com.example.moneymatrix.worker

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
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDatabase
import com.example.data.local.AuditLogEntity
import com.example.moneymatrix.engine.AdsWatchingEngine
import com.example.moneymatrix.engine.DramaWatchingEngine
import com.example.moneymatrix.engine.GlobalCountryEngine
import com.example.moneymatrix.engine.GlobalPlatformDiscoveryEngine
import com.example.moneymatrix.engine.MoneyMatrixAccountManager
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator
import com.example.moneymatrix.engine.ProfitIntelligenceEngine
import com.example.moneymatrix.engine.ReviewEarningEngine
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 13. Autonomous Operation Background Worker for Money Matrix:
 * Executes periodic discovery, risk audits, ad daily counter maintenance,
 * and autonomous executive report generation via WorkManager.
 */
class MoneyMatrixSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication
        val db = app?.database ?: AetherDatabase.getInstance(applicationContext)
        val dao = db.dao()
        // Safe local cleanup runs even when autonomous work is paused or emergency-stopped.
        // Only known app-owned placeholder IDs are touched; user-entered records remain intact.
                // Reconcile legacy seeded catalogue rows on existing installs without a Room schema change.
                // Only app-owned seed IDs are normalized; user-entered records are left untouched.
                val legacyDramaSeedIds = setOf("drama_task_1", "drama_task_2", "drama_task_3")
                dao.getDramaTasksOnce().filter { it.id in legacyDramaSeedIds }.forEach {
                    dao.deleteDramaTask(it.id)
                }
                val legacyAdSeedIds = setOf("ad_task_1", "ad_task_2", "ad_task_3")
                dao.getAdTasksOnce().filter { it.id in legacyAdSeedIds }.forEach {
                    dao.upsertAdTask(
                        it.copy(
                            rewardAmountUsd = 0.0,
                            earningsPerMinuteUsd = 0.0,
                            platformPayingStatus = "UNVERIFIED",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                val legacyReviewSeedIds = setOf("rev_opp_1", "rev_opp_2", "rev_opp_3")
                dao.getReviewOpportunitiesOnce().filter { it.id in legacyReviewSeedIds }.forEach {
                    dao.upsertReviewOpportunity(
                        it.copy(
                            compensationUsd = 0.0,
                            estimatedMinutes = 0,
                            hourlyEquivalentUsd = 0.0,
                            eligibleCountriesCsv = "",
                            payoutProofVerified = false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                // Remove only known app-owned placeholder platform and report IDs.
                setOf("gp_tamasha", "gp_freecash", "gp_usertesting", "gp_remotasks", "gp_swagbucks", "gp_fiverr", "gp_scam_fakeclix")
                    .forEach { dao.deleteGlobalPlatform(it) }
                dao.deleteMoneyMatrixReport("mm_rep_daily_initial")
        val settingsStore = app?.settingsStore ?: com.example.data.preferences.AppSettingsDataStore(applicationContext)
        val settings = settingsStore.settingsFlow.first()
        val autonomy = dao.getAutonomousStateOnce()
        val blockedByStop = settings.emergencyStopActive || autonomy?.emergencyStopEngaged == true
        val continuousModeReady = autonomy?.autonomyLevel == 4 &&
            autonomy.autonomousOperationsActive && autonomy.earningWorkflowsActive
        if (blockedByStop || !continuousModeReady) {
            val reason = if (blockedByStop) "Emergency Stop active" else "Continuous autonomy level 4 is not enabled"
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "MoneyMatrixSyncWorker",
                    action = "BACKGROUND_SYNC_SKIPPED",
                    target = "MoneyMatrixEngine",
                    policyResult = "BLOCKED",
                    details = "Money Matrix worker safely skipped: $reason."
                )
            )
            return Result.success()
        }
        val vault = app?.vault ?: KeystoreVault(applicationContext)

        val countryEngine = GlobalCountryEngine()
        val profitEngine = ProfitIntelligenceEngine(dao, countryEngine)
        val dramaEngine = DramaWatchingEngine(dao)
        val adsEngine = AdsWatchingEngine(dao)
        val reviewEngine = ReviewEarningEngine(dao)
        val discoveryEngine = GlobalPlatformDiscoveryEngine(dao)
        val accountManager = MoneyMatrixAccountManager(dao, vault)
        val ceoOrchestrator = MoneyMatrixCeoOrchestrator(dao, countryEngine, profitEngine)

        // Seed initial data if tables are fresh
        dramaEngine.seedInitialDramaTasksIfEmpty()
        adsEngine.seedInitialAdTasksIfEmpty()
        reviewEngine.seedInitialReviewOpportunitiesIfEmpty()
        discoveryEngine.seedInitialGlobalPlatformsIfEmpty()


        accountManager.seedInitialAccountsIfEmpty()
        ceoOrchestrator.seedInitialReportsIfEmpty()

        // Daily ad counter reset maintenance: if last credit was over 24h ago, reset dailyCompletedCount
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L
        val adTasks = dao.getAdTasksOnce()
        for (ad in adTasks) {
            if (ad.dailyCompletedCount > 0 && (now - ad.lastCreditedAt) > dayMs &&
                ad.status in setOf("COMPLETED", "LIMIT_REACHED", "PENDING_APPROVAL")
            ) {
                dao.upsertAdTask(
                    ad.copy(
                        dailyCompletedCount = 0,
                        status = if (ad.status == "PENDING_APPROVAL") "PENDING_APPROVAL" else "AVAILABLE",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }

        // Check if report was generated in the last 24h; if not, generate a daily executive report
        val reports = dao.getMoneyMatrixReportsOnce()
        val latestReport = reports.maxByOrNull { it.periodEnd }
        if (latestReport == null || (now - latestReport.periodEnd) > dayMs) {
            ceoOrchestrator.generateExecutiveReport("DAILY")
        }

        // Run autonomous financial verification, reconciliation & double-entry sweep
        runCatching {
            com.example.finance.CeoFinancialAuditor(dao, vault)
                .runAutonomousFinancialSweep(context = applicationContext)
        }

        // Run Global Autonomous Earning 2026 daily operations sweep (rate-limited discovery, re-verification & ranking)
        val researchClient = com.example.data.network.OpenSourceResearchClient()
        val verifyEngine = com.example.moneymatrix.engine.PlatformVerificationEngine(dao, researchClient)
        val globalDiscovery = com.example.moneymatrix.engine.GlobalEarningDiscoveryEngine(dao, researchClient, verifyEngine)
        val profitRanking = com.example.moneymatrix.engine.ProfitabilityRankingEngine(dao)
        val workExec = com.example.moneymatrix.engine.GlobalWorkExecutionEngine(
            dao = dao,
            vault = vault,
            researchClient = researchClient,
            discoveryEngine = globalDiscovery,
            rankingEngine = profitRanking
        )
        runCatching {
            com.example.moneymatrix.engine.RevenueExpansionV2Engine(dao, researchClient)
                .seedExpansionV2IfEmpty("PK")
            com.example.moneymatrix.engine.BusinessExpansionV3Engine(dao, researchClient)
                .seedExpansionV3IfEmpty("PK")
            workExec.runDailyAutonomousOperations(selectedCountry = "PK", runLiveNetwork = true)
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "MoneyMatrixSyncWorker",
                action = "BACKGROUND_SYNC_CYCLE_COMPLETED",
                target = "MoneyMatrixEngine",
                policyResult = "ALLOWED",
                details = "Executed automated Money Matrix cycle: checked ${adTasks.size} ad tasks, refreshed daily ops discovery/ranking, validated daily counters, ran financial reconciliation sweep."
            )
        )

        return Result.success()
    }

    companion object {
        const val WORK_NAME = "moneymatrix_periodic_sync"
        const val WORK_TAG = "moneymatrix_autonomous_work"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<MoneyMatrixSyncWorker>(6, TimeUnit.HOURS)
                .addTag(WORK_TAG)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 60, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelAllWorkByTag(WORK_TAG)
            wm.cancelUniqueWork(WORK_NAME)
        }
    }
}
