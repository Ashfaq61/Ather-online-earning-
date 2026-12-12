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

    /** Accepts likely detail pages only; search, feed, and dashboard URLs are not leads. */
    fun isLikelyJobDetailUrl(platformName: String, rawUrl: String?): Boolean {
        val decision = evaluateNavigation(rawUrl)
        if (!decision.allowed) return false
        val expectedMarketplace = when (platformName.lowercase(Locale.ROOT)) {
            "upwork" -> Marketplace.UPWORK
            "fiverr" -> Marketplace.FIVERR
            "freelancer" -> Marketplace.FREELANCER
            else -> return false
        }
        if (decision.marketplace != expectedMarketplace) return false
        val path = runCatching { URI(rawUrl!!.trim()).path.orEmpty().lowercase(Locale.ROOT) }
            .getOrDefault("")
        val segments = path.split('/').filter { it.isNotBlank() }
        fun detailAfter(segment: String, excluded: Set<String> = emptySet()): Boolean {
            val index = segments.indexOf(segment)
            val next = segments.getOrNull(index + 1).orEmpty()
            return index >= 0 && next.isNotBlank() && next !in excluded
        }
        return when (decision.marketplace) {
            Marketplace.UPWORK -> detailAfter("jobs", setOf("search", "saved", "feed", "categories", "most-recent"))
            Marketplace.FIVERR -> detailAfter("buyer_requests", setOf("manage", "dashboard", "all")) ||
                detailAfter("briefs", setOf("manage", "dashboard", "all"))
            Marketplace.FREELANCER -> detailAfter("projects", setOf("search", "browse", "manage")) ||
                detailAfter("contest", setOf("search", "browse", "manage"))
            null -> false
        }
    }

    /** Stable comparison key for duplicate detection; drops tracking/query/fragment and normalizes host/slashes. */
    fun canonicalMarketplaceUrl(rawUrl: String?): String? {
        val decision = evaluateNavigation(rawUrl)
        if (!decision.allowed) return null
        val uri = runCatching { URI(rawUrl!!.trim()).normalize() }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
        val path = uri.rawPath.orEmpty().trimEnd('/').ifBlank { "/" }
        return "https://$host$path"
    }

    /** Fiverr seller gigs are research items, never client job leads. */
    fun isLikelyFiverrServiceUrl(rawUrl: String?): Boolean {
        val decision = evaluateNavigation(rawUrl)
        if (!decision.allowed || decision.marketplace != Marketplace.FIVERR) return false
        val path = runCatching { URI(rawUrl!!.trim()).path.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.size != 2) return false
        val reserved = setOf("categories", "search", "s", "buyer_requests", "briefs", "inbox", "orders", "manage", "dashboard", "pro", "users", "support", "community", "login", "join", "signup", "seller", "levels", "about", "reviews", "portfolio", "contact", "packages", "faq")
        return segments[0] !in reserved && segments[1] !in reserved && segments[1].length >= 3
    }

    fun requiresHumanApproval(action: MarketplaceAction): Boolean = when (action) {
        MarketplaceAction.READ_PAGE, MarketplaceAction.SEARCH_JOBS,
        MarketplaceAction.DRAFT_MESSAGE, MarketplaceAction.FILL_NON_SECRET_FORM -> false
        else -> true
    }

    fun requiresHumanApprovalForLabel(label: String): Boolean =
        Regex("\\b(send|submit|accept|hire|place bid|withdraw|release milestone|create milestone|start contract)\\b")
            .containsMatchIn(label.lowercase(Locale.ROOT))

    fun mayAutofill(selectorType: String?): Boolean =
        !selectorType.equals("password", true) &&
        !selectorType.equals("one-time-code", true) &&
        !selectorType.equals("tel", true) &&
        !selectorType.equals("hidden", true)

    fun mayAutomateAuthentication(hasPasswordField: Boolean, hasOtpField: Boolean, hasCaptcha: Boolean): Boolean =
        !hasPasswordField && !hasOtpField && !hasCaptcha
}
