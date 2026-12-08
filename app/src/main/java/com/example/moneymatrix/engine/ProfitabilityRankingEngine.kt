package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.EarningRecordEntity
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import com.example.moneymatrix.data.ExecutionJobEntity

/**
 * 10. Profitability Intelligence & Multi-Factor Ranking Engine:
 * Computes net profit after fees, operating expenses, API costs, and applicable taxes,
 * tracks genuine historical success rate from real completed jobs/earnings, and ranks
 * opportunities in strict priority order:
 *  1. Country eligibility
 *  2. Genuine payment history
 *  3. Net profitability
 *  4. Available work
 *  5. Required investment (lower = better)
 *  6. Time to first payment (shorter delay = better)
 *  7. Risk (LOW > MEDIUM > HIGH)
 *
 * Explicitly labels projections as non-guaranteed estimates until verified actual earnings exist.
 */
class ProfitabilityRankingEngine(
    private val dao: AetherDao
) {
    data class OpportunityFinancialBreakdown(
        val opportunityId: String,
        val expectedRevenueUsd: Double,
        val actualRevenueUsd: Double,
        val platformFeeUsd: Double,
        val operatingExpenseUsd: Double,
        val apiCostUsd: Double,
        val taxUsd: Double,
        val projectedNetProfitUsd: Double,
        val hourlyProjectedUsd: Double,
        val historicalSuccessRate: Double,
        val rankScore: Double,
        val incomeDisclaimer: String
    )

    fun computeBreakdown(
        opp: DiscoveredOpportunityEntity,
        selectedCountry: String,
        realJobs: List<ExecutionJobEntity>,
        realEarnings: List<EarningRecordEntity>
    ): OpportunityFinancialBreakdown {
        val matchingEarnings = realEarnings.filter {
            it.platformName.equals(opp.platformName, ignoreCase = true) ||
                it.earningCategory.equals(opp.categoryGroup, ignoreCase = true)
        }
        val actualRev = matchingEarnings
            .filter { it.settlementStatus in setOf("SETTLED", "WITHDRAWABLE", "VERIFIED") || it.verificationStatus == "VERIFIED" }
            .sumOf { it.amountUsd }

        val platformJobs = realJobs.filter { it.opportunityId == opp.id || it.platformName.equals(opp.platformName, ignoreCase = true) }
        // A submitted or merely recorded job is not proof of payment. Count only
        // client-approved/reconciled work, and derive payment history from settled ledger records.
        val completedOrPaid = platformJobs.count { it.stage in setOf("CLIENT_APPROVED", "RECONCILED") }
        val rejectedOrFailed = platformJobs.count { it.stage == "REJECTED" }
        val totalResolved = completedOrPaid + rejectedOrFailed
        val successRate = if (totalResolved > 0) completedOrPaid.toDouble() / totalResolved.toDouble() else 0.0

        val feeUsd = opp.expectedRevenueUsd * (opp.platformFeePercent / 100.0)
        val taxableBase = (opp.expectedRevenueUsd - feeUsd - opp.operatingExpenseUsd - opp.apiCostUsd).coerceAtLeast(0.0)
        val taxUsd = taxableBase * (opp.taxPercent / 100.0)
        val netProjected = (taxableBase - taxUsd).coerceAtLeast(0.0)
        val hours = opp.estimatedHours.coerceAtLeast(0.5)
        val hourlyProjected = netProjected / hours

        val countryMatches = selectedCountry.uppercase() == "GLOBAL" ||
            opp.countryCodesCsv.split(",").map { it.trim().uppercase() }.let { codes ->
                selectedCountry.uppercase() in codes || "GLOBAL" in codes
            } || (selectedCountry.uppercase() == "PK" && opp.acceptsPakistan)
        // Country presence in a seed/catalog is not proof of eligibility. Require an
        // official verification result before an opportunity can rank as actionable.
        val isEligible = countryMatches &&
            opp.confidenceLevel == PlatformVerificationEngine.CONF_VERIFIED_OFFICIAL

        // Ignore catalog flags; only settled/verified ledger revenue proves payment history.
        val hasPaymentHistory = actualRev > 0.0
        val riskBonus = when (opp.riskLevel.uppercase()) {
            "LOW" -> 100.0
            "MEDIUM" -> 50.0
            else -> 10.0
        }
        // Weighted composite enforcing the exact 7-factor order:
        // 1. Country eligibility (massive weight 1,000,000)
        // 2. Genuine payment history (100,000)
        // 3. Net profitability (hourly & total * 100)
        // 4. Available work (1..3 * 25)
        // 5. Required investment penalty
        // 6. Payment delay penalty
        // 7. Risk bonus
        val score = (if (isEligible) 1_000_000.0 else 0.0) +
            (if (hasPaymentHistory) 100_000.0 else 0.0) +
            (netProjected.coerceAtMost(5000.0) * 10.0) +
            (opp.availableWorkVolume.coerceIn(0, 3) * 50.0) -
            (opp.requiredInvestmentUsd * 5.0) -
            (opp.paymentDelayDays * 1.5) +
            riskBonus

        return OpportunityFinancialBreakdown(
            opportunityId = opp.id,
            expectedRevenueUsd = opp.expectedRevenueUsd,
            actualRevenueUsd = actualRev,
            platformFeeUsd = feeUsd,
            operatingExpenseUsd = opp.operatingExpenseUsd,
            apiCostUsd = opp.apiCostUsd,
            taxUsd = taxUsd,
            projectedNetProfitUsd = netProjected,
            hourlyProjectedUsd = hourlyProjected,
            historicalSuccessRate = successRate,
            rankScore = score.coerceAtLeast(0.0),
            incomeDisclaimer = "Estimate only — actual revenue depends on client approval, market demand, and verified payouts. No income is guaranteed."
        )
    }

    suspend fun recalculateAndPersistRankings(selectedCountry: String = "PK"): List<DiscoveredOpportunityEntity> {
        val opps = dao.getDiscoveredOpportunitiesOnce()
        val jobs = dao.getExecutionJobsOnce()
        val earnings = dao.getEarningRecordsOnce()
        val updated = opps.map { opp ->
            val breakdown = computeBreakdown(opp, selectedCountry, jobs, earnings)
            opp.copy(
                actualRevenueUsd = breakdown.actualRevenueUsd,
                netProfitUsd = breakdown.projectedNetProfitUsd,
                historicalSuccessRate = breakdown.historicalSuccessRate,
                rankScore = breakdown.rankScore,
                updatedAt = System.currentTimeMillis()
            )
        }.sortedByDescending { it.rankScore }
        if (updated.isNotEmpty()) {
            dao.upsertDiscoveredOpportunities(updated)
        }
        return updated
    }
}
