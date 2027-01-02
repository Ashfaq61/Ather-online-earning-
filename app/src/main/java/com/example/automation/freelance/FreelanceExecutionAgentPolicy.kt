package com.example.automation.freelance

import com.example.automation.browser.MarketplaceBrowserPolicy
import java.util.Locale

/**
 * Policy and work-plan layer for Meridian Freelance.
 *
 * This class deliberately does not perform network, UI, payment, or marketplace actions.
 * It gives the Android screen-control agent a fail-closed decision before any action,
 * and turns a saved job brief into auditable work stages.
 */
enum class FreelanceWorkStage {
    RESEARCH, QUALIFY, PROPOSAL_DRAFT, PROJECT_PLAN, SAMPLE, BUILD_DELIVERABLE,
    QUALITY_CHECK, PACKAGE, OWNER_REVIEW, SUBMIT_PROPOSAL, ACCEPT_CONTRACT,
    SEND_DELIVERY, INVOICE, RECORD_EARNINGS
}

enum class FreelanceScreenAction {
    INSPECT_SCREEN, READ_PAGE, SEARCH_JOBS, OPEN_JOB, FILL_NON_SECRET_FIELD,
    TYPE_DRAFT, CLICK_NON_COMMITMENT, SEND_MESSAGE, SUBMIT_PROPOSAL,
    ACCEPT_CONTRACT, UPLOAD_DELIVERABLE, MARK_DELIVERED, CHANGE_RATE,
    CHANGE_PAYOUT, WITHDRAW_FUNDS, DELETE_ACCOUNT_DATA
}

data class FreelanceAgentSession(
    val accessibilityEnabled: Boolean,
    val automationArmedByOwner: Boolean,
    val emergencyStop: Boolean,
    val currentUrl: String,
    val securityBarrier: String? = null
)

data class FreelanceActionDecision(
    val allowed: Boolean,
    val requiresOwnerApproval: Boolean,
    val reason: String
)

data class FreelanceWorkItem(
    val stage: FreelanceWorkStage,
    val title: String,
    val objective: String,
    val completionEvidence: String,
    val requiresOwnerApproval: Boolean = false
)

object FreelanceExecutionAgentPolicy {
    private val ownerApprovalActions = setOf(
        FreelanceScreenAction.SEND_MESSAGE,
        FreelanceScreenAction.SUBMIT_PROPOSAL,
        FreelanceScreenAction.ACCEPT_CONTRACT,
        FreelanceScreenAction.UPLOAD_DELIVERABLE,
        FreelanceScreenAction.MARK_DELIVERED,
        FreelanceScreenAction.CHANGE_RATE,
        FreelanceScreenAction.CHANGE_PAYOUT,
        FreelanceScreenAction.WITHDRAW_FUNDS,
        FreelanceScreenAction.DELETE_ACCOUNT_DATA
    )

    /**
     * Only read/research/draft/fill actions can run in an armed, user-authorized session.
     * Submission, messaging, uploads, contract, rate and money actions remain approval-gated.
     */
    fun evaluate(
        action: FreelanceScreenAction,
        session: FreelanceAgentSession
    ): FreelanceActionDecision {
        if (session.emergencyStop) {
            return FreelanceActionDecision(false, false, "Emergency Stop is active.")
        }
        if (!session.accessibilityEnabled || !session.automationArmedByOwner) {
            return FreelanceActionDecision(false, false, "Enable Accessibility and explicitly arm the automation session first.")
        }
        if (!session.securityBarrier.isNullOrBlank()) {
            return FreelanceActionDecision(false, true, "Security barrier detected; complete login, OTP or CAPTCHA manually before continuing.")
        }
        val nav = MarketplaceBrowserPolicy.evaluateNavigation(session.currentUrl)
        if (!nav.allowed) {
            return FreelanceActionDecision(false, false, "Blocked marketplace destination: ${nav.reason}")
        }
        if (action in ownerApprovalActions) {
            return FreelanceActionDecision(false, true, "Owner approval is required for this external commitment or account-changing action.")
        }
        return when (action) {
            FreelanceScreenAction.INSPECT_SCREEN,
            FreelanceScreenAction.READ_PAGE,
            FreelanceScreenAction.SEARCH_JOBS,
            FreelanceScreenAction.OPEN_JOB,
            FreelanceScreenAction.FILL_NON_SECRET_FIELD,
            FreelanceScreenAction.TYPE_DRAFT,
            FreelanceScreenAction.CLICK_NON_COMMITMENT ->
                FreelanceActionDecision(true, false, "Allowed in the explicitly armed marketplace session.")
            else -> FreelanceActionDecision(false, true, "Action is not on the automatic allowlist.")
        }
    }

    /**
     * Generates a project workflow without promising capability or inventing client requirements.
     * The actual deliverable is produced separately and must pass QA and owner review.
     */
    fun createWorkPlan(projectTitle: String, requirements: String): List<FreelanceWorkItem> {
        val title = projectTitle.trim().ifBlank { "Freelance project" }.take(180)
        val brief = requirements.trim().take(8_000)
        val hasFiles = Regex("file|source|document|design|code|deliverable|upload", RegexOption.IGNORE_CASE)
            .containsMatchIn(brief)
        return listOf(
            FreelanceWorkItem(FreelanceWorkStage.RESEARCH, "Understand the brief", "Extract scope, constraints, deadline, platform rules and client acceptance criteria for $title.", "Structured requirements and unresolved questions."),
            FreelanceWorkItem(FreelanceWorkStage.QUALIFY, "Check feasibility and risk", "Check required skills, Pakistan eligibility, budget, timeline, dependencies and scam indicators.", "Fit assessment; unmet or unknown requirements flagged."),
            FreelanceWorkItem(FreelanceWorkStage.PROJECT_PLAN, "Create execution plan", "Break the confirmed scope into small tasks, milestones and testable acceptance criteria.", "Milestones, estimates and client questions."),
            FreelanceWorkItem(FreelanceWorkStage.SAMPLE, "Prepare a clearly labelled sample", "Create a small illustrative sample only; do not misrepresent it as completed client work.", "Sample artifact and assumptions."),
            FreelanceWorkItem(FreelanceWorkStage.BUILD_DELIVERABLE, "Build project deliverable", "Produce the requested files only after the scope and required inputs are confirmed.", if (hasFiles) "Required output files and source assets listed and checked." else "Draft content/code and output format prepared."),
            FreelanceWorkItem(FreelanceWorkStage.QUALITY_CHECK, "Run quality checks", "Check correctness, completeness, originality, links, file integrity and acceptance criteria.", "QA checklist with pass/fail results and known limitations."),
            FreelanceWorkItem(FreelanceWorkStage.PACKAGE, "Package delivery", "Organize final files, concise handover notes and usage instructions.", "Delivery manifest and handover notes."),
            FreelanceWorkItem(FreelanceWorkStage.OWNER_REVIEW, "Owner review", "Present the complete deliverable, price/scope deviations and any unresolved issues for approval.", "Explicit owner approval record.", true),
            FreelanceWorkItem(FreelanceWorkStage.SEND_DELIVERY, "Send approved delivery", "Upload or mark delivered only after owner approval and only through the correct project order.", "Platform delivery receipt or verified submission status.", true),
            FreelanceWorkItem(FreelanceWorkStage.RECORD_EARNINGS, "Reconcile earnings", "Record only platform-confirmed gross, fees, net amount, currency and payment status.", "Platform evidence and reconciled ledger entry.")
        )
    }

    fun isSensitiveField(fieldType: String?, label: String = ""): Boolean {
        val type = fieldType.orEmpty().lowercase(Locale.ROOT)
        val hint = label.lowercase(Locale.ROOT)
        return type in setOf("password", "tel", "one-time-code") ||
            Regex(
                "password|passcode|otp|verification|security code|phone|mobile|" +
                    "bank|account\\s*(?:number|no\\.?|#)|iban|routing(?: number)?|aba number|" +
                    "swift|bic|sort code|credit card|debit card|card number|cardholder|" +
                    "card\\s*(?:expiry|expiration)|expiry date|expiration date|\\bcvv\\b|\\bcvc\\b|" +
                    "national id|passport|social security|\\bssn\\b|tax id|tax identification|\\btin\\b|" +
                    "date of birth|birth date|driver'?s license"
            ).containsMatchIn(hint)
    }


    /** Redacts potentially sensitive accessibility text before it enters previews or telemetry. */
    fun safeAccessibilityLabel(fieldType: String?, label: String): String =
        if (isSensitiveField(fieldType, label)) "[Sensitive field hidden]" else label

    /** A stale telemetry package must never authorize actions on a different live foreground app. */
    fun isAuthorizedForegroundPackage(expectedPackage: String, activePackage: String?): Boolean =
        expectedPackage.isNotBlank() && activePackage == expectedPackage

    /** Screenshot previews must fail closed whenever the current screen has a security barrier. */
    fun canCaptureScreenshot(securityBarrierDetected: String?): Boolean =
        securityBarrierDetected.isNullOrBlank()
}
