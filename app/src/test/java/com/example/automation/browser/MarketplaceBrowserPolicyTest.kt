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
