package com.example.automation.browser

import java.net.URI
import java.util.Locale

/** Fail-closed policy for marketplace navigation and actions. Never stores cookies or credentials. */
enum class Marketplace(private val acceptedHosts: Set<String>) {
    UPWORK(setOf("upwork.com", "www.upwork.com")),
    FIVERR(setOf("fiverr.com", "www.fiverr.com")),
    FREELANCER(setOf("freelancer.com", "www.freelancer.com"));

    fun acceptsHost(host: String): Boolean = host.lowercase(Locale.ROOT).trimEnd('.') in acceptedHosts

    companion object {
        fun fromHost(host: String?): Marketplace? =
            if (host.isNullOrBlank()) null else entries.firstOrNull { it.acceptsHost(host) }
    }
}

enum class MarketplaceAction {
    READ_PAGE, SEARCH_JOBS, DRAFT_MESSAGE, FILL_NON_SECRET_FORM,
    SEND_MESSAGE, SUBMIT_PROPOSAL, ACCEPT_CONTRACT, CHANGE_RATE_OR_BID,
    CREATE_MILESTONE, RELEASE_MILESTONE, REQUEST_WITHDRAWAL, CHANGE_ACCOUNT_SECURITY
}

data class NavigationDecision(val allowed: Boolean, val marketplace: Marketplace? = null, val reason: String)

object MarketplaceBrowserPolicy {
    fun evaluateNavigation(rawUrl: String?): NavigationDecision {
        if (rawUrl.isNullOrBlank()) return NavigationDecision(false, reason = "Missing URL")
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull()
            ?: return NavigationDecision(false, reason = "Malformed URL")
        if (!uri.scheme.equals("https", ignoreCase = true))
            return NavigationDecision(false, reason = "Only HTTPS navigation is permitted")
        if (uri.userInfo != null || uri.port !in listOf(-1, 443))
            return NavigationDecision(false, reason = "URL credentials and non-standard ports are blocked")
        val host = uri.host ?: return NavigationDecision(false, reason = "Missing host")
        val site = Marketplace.fromHost(host)
            ?: return NavigationDecision(false, reason = "Host is outside the marketplace allowlist")
        return NavigationDecision(true, site, "HTTPS marketplace host accepted")
    }

    fun requiresHumanApproval(action: MarketplaceAction): Boolean = when (action) {
        MarketplaceAction.READ_PAGE, MarketplaceAction.SEARCH_JOBS,
        MarketplaceAction.DRAFT_MESSAGE, MarketplaceAction.FILL_NON_SECRET_FORM -> false
        else -> true
    }

    fun requiresHumanApprovalForLabel(label: String): Boolean =
        Regex("\\\\b(send|submit|accept|hire|place bid|withdraw|release milestone|create milestone|start contract)\\\\b")
            .containsMatchIn(label.lowercase(Locale.ROOT))

    fun mayAutofill(selectorType: String?): Boolean =
        !selectorType.equals("password", true) &&
        !selectorType.equals("one-time-code", true) &&
        !selectorType.equals("tel", true) &&
        !selectorType.equals("hidden", true)

    fun mayAutomateAuthentication(hasPasswordField: Boolean, hasOtpField: Boolean, hasCaptcha: Boolean): Boolean =
        !hasPasswordField && !hasOtpField && !hasCaptcha
}
