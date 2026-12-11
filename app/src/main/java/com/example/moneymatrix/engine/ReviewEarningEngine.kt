package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity
import java.util.UUID

/**
 * 3. Review & Testing Earning Department:
 * Manages product testing, usability testing, app testing, and paid research feedback.
 * Strictly enforces honest, authentic feedback with incentive disclosure,
 * prohibiting fake reviews, paid astroturfing, or non-verified claims.
 */
class ReviewEarningEngine(
    private val dao: AetherDao
) {

    /**
     * Curated platforms offering legitimate product testing, usability evaluations, and paid research.
     */
    fun getKnownReviewPlatforms(): List<EvaluatedReviewPlatform> = listOf(
        EvaluatedReviewPlatform(
            name = "UserTesting",
            officialUrl = "https://www.usertesting.com",
            category = "USABILITY_TESTING",
            avgCompensationUsd = 0.0,
            avgDurationMinutes = 0,
            supportedCountries = emptyList(),
            notes = "Research lead only. Check the official tester application for current country eligibility, available tests, compensation, and payout methods; none are confirmed here."
        ),
        EvaluatedReviewPlatform(
            name = "Testlio",
            officialUrl = "https://testlio.com",
            category = "APP_TESTING",
            avgCompensationUsd = 0.0,
            avgDurationMinutes = 0,
            supportedCountries = emptyList(),
            notes = "Research lead only. Pakistan eligibility, available test assignments, rates, and payout methods must be confirmed in the official tester portal."
        ),
        EvaluatedReviewPlatform(
            name = "Trymata (formerly TryMyUI)",
            officialUrl = "https://www.trymata.com",
            category = "WEBSITE_TESTING",
            avgCompensationUsd = 0.0,
            avgDurationMinutes = 0,
            supportedCountries = emptyList(),
            notes = "Research lead only. Verify current eligibility, test availability, compensation, and payout terms on the official website."
        ),
        EvaluatedReviewPlatform(
            name = "dscout Diary Studies",
            officialUrl = "https://dscout.com",
            category = "USER_RESEARCH",
            avgCompensationUsd = 0.0,
            avgDurationMinutes = 45,
            supportedCountries = emptyList(),
            notes = "Research lead only. Study invitations, country eligibility, incentives, and payout options vary; verify each live listing."
        ),
        EvaluatedReviewPlatform(
            name = "Respondent.io",
            officialUrl = "https://www.respondent.io",
            category = "PAID_FEEDBACK",
            avgCompensationUsd = 0.0,
            avgDurationMinutes = 60,
            supportedCountries = emptyList(),
            notes = "Research lead only. Verify each study's country eligibility, incentive, fees, and payout method before applying."
        )
    )

    /**
     * Seeds initial curated review and testing opportunities if empty.
     */
    suspend fun seedInitialReviewOpportunitiesIfEmpty() {
        if (dao.getReviewOpportunitiesOnce().isEmpty()) {
            val initial = listOf(
                MoneyMatrixReviewOpportunityEntity(
                    id = "rev_opp_1",
                    platformName = "UserTesting",
                    officialUrl = "https://www.usertesting.com/be-a-tester",
                    category = "USABILITY_TESTING",
                    title = "Check live UserTesting opportunities and Pakistan eligibility",
                    compensationUsd = 0.0,
                    estimatedMinutes = 0,
                    hourlyEquivalentUsd = 0.0,
                    eligibilityCriteria = "No live study verified. Check official tester signup and country eligibility before applying.",
                    eligibleCountriesCsv = "",
                    submissionStatus = "DISCOVERED",
                    reviewOutline = "",
                    disclosureIncentiveRequired = true,
                    payoutProofVerified = false
                ),
                MoneyMatrixReviewOpportunityEntity(
                    id = "rev_opp_2",
                    platformName = "Testlio",
                    officialUrl = "https://testlio.com/for-testers",
                    category = "APP_TESTING",
                    title = "Check live Testlio tester projects and Pakistan eligibility",
                    compensationUsd = 0.0,
                    estimatedMinutes = 0,
                    hourlyEquivalentUsd = 0.0,
                    eligibilityCriteria = "No live project verified. Confirm current location eligibility and project invitation in the official tester portal.",
                    eligibleCountriesCsv = "",
                    submissionStatus = "DISCOVERED",
                    reviewOutline = "",
                    disclosureIncentiveRequired = true,
                    payoutProofVerified = false
                ),
                MoneyMatrixReviewOpportunityEntity(
                    id = "rev_opp_3",
                    platformName = "Respondent.io",
                    officialUrl = "https://www.respondent.io/respondents",
                    category = "USER_RESEARCH",
                    title = "Check live Respondent studies and Pakistan eligibility",
                    compensationUsd = 0.0,
                    estimatedMinutes = 0,
                    hourlyEquivalentUsd = 0.0,
                    eligibilityCriteria = "No live study verified. Check each study's country, demographic, incentive, and payout requirements before applying.",
                    eligibleCountriesCsv = "",
                    submissionStatus = "DISCOVERED",
                    reviewOutline = "",
                    disclosureIncentiveRequired = true,
                    payoutProofVerified = false
                )
            )
            dao.upsertReviewOpportunities(initial)
        }
    }

    /**
     * Calculates the hourly equivalent in USD.
     */
    fun calculateHourlyEquivalent(compensationUsd: Double, estimatedMinutes: Int): Double {
        if (estimatedMinutes <= 0) return 0.0
        val hours = estimatedMinutes / 60.0
        return compensationUsd / hours
    }

    /**
     * Generates a structured, compliant, authentic review outline.
     * Complies with FTC and advertising guidelines prohibiting fake reviews.
     */
    fun generateCompliantReviewOutline(
        productName: String,
        category: String,
        keyPros: List<String>,
        keyCons: List<String>,
        testConditions: String,
        honestVerdict: String
    ): String {
        return buildString {
            appendLine("### [AUTHENTIC REVIEW & TEST REPORT]")
            appendLine("**Subject:** $productName ($category)")
            appendLine("**Test Environment & Conditions:** $testConditions")
            appendLine()
            appendLine("#### 1. Key Strengths & Positive Observations:")
            if (keyPros.isEmpty()) {
                appendLine("- No strengths recorded yet; enter only observations from the actual test.")
                
            } else {
                keyPros.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("#### 2. Areas for Improvement / Friction Points:")
            if (keyCons.isEmpty()) {
                appendLine("- No issues recorded yet; enter only problems observed during the actual test.")
                
            } else {
                keyCons.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("#### 3. Honest Overall Verdict:")
            appendLine(honestVerdict.ifBlank { "No verdict recorded. Add an honest conclusion after completing the actual test." })
            appendLine()
            appendLine("---")
            appendLine(
                "**INCENTIVE DISCLOSURE:** State whether compensation, a free product, or another benefit was received. Do not claim independent or verified-program status unless that is true."
            )
        }
    }

    /**
     * Assigns and drafts the outline for an opportunity.
     */
    suspend fun assignAndDraftOutline(
        opportunityId: String,
        outlineText: String
    ): MoneyMatrixReviewOpportunityEntity? {
        val opp = dao.getReviewOpportunityByIdOnce(opportunityId) ?: return null
        val updated = opp.copy(
            reviewOutline = outlineText,
            submissionStatus = "OUTLINE_DRAFTED",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertReviewOpportunity(updated)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "ReviewTestingSpecialistAgent",
                action = "REVIEW_OUTLINE_DRAFTED",
                target = opp.title,
                policyResult = "ALLOWED",
                details = "Drafted compliant review outline for ${opp.title} on ${opp.platformName}."
            )
        )
        return updated
    }

    /**
     * Updates submission status (SUBMITTED, APPROVED, PAID, REJECTED).
     */
    suspend fun updateSubmissionStatus(
        opportunityId: String,
        newStatus: String,
        notes: String = ""
    ): MoneyMatrixReviewOpportunityEntity? {
        val opp = dao.getReviewOpportunityByIdOnce(opportunityId) ?: return null
        val allowedStatuses = setOf("DISCOVERED", "ASSIGNED", "OUTLINE_DRAFTED", "SUBMITTED", "APPROVED", "PAID", "REJECTED")
        if (newStatus !in allowedStatuses) return null
        // A status label alone is not payout evidence. PAID requires a separately
        // verified payout proof flag recorded by the evidence workflow.
        if (newStatus == "PAID" && !opp.payoutProofVerified) return null
        val updated = opp.copy(
            submissionStatus = newStatus,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertReviewOpportunity(updated)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "ReviewTestingSpecialistAgent",
                action = "REVIEW_STATUS_UPDATED",
                target = opp.title,
                policyResult = "ALLOWED",
                details = "Status changed to $newStatus for ${opp.title}. $notes"
            )
        )
        return updated
    }
}

data class EvaluatedReviewPlatform(
    val name: String,
    val officialUrl: String,
    val category: String,
    val avgCompensationUsd: Double,
    val avgDurationMinutes: Int,
    val supportedCountries: List<String>,
    val notes: String
)
