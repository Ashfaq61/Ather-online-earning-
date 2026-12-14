package com.example

import com.example.automation.browser.FreelancePlatformPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreelancePlatformPolicyTests {
    @Test
    fun marketplaceDestinationsUseHttpsAndExpectedDomains() {
        assertTrue(FreelancePlatformPolicy.destinations.isNotEmpty())
        assertTrue(FreelancePlatformPolicy.destinations.all { it.url.startsWith("https://") })
        assertTrue(FreelancePlatformPolicy.destinations.all { FreelancePlatformPolicy.isMarketplaceUrl(it.url) })
        assertTrue(FreelancePlatformPolicy.destinations.any { it.url.contains("freelancer.com") })
    }

    @Test
    fun proposalSubmissionRequiresStandingAuthorization() {
        val blocked = FreelancePlatformPolicy.decide(FreelancePlatformPolicy.Action.SUBMIT_PROPOSAL)
        val allowed = FreelancePlatformPolicy.decide(
            FreelancePlatformPolicy.Action.SUBMIT_PROPOSAL,
            standingProposalAuthorization = true
        )
        assertFalse(blocked.allowed)
        assertTrue(blocked.requiresOwnerApproval)
        assertTrue(allowed.allowed)
    }

    @Test
    fun legalFinancialAndSecurityActionsAlwaysRequireOwnerApproval() {
        val protectedActions = listOf(
            FreelancePlatformPolicy.Action.ACCEPT_CONTRACT,
            FreelancePlatformPolicy.Action.REFUND,
            FreelancePlatformPolicy.Action.CHANGE_PAYOUT_OR_SECURITY
        )
        protectedActions.forEach {
            val decision = FreelancePlatformPolicy.decide(it, standingProposalAuthorization = true)
            assertFalse(decision.allowed)
            assertTrue(decision.requiresOwnerApproval)
        }
    }
}
