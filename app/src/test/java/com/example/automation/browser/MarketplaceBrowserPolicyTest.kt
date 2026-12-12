package com.example.automation.browser

import org.junit.Assert.*
import org.junit.Test

class MarketplaceBrowserPolicyTest {
    @Test fun acceptsOnlyHttpsMarketplaceHosts() {
        assertTrue(MarketplaceBrowserPolicy.evaluateNavigation("https://www.upwork.com/jobs").allowed)
        assertTrue(MarketplaceBrowserPolicy.evaluateNavigation("https://www.fiverr.com/").allowed)
        assertTrue(MarketplaceBrowserPolicy.evaluateNavigation("https://www.freelancer.com/").allowed)
        assertTrue(MarketplaceBrowserPolicy.evaluateNavigation("https://www.upwork.com/jobs/").allowed)
        assertFalse(MarketplaceBrowserPolicy.evaluateNavigation("http://www.upwork.com/").allowed)
        assertFalse(MarketplaceBrowserPolicy.evaluateNavigation("https://upwork.com.evil.example/").allowed)
        assertFalse(MarketplaceBrowserPolicy.evaluateNavigation("https://evil.example/").allowed)
        assertFalse(MarketplaceBrowserPolicy.evaluateNavigation("https://user:pass@upwork.com/").allowed)
        assertFalse(MarketplaceBrowserPolicy.evaluateNavigation("https://upwork.com:8443/").allowed)
    }

    @Test fun onlyMarketplaceJobDetailPagesCanBecomeLeads() {
        assertTrue(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Upwork", "https://www.upwork.com/jobs/Android-Developer_~021234"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Upwork", "https://www.upwork.com/jobs/search"))
        assertTrue(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Fiverr", "https://www.fiverr.com/buyer_requests/12345"))
        assertTrue(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Fiverr", "https://www.fiverr.com/briefs/12345"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Fiverr", "https://www.fiverr.com/buyer_requests/manage"))
        assertTrue(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Freelancer", "https://www.freelancer.com/projects/android/123456"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Freelancer", "https://www.freelancer.com/projects/search"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Upwork", "https://evil.example/jobs/123"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Upwork", "http://www.upwork.com/jobs/123"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Upwork", "https://www.fiverr.com/buyer_requests/12345"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyJobDetailUrl("Unknown", "https://www.upwork.com/jobs/123"))
    }

    @Test fun fiverrSellerGigsAreResearchNotClientJobs() {
        assertTrue(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://www.fiverr.com/username/translate-english-to-urdu"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://www.fiverr.com/categories/writing-translation"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://www.fiverr.com/buyer_requests/12345"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://www.fiverr.com/briefs/12345"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://evil.example/username/translate"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("http://www.fiverr.com/username/translate"))
        assertFalse(MarketplaceBrowserPolicy.isLikelyFiverrServiceUrl("https://www.upwork.com/username/translate"))
    }

    @Test fun canonicalMarketplaceUrlDeduplicatesTrackingAndHostVariants() {
        val original = "https://www.fiverr.com/username/translate-english-to-urdu"
        assertEquals(
            MarketplaceBrowserPolicy.canonicalMarketplaceUrl(original),
            MarketplaceBrowserPolicy.canonicalMarketplaceUrl("https://fiverr.com/username/translate-english-to-urdu/?utm_source=feed#reviews")
        )
        assertEquals(
            MarketplaceBrowserPolicy.canonicalMarketplaceUrl("https://www.upwork.com/jobs/abc"),
            MarketplaceBrowserPolicy.canonicalMarketplaceUrl("https://upwork.com/jobs/abc/?ref=search")
        )
        assertNull(MarketplaceBrowserPolicy.canonicalMarketplaceUrl("http://www.fiverr.com/username/gig"))
        assertNull(MarketplaceBrowserPolicy.canonicalMarketplaceUrl("https://evil.example/username/gig"))
    }

    @Test fun commitmentsRequireApproval() {
        assertFalse(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.SEARCH_JOBS))
        assertFalse(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.DRAFT_MESSAGE))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.SEND_MESSAGE))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.SUBMIT_PROPOSAL))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.ACCEPT_CONTRACT))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApproval(MarketplaceAction.REQUEST_WITHDRAWAL))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApprovalForLabel("Submit Proposal"))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApprovalForLabel("Accept Contract"))
        assertTrue(MarketplaceBrowserPolicy.requiresHumanApprovalForLabel("Withdraw Funds"))
        assertFalse(MarketplaceBrowserPolicy.requiresHumanApprovalForLabel("Search Jobs"))
    }

    @Test fun authenticationAndSecretFieldsAreNeverAutomated() {
        assertTrue(MarketplaceBrowserPolicy.mayAutofill("text"))
        assertFalse(MarketplaceBrowserPolicy.mayAutofill("password"))
        assertFalse(MarketplaceBrowserPolicy.mayAutofill("one-time-code"))
        assertFalse(MarketplaceBrowserPolicy.mayAutofill("tel"))
        assertFalse(MarketplaceBrowserPolicy.mayAutomateAuthentication(true, false, false))
        assertFalse(MarketplaceBrowserPolicy.mayAutomateAuthentication(false, true, false))
        assertFalse(MarketplaceBrowserPolicy.mayAutomateAuthentication(false, false, true))
    }
}
