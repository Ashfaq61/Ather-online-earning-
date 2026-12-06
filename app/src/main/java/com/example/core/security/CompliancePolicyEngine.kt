package com.example.core.security

enum class PolicyTier(val code: String, val label: String) {
    A_SAFE_AUTONOMOUS("A", "Tier A — Safe Autonomous"),
    B_CONTROLLED("B", "Tier B — Controlled (Branch/PR + Verification)"),
    C_FINANCIAL_IRREVERSIBLE("C", "Tier C — Financial / Irreversible (Explicit Per-Action Approval)")
}

enum class ApprovalCategory(val label: String, val requiresHuman: Boolean, val defaultTier: PolicyTier) {
    NONE("Autonomous Permitted", false, PolicyTier.A_SAFE_AUTONOMOUS),
    FINANCIAL_TRANSACTION("Financial Transaction", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    WITHDRAWAL("Withdrawal", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    PAID_SUBSCRIPTION("Paid Subscription", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    PURCHASE("Purchase", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    DELETE_IMPORTANT_DATA("Delete Important Data", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    LEGAL_AGREEMENT("Legal Agreement", true, PolicyTier.C_FINANCIAL_IRREVERSIBLE),
    PUBLISH_PRODUCT("Publish Product / Code Deploy", true, PolicyTier.B_CONTROLLED),
    BRANCH_OR_PR_MERGE("Branch / Pull Request Merge", true, PolicyTier.B_CONTROLLED),
    EXTERNAL_MESSAGE_OR_PROPOSAL("Send External Message / Proposal", true, PolicyTier.B_CONTROLLED),
    IDENTITY_VERIFICATION("Account Identity / OTP / CAPTCHA", true, PolicyTier.B_CONTROLLED),
    SENSITIVE_ACCOUNT_CHANGE("Sensitive Account Change", true, PolicyTier.B_CONTROLLED)
}

enum class PolicyVerdict {
    ALLOWED,
    REQUIRES_HUMAN_APPROVAL,
    BLOCKED_POLICY_VIOLATION
}

data class ComplianceAssessment(
    val verdict: PolicyVerdict,
    val category: ApprovalCategory,
    val reason: String,
    val tier: PolicyTier = category.defaultTier,
    val estimatedCostUsd: Double = 0.0
)

/**
 * Central Policy Engine used by every AETHER AI action:
 * - Classifies every action as Tier A (safe autonomous), Tier B (controlled + PR/verification),
 *   or Tier C (financial/irreversible requiring explicit per-action approval).
 * - Enforces default spending limit = $0.00 (never exceeds approvedSpendLimitUsd).
 * - Blocks bypassing authentication, CAPTCHA, Android permissions, or pushing directly to main.
 */
object CompliancePolicyEngine {

    const val DEFAULT_SPENDING_LIMIT_USD = 0.0

    private val prohibitedKeywords = listOf(
        "fake view", "fake views", "fake subscriber", "fake click", "click farm",
        "fake review", "spam", "botnet", "bypass captcha", "bypass anti-bot",
        "bypass auth", "bypass permission", "fake identity", "duplicate account",
        "scrape private", "steal credential", "artificial engagement", "ddos",
        "phishing", "self-modify production", "push directly to main", "force-push", "force push"
    )

    private val financialKeywords = listOf("withdraw", "payout", "transfer money", "bank transfer", "wire")
    private val purchaseKeywords = listOf("purchase", "buy ", "subscribe", "paid plan", "checkout", "credit card")
    private val deleteKeywords = listOf("delete database", "drop table", "wipe ledger", "delete important data", "purge account")
    private val legalKeywords = listOf("sign contract", "legal agreement", "terms acceptance", "nda")
    private val publishKeywords = listOf("publish product", "publish listing", "deploy live", "release listing", "deploy code")
    private val branchKeywords = listOf("merge pr", "merge pull request", "open pull request", "push branch")
    private val outreachKeywords = listOf("send proposal", "send message", "email client", "submit bid", "dm")
    private val identityKeywords = listOf("kyc", "otp", "captcha", "identity verification", "passport", "cnic")
    private val accountKeywords = listOf("change password", "delete account", "2fa", "api key rotation", "create account")

    private fun matchesKeyword(text: String, keyword: String): Boolean {
        val pattern = Regex("(^|[^a-z0-9])${Regex.escape(keyword.trim())}([^a-z0-9]|$)")
        return pattern.containsMatchIn(text)
    }

    fun evaluateAction(
        actionDescription: String,
        explicitCategory: ApprovalCategory = ApprovalCategory.NONE,
        estimatedCostUsd: Double = 0.0,
        approvedSpendLimitUsd: Double = DEFAULT_SPENDING_LIMIT_USD,
        isApprovedByHuman: Boolean = false
    ): ComplianceAssessment {
        val normalized = actionDescription.lowercase()
        val violation = prohibitedKeywords.firstOrNull { it in normalized }
        if (violation != null) {
            return ComplianceAssessment(
                verdict = PolicyVerdict.BLOCKED_POLICY_VIOLATION,
                category = ApprovalCategory.NONE,
                reason = "Blocked by Security & Compliance: prohibited activity ('$violation') violates platform terms and ethical automation policy.",
                tier = PolicyTier.C_FINANCIAL_IRREVERSIBLE,
                estimatedCostUsd = estimatedCostUsd
            )
        }

        if (estimatedCostUsd > approvedSpendLimitUsd + 1e-9) {
            return ComplianceAssessment(
                verdict = PolicyVerdict.BLOCKED_POLICY_VIOLATION,
                category = ApprovalCategory.PURCHASE,
                reason = "Blocked by Policy Engine: estimated cost $${"%.2f".format(estimatedCostUsd)} exceeds approved spend limit $${"%.2f".format(approvedSpendLimitUsd)}.",
                tier = PolicyTier.C_FINANCIAL_IRREVERSIBLE,
                estimatedCostUsd = estimatedCostUsd
            )
        }

        val detectedCategory = if (explicitCategory.requiresHuman) {
            explicitCategory
        } else {
            when {
                financialKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.FINANCIAL_TRANSACTION
                purchaseKeywords.any { matchesKeyword(normalized, it) } || estimatedCostUsd > 0.0 -> ApprovalCategory.PURCHASE
                deleteKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.DELETE_IMPORTANT_DATA
                legalKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.LEGAL_AGREEMENT
                publishKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.PUBLISH_PRODUCT
                branchKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.BRANCH_OR_PR_MERGE
                outreachKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.EXTERNAL_MESSAGE_OR_PROPOSAL
                identityKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.IDENTITY_VERIFICATION
                accountKeywords.any { matchesKeyword(normalized, it) } -> ApprovalCategory.SENSITIVE_ACCOUNT_CHANGE
                else -> ApprovalCategory.NONE
            }
        }

        val tier = detectedCategory.defaultTier
        if (detectedCategory.requiresHuman && !isApprovedByHuman) {
            return ComplianceAssessment(
                verdict = PolicyVerdict.REQUIRES_HUMAN_APPROVAL,
                category = detectedCategory,
                reason = "${tier.label}: Explicit user approval required for ${detectedCategory.label}.",
                tier = tier,
                estimatedCostUsd = estimatedCostUsd
            )
        }

        return ComplianceAssessment(
            verdict = PolicyVerdict.ALLOWED,
            category = detectedCategory,
            reason = if (isApprovedByHuman) {
                "${tier.label}: Approved explicitly by human operator."
            } else {
                "${PolicyTier.A_SAFE_AUTONOMOUS.label}: Permitted safe autonomous research/analysis/local draft/test/report."
            },
            tier = tier,
            estimatedCostUsd = estimatedCostUsd
        )
    }

    fun validateAgentPermissions(requestedPermissions: List<String>): Pair<List<String>, List<String>> {
        val allowedPool = setOf(
            "READ_PUBLIC_WEB",
            "SEARCH_GITHUB_HF",
            "DRAFT_PROPOSAL",
            "ANALYZE_FINANCE",
            "DRAFT_PRODUCT_SPEC",
            "READ_COMPANY_MEMORY",
            "WRITE_COMPANY_MEMORY",
            "BROWSER_ASSIST_SANDBOX",
            "ANDROID_NODE_INSPECT",
            "NETWORK_READ",
            "PARSE_HTML",
            "READ_WEB"
        )
        val granted = requestedPermissions.filter { it in allowedPool }
        val denied = requestedPermissions.filter { it !in allowedPool }
        return granted to denied
    }
}
