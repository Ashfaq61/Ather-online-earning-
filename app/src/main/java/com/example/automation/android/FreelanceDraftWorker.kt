package com.example.automation.android

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Prepares proposal drafts for real leads already saved by the user.
 * It never browses authenticated marketplaces, submits proposals, or sends messages.
 */
class FreelanceDraftWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication ?: return Result.retry()
        val settings = app.settingsStore.settingsFlow.first()
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) {
            AutomationTelemetryBus.updateLastActionStatus(
                if (settings.emergencyStopActive) {
                    "Freelance draft worker paused: Emergency Stop is active."
                } else {
                    "Freelance draft worker idle: Autonomous mode is OFF."
                }
            )
            return Result.success()
        }

        val dao = app.database.dao()
        val leads = dao.observeClientLeads().first()
        var drafted = 0
        val now = System.currentTimeMillis()

        leads.asSequence()
            .filter { it.proposalDraft.isBlank() }
            .filter { it.stage in setOf("DISCOVERED", "PROPOSAL_DRAFTED", "AWAITING_APPROVAL") }
            .take(MAX_DRAFTS_PER_RUN)
            .forEach { lead ->
                val draft = FreelanceProposalDraft.create(lead)
                dao.upsertClientLead(
                    lead.copy(
                        proposalDraft = draft,
                        stage = if (lead.stage == "DISCOVERED") "PROPOSAL_DRAFTED" else lead.stage,
                        updatedAt = now
                    )
                )
                // Keep the approval preview in sync with the generated draft.
                // Never change an already resolved approval decision.
                dao.getApprovalsOnce()
                    .firstOrNull { it.id == "apr_${lead.id}" && it.status == "PENDING" }
                    ?.let { approval ->
                        dao.upsertApproval(approval.copy(payloadPreview = draft.take(240)))
                    }
                drafted++
            }

        AutomationTelemetryBus.updateLastActionStatus(
            "Freelance preparation cycle: $drafted proposal draft(s) prepared from saved leads; external outreach remains approval-gated."
        )
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK = "aether_freelance_draft_periodic"
        private const val IMMEDIATE_WORK = "aether_freelance_draft_immediate"
        private const val MAX_DRAFTS_PER_RUN = 20

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<FreelanceDraftWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<FreelanceDraftWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
