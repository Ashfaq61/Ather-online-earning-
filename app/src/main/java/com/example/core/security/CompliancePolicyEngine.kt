package com.example.core.security

enum class ApprovalCategory(val label: String, val requiresHuman: Boolean) {
    NONE("Autonomous Permitted", false),
    FINANCIAL_TRANSACTION("Financial Transaction", true),
    WITHDRAWAL("Withdrawal", true),
    PAID_SUBSCRIPTION("Paid Subscription", true),
    PURCHASE("Purchase", true),
    PUBLISH_PRODUCT("Publish Product", true),
    EXTERNAL_MESSAGE_OR_PROPOSAL("Send External Message / Proposal", true),
    LEGAL_AGREEMENT("Legal Agreement", true),
    IDENTITY_VERIFICATION("Account Identity / OTP / CAPTCHA", true),
    SENSITIVE_ACCOUNT_CHANGE("Sensitive Account Change", true)
}

enum class PolicyVerdict {
    ALLOWED,
    REQUIRES_HUMAN_APPROVAL,
    BLOCKED_POLICY_VIOLATION
}

data class ComplianceAssessment(
    val verdict: PolicyVerdict,
    val category: ApprovalCategory,
    val reason: String
)

/**
 * Enforces strict ethical, platform ToS, and security boundaries across all AI agents.
 */
object CompliancePolicyEngine {

    private val prohibitedKeywords = listOf(
        "fake view", "fake views", "fake subscriber", "fake click", "click farm",
        "fake review", "spam", "botnet", "bypass captcha", "bypass anti-bot",
        "fake identity", "duplicate account", "scrape private", "steal credential",
        "artificial engagement", "ddos", "phishing", "self-modify production"
    )

    private val financialKeywords = listOf("withdraw", "payout", "transfer money", "bank transfer", "wire")
    private val purchaseKeywords = listOf("purchase", "buy ", "subscribe", "paid plan", "checkout", "credit card")
    private val publishKeywords = listOf("publish product", "publish listing", "deploy live", "release listing")
    private val outreachKeywords = listOf("send proposal", "send message", "email client", "submit bid", "dm ")
    private val legalKeywords = listOf("sign contract", "legal agreement", "terms acceptance", "nda")
    private val identityKeywords = listOf("kyc", "otp", "captcha", "identity verification", "passport", "cnic")
    private val accountKeywords = listOf("change password", "delete account", "2fa", "api key rotation", "create account")

    fun evaluateAction(actionDescription: String, explicitCategory: ApprovalCategory = ApprovalCategory.NONE): ComplianceAssessment {
        val normalized = actionDescription.lowercase()
        val violation = prohibitedKeywords.firstOrNull { it in normalized }
        if (violation != null) {
            return ComplianceAssessment(
                verdict = PolicyVerdict.BLOCKED_POLICY_VIOLATION,
                category = ApprovalCategory.NONE,
                reason = "Blocked by Security & Compliance: prohibited activity ('$violation') violates platform terms and ethical automation policy."
            )
        }

        if (explicitCategory.requiresHuman) {
            return ComplianceAssessment(
                verdict = PolicyVerdict.REQUIRES_HUMAN_APPROVAL,
                category = explicitCategory,
                reason = "Human approval required for ${explicitCategory.label}."
            )
        }

        val detectedCategory = when {
            financialKeywords.any { it in normalized } -> ApprovalCategory.FINANCIAL_TRANSACTION
            purchaseKeywords.any { it in normalized } -> ApprovalCategory.PURCHASE
            publishKeywords.any { it in normalized } -> ApprovalCategory.PUBLISH_PRODUCT
            outreachKeywords.any { it in normalized } -> ApprovalCategory.EXTERNAL_MESSAGE_OR_PROPOSAL
            legalKeywords.any { it in normalized } -> ApprovalCategory.LEGAL_AGREEMENT
            identityKeywords.any { it in normalized } -> ApprovalCategory.IDENTITY_VERIFICATION
            accountKeywords.any { it in normalized } -> ApprovalCategory.SENSITIVE_ACCOUNT_CHANGE
            else -> ApprovalCategory.NONE
        }

        return if (detectedCategory.requiresHuman) {
            ComplianceAssessment(
                verdict = PolicyVerdict.REQUIRES_HUMAN_APPROVAL,
                category = detectedCategory,
                reason = "Human-in-the-loop gate triggered for ${detectedCategory.label}."
            )
        } else {
            ComplianceAssessment(
                verdict = PolicyVerdict.ALLOWED,
                category = ApprovalCategory.NONE,
                reason = "Permitted reversible research/internal workflow."
            )
        }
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
            "ANDROID_NODE_INSPECT"
        )
        val granted = requestedPermissions.filter { it in allowedPool }
        val denied = requestedPermissions.filter { it !in allowedPool }
        return granted to denied
    }
}
