package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.moneymatrix.data.MoneyMatrixAdTaskEntity
import java.util.UUID

/**
 * 2. Ads Watching Earning Engine:
 * Evaluates rewarded video, offerwalls, and pay-to-click networks.
 * Calculates earnings per minute, enforces daily frequency caps,
 * and detects non-paying or deadbeat scam ad platforms.
 */
class AdsWatchingEngine(
    private val dao: AetherDao
) {

    /**
     * Known evaluated advertising reward networks.
     */
    fun getKnownAdNetworks(): List<EvaluatedAdNetwork> = listOf(
        EvaluatedAdNetwork(
            name = "Freecash Offerwall & Rewarded Video",
            officialUrl = "https://freecash.com",
            adFormat = "REWARDED_VIDEO",
            avgEarningsPerMinuteUsd = 0.0,
            dailyLimitCount = 30,
            payingStatus = "UNVERIFIED",
            supportedWithdrawals = listOf("PayPal", "Crypto", "Visa", "Gift Cards"),
            notes = "Research listing only; current eligibility, rewards, and payout terms have not been independently verified."
        ),
        EvaluatedAdNetwork(
            name = "Timebucks Rewarded Ads & Slides",
            officialUrl = "https://timebucks.com",
            adFormat = "PTC",
            avgEarningsPerMinuteUsd = 0.0,
            dailyLimitCount = 25,
            payingStatus = "UNVERIFIED",
            supportedWithdrawals = listOf("Payeer", "AirTM", "Litecoin"),
            notes = "Research listing only; current eligibility, rewards, and payout terms have not been independently verified."
        ),
        EvaluatedAdNetwork(
            name = "Cointiply Rewarded Faucet & Ads",
            officialUrl = "https://cointiply.com",
            adFormat = "REWARDED_VIDEO",
            avgEarningsPerMinuteUsd = 0.0,
            dailyLimitCount = 20,
            payingStatus = "UNVERIFIED",
            supportedWithdrawals = listOf("Bitcoin", "Dodgecoin", "Dash"),
            notes = "Research listing only; current eligibility, rewards, and payout terms have not been independently verified."
        ),
        EvaluatedAdNetwork(
            name = "AdFly Legacy Pay-to-Click",
            officialUrl = "https://adfly.com",
            adFormat = "PTC",
            avgEarningsPerMinuteUsd = 0.0,
            dailyLimitCount = 10,
            payingStatus = "STOPPED_PAYING_SCAM",
            supportedWithdrawals = listOf("PayPal", "Payoneer"),
            notes = "Scam warning: Domain migrated and discontinued payout processing for multiple international accounts."
        ),
        EvaluatedAdNetwork(
            name = "Lootup Rewarded Videos",
            officialUrl = "https://lootup.me",
            adFormat = "OFFERWALL",
            avgEarningsPerMinuteUsd = 0.0,
            dailyLimitCount = 15,
            payingStatus = "UNVERIFIED",
            supportedWithdrawals = listOf("PayPal", "Crypto", "Gift Cards"),
            notes = "Research listing only; current eligibility, rewards, and payout terms have not been independently verified."
        )
    )

    /**
     * Seeds initial curated ad tasks if table is empty.
     */
    suspend fun seedInitialAdTasksIfEmpty() {
        if (dao.getAdTasksOnce().isEmpty()) {
            val initial = listOf(
                MoneyMatrixAdTaskEntity(
                    id = "ad_task_1",
                    platformName = "Freecash Offerwall & Rewarded Video",
                    officialUrl = "https://freecash.com/rewards/ads",
                    adFormat = "REWARDED_VIDEO",
                    rewardAmountUsd = 0.0,
                    viewingTimeSeconds = 60,
                    earningsPerMinuteUsd = 0.0,
                    dailyLimitCount = 20,
                    dailyCompletedCount = 0,
                    status = "AVAILABLE",
                    platformPayingStatus = "UNVERIFIED"
                ),
                MoneyMatrixAdTaskEntity(
                    id = "ad_task_2",
                    platformName = "Timebucks Rewarded Ads & Slides",
                    officialUrl = "https://timebucks.com/tasks/clicks",
                    adFormat = "PTC",
                    rewardAmountUsd = 0.0,
                    viewingTimeSeconds = 30,
                    earningsPerMinuteUsd = 0.0,
                    dailyLimitCount = 25,
                    dailyCompletedCount = 0,
                    status = "AVAILABLE",
                    platformPayingStatus = "UNVERIFIED"
                ),
                MoneyMatrixAdTaskEntity(
                    id = "ad_task_3",
                    platformName = "Cointiply Rewarded Faucet & Ads",
                    officialUrl = "https://cointiply.com/ptc",
                    adFormat = "REWARDED_VIDEO",
                    rewardAmountUsd = 0.0,
                    viewingTimeSeconds = 45,
                    earningsPerMinuteUsd = 0.0,
                    dailyLimitCount = 15,
                    dailyCompletedCount = 0,
                    status = "AVAILABLE",
                    platformPayingStatus = "UNVERIFIED"
                )
            )
            dao.upsertAdTasks(initial)
        }
    }

    /**
     * Calculates earnings per minute in USD.
     */
    fun calculateEarningsPerMinute(rewardUsd: Double, viewingTimeSeconds: Int): Double {
        if (viewingTimeSeconds <= 0) return 0.0
        val minutes = viewingTimeSeconds / 60.0
        return rewardUsd / minutes
    }

    /**
     * Records completion of an ad viewing task with daily limit validation.
     */
    suspend fun recordAdTaskCompletion(taskId: String): MoneyMatrixAdTaskEntity? {
        val task = dao.getAdTaskByIdOnce(taskId) ?: return null
        // Classify known scam platforms before ordinary quota checks so the
        // audit trail never hides a scam rejection as a generic limit return.
        if (task.platformPayingStatus == "STOPPED_PAYING_SCAM") {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "AdsWatchingAgent",
                    action = "AD_TASK_REJECTED_SCAM",
                    target = task.platformName,
                    policyResult = "BLOCKED",
                    details = "Refused to execute ad task: platform is flagged as STOPPED_PAYING_SCAM."
                )
            )
            return null
        }

        if (task.dailyCompletedCount >= task.dailyLimitCount) {
            return null
        }

        if (task.platformPayingStatus != "PAYING" || task.rewardAmountUsd <= 0.0) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "AdsWatchingAgent",
                    action = "AD_TASK_BLOCKED_UNVERIFIED",
                    target = task.platformName,
                    policyResult = "BLOCKED",
                    details = "Task not executed: live reward and payout eligibility are not verified."
                )
            )
            return null
        }

        val newCompletedCount = task.dailyCompletedCount + 1
        val newStatus = "PENDING_APPROVAL"

        val updated = task.copy(
            dailyCompletedCount = newCompletedCount,
            status = newStatus,
            lastCreditedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdTask(updated)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "AdsWatchingAgent",
                action = "AD_VIEW_RECORDED_PENDING_APPROVAL",
                target = task.platformName,
                policyResult = "ALLOWED",
                details = "Recorded ${task.adFormat} ad view on ${task.platformName}. Any reward remains pending platform approval; no payout is assumed (${updated.dailyCompletedCount}/${task.dailyLimitCount} views today)."
            )
        )
        return updated
    }

    /**
     * Updates platform paying health status (e.g. flagging a scam or delayed payouts).
     */
    suspend fun updatePlatformPayingStatus(
        taskId: String,
        newStatus: String,
        reason: String
    ): MoneyMatrixAdTaskEntity? {
        val task = dao.getAdTaskByIdOnce(taskId) ?: return null
        // Manual status updates may only make eligibility more conservative.
        // PAYING requires independent payout evidence and cannot be asserted here.
        val normalizedStatus = newStatus.trim().uppercase()
        val allowedManualStatuses = setOf("UNVERIFIED", "DELAYED", "STOPPED_PAYING_SCAM")
        if (normalizedStatus !in allowedManualStatuses || reason.isBlank() || reason.length > 500) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "ScamFraudInvestigatorAgent",
                    action = "AD_PLATFORM_STATUS_UPDATE_REJECTED",
                    target = task.platformName,
                    policyResult = "BLOCKED",
                    details = "Rejected unsupported or insufficiently documented manual platform status update."
                )
            )
            return null
        }
        val updated = task.copy(
            platformPayingStatus = normalizedStatus,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdTask(updated)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "ScamFraudInvestigatorAgent",
                action = "AD_PLATFORM_STATUS_UPDATED",
                target = task.platformName,
                policyResult = "ALLOWED",
                details = "Updated ${task.platformName} paying status to $normalizedStatus. Reason: ${reason.trim()}"
            )
        )
        return updated
    }
}

data class EvaluatedAdNetwork(
    val name: String,
    val officialUrl: String,
    val adFormat: String,
    val avgEarningsPerMinuteUsd: Double,
    val dailyLimitCount: Int,
    val payingStatus: String,
    val supportedWithdrawals: List<String>,
    val notes: String
)
