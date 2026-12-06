package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity

/**
 * 11. Profit Intelligence Engine:
 * Tracks gross revenue, net profit, fee deductions, and calculates Return on Effort (ROE).
 * Ranks platforms by reliability and effective hourly yield ($/hr and PKR/hr).
 */
class ProfitIntelligenceEngine(
    private val dao: AetherDao,
    private val countryEngine: GlobalCountryEngine
) {

    data class NetProfitCalculation(
        val grossUsd: Double,
        val platformFeeUsd: Double,
        val payoutProcessingFeeUsd: Double,
        val netUsd: Double,
        val netPkr: Double,
        val profitMarginPercentage: Double
    )

    data class PlatformRoeScore(
        val platformName: String,
        val category: String,
        val hourlyRateUsd: Double,
        val hourlyRatePkr: Double,
        val roeIndex: Double,
        val legitimacyStatus: String,
        val scorePercent: Double
    )

    /**
     * Calculates net earnings after platform commission and payout withdrawal fees.
     */
    fun calculateNetProfit(
        grossUsd: Double,
        platformFeePercent: Double = 0.0, // e.g. 20% on Fiverr, 5% on Respondent
        fixedWithdrawalFeeUsd: Double = 0.0 // e.g. $1 on Payoneer
    ): NetProfitCalculation {
        val platformCut = grossUsd * (platformFeePercent / 100.0)
        val remainingAfterCut = (grossUsd - platformCut).coerceAtLeast(0.0)
        val netUsd = (remainingAfterCut - fixedWithdrawalFeeUsd).coerceAtLeast(0.0)
        val netPkr = countryEngine.convertToPkr(netUsd, "USD")
        val margin = if (grossUsd > 0) (netUsd / grossUsd) * 100.0 else 0.0

        return NetProfitCalculation(
            grossUsd = grossUsd,
            platformFeeUsd = platformCut,
            payoutProcessingFeeUsd = fixedWithdrawalFeeUsd,
            netUsd = netUsd,
            netPkr = netPkr,
            profitMarginPercentage = margin
        )
    }

    /**
     * Return on Effort (ROE) index:
     * ROE = Net Profit (USD) / Hours Invested
     */
    fun calculateRoe(netUsd: Double, hoursSpent: Double): Double {
        if (hoursSpent <= 0.0) return netUsd * 60.0
        return netUsd / hoursSpent
    }

    /**
     * Evaluates and ranks platforms by Return on Effort and verified payout score.
     */
    fun rankPlatformsByProfitability(
        platforms: List<MoneyMatrixGlobalPlatformEntity>
    ): List<PlatformRoeScore> {
        return platforms
            .filter { it.legitimacyStatus != "SCAM_ALERT" }
            .map { p ->
                // Derive estimated hourly rate based on category benchmark
                val estHourlyUsd = when (p.category) {
                    "FREELANCING" -> 15.0
                    "AI_SERVICES" -> 20.0
                    "WEBSITE_TESTING", "PRODUCT_TESTING" -> 25.0
                    "PAID_REVIEWS" -> 12.0
                    "DRAMA_WATCHING" -> 0.45
                    "ADS_WATCHING" -> 0.85
                    "PAID_SURVEYS" -> 2.50
                    else -> 3.0
                }
                val hourlyPkr = countryEngine.convertToPkr(estHourlyUsd, "USD")
                val roeIndex = (estHourlyUsd * (p.riskAndScamScore / 100.0))

                PlatformRoeScore(
                    platformName = p.name,
                    category = p.category,
                    hourlyRateUsd = estHourlyUsd,
                    hourlyRatePkr = hourlyPkr,
                    roeIndex = roeIndex,
                    legitimacyStatus = p.legitimacyStatus,
                    scorePercent = p.riskAndScamScore
                )
            }
            .sortedByDescending { it.roeIndex }
    }
}
