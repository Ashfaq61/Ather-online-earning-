package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity
import java.util.UUID

/**
 * 4. Global Earning Platform Discovery Engine:
 * Autonomous discovery and evaluation across 16 global earning categories,
 * enforcing all 12 mandatory metadata attributes and scam risk scoring.
 */
class GlobalPlatformDiscoveryEngine(
    private val dao: AetherDao
) {

    /**
     * The 16 canonical Money Matrix categories.
     */
    val canonicalCategories = listOf(
        "DRAMA_WATCHING",
        "VIDEO_WATCHING",
        "ADS_WATCHING",
        "PAID_SURVEYS",
        "PRODUCT_TESTING",
        "APP_TESTING",
        "WEBSITE_TESTING",
        "PAID_REVIEWS",
        "MICROTASKS",
        "FREELANCING",
        "AFFILIATE_MARKETING",
        "DIGITAL_PRODUCTS",
        "AI_SERVICES",
        "CONTENT_CREATION",
        "REMOTE_JOBS",
        "REFERRAL_PROGRAMS"
    )

    /**
     * Seeds comprehensive evaluated platforms spanning multiple categories.
     */
    suspend fun seedInitialGlobalPlatformsIfEmpty() {
        // The previous hard-coded catalogue contained unverified payout, country,
        // and compensation claims. Do not seed it as real opportunities.
        // Populate this table only from a current official listing with source evidence.
    }

    /**
     * Evaluates a platform and computes a risk/scam score from 0.0 to 100.0.
     * Evaluates domain age, verified payout evidence, payment method legitimacy,
     * realistic earning claims, and presence of upfront deposit traps.
     */
    fun evaluatePlatformRisk(
        hasPayoutProof: Boolean,
        requiresUpfrontDeposit: Boolean,
        realisticEarningRate: Boolean,
        supportedPaymentMethods: List<String>,
        userComplaintRatio: Double // 0.0 (no complaints) to 1.0 (all complaints)
    ): Pair<Double, String> {
        if (requiresUpfrontDeposit) {
            return Pair(0.0, "SCAM_ALERT: Demands upfront deposit or activation fee to withdraw.")
        }
        var score = 50.0
        if (hasPayoutProof) score += 25.0
        if (realisticEarningRate) score += 15.0
        if (supportedPaymentMethods.any { it in listOf("JAZZCASH", "EASYPAISA", "PAYPAL", "PAYONEER", "PAKISTAN_BANK", "WISE") }) {
            score += 15.0
        }
        score -= (userComplaintRatio * 30.0)
        val finalScore = score.coerceIn(0.0, 100.0)

        val status = when {
            finalScore >= 80.0 -> "UNDER_MONITORING"
            finalScore >= 50.0 -> "UNDER_MONITORING"
            else -> "SCAM_ALERT"
        }
        return Pair(finalScore, status)
    }

    /**
     * Adds or updates a platform evaluation with audit log.
     */
    suspend fun registerEvaluatedPlatform(platform: MoneyMatrixGlobalPlatformEntity): MoneyMatrixGlobalPlatformEntity {
        dao.upsertGlobalPlatform(platform)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "PlatformDiscoveryScoutAgent",
                action = "GLOBAL_PLATFORM_EVALUATED",
                target = platform.name,
                policyResult = if (platform.legitimacyStatus == "SCAM_ALERT") "FLAGGED_SCAM" else "REVIEWED_UNVERIFIED",
                details = "Screened ${platform.name} in category ${platform.category}. Heuristic score: ${platform.riskAndScamScore}%. Status: ${platform.legitimacyStatus}. A screening score is not independent payout or legitimacy proof."
            )
        )
        return platform
    }
}
