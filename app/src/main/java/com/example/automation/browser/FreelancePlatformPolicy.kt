package com.example.automation.browser

/**
 * Guardrails for using the existing embedded WebView for freelance marketplaces.
 * This is intentionally API-free: it only supplies approved destinations and action policy.
 */
object FreelancePlatformPolicy {
    data class Destination(val label: String, val url: String, val purpose: String)

    val destinations = listOf(
        Destination(
            label = "Upwork — Find Work",
            url = "https://www.upwork.com/nx/find-work/",
            purpose = "Search projects and review client requirements."
        ),
        Destination(
            label = "Fiverr — Seller Home",
            url = "https://www.fiverr.com/",
            purpose = "Open the seller account, manage gigs and buyer messages after sign-in."
        ),
        Destination(
            label = "Freelancer — Browse Projects",
            url = "https://www.freelancer.com/search/projects/",
            purpose = "Browse public projects and review client requirements after sign-in."
        )
    )

    enum class Action {
        SEARCH_JOBS,
        READ_JOB,
        DRAFT_PROPOSAL,
        SUBMIT_PROPOSAL,
        ACCEPT_CONTRACT,
        SEND_BUYER_MESSAGE,
        DELIVER_ORDER,
        REFUND,
        CHANGE_PAYOUT_OR_SECURITY
    }

    data class Decision(val allowed: Boolean, val requiresOwnerApproval: Boolean, val reason: String)

    fun decide(action: Action, standingProposalAuthorization: Boolean = false): Decision =
        when (action) {
            Action.SEARCH_JOBS, Action.READ_JOB, Action.DRAFT_PROPOSAL ->
                Decision(true, false, "Research and drafting are permitted.")
            Action.SUBMIT_PROPOSAL ->
                if (standingProposalAuthorization) {
                    Decision(true, false, "Submit only a truthful, job-specific proposal within the owner's approved profile, rates and daily limits.")
                } else {
                    Decision(false, true, "Owner must authorize proposal submission before AETHER sends it.")
                }
            Action.SEND_BUYER_MESSAGE ->
                Decision(true, false, "Routine truthful replies may be sent within the owner's approved service and pricing boundaries.")
            Action.DELIVER_ORDER ->
                Decision(false, true, "Verify scope, files and delivery contents; owner approval is required until a delivery policy is configured.")
            Action.ACCEPT_CONTRACT, Action.REFUND, Action.CHANGE_PAYOUT_OR_SECURITY ->
                Decision(false, true, "This action changes a legal, financial or account-security position and requires owner approval.")
        }

    fun isMarketplaceUrl(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "upwork.com" || host.endsWith(".upwork.com") ||
            host == "fiverr.com" || host.endsWith(".fiverr.com") ||
            host == "freelancer.com" || host.endsWith(".freelancer.com")
    }
}
