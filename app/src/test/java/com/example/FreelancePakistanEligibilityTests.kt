package com.example

import com.example.automation.android.FreelancePakistanEligibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreelancePakistanEligibilityTests {
    @Test fun explicitPakistanAndWorldwideLocationsAreEligible() {
        assertTrue(FreelancePakistanEligibility.isPakistanEligible("Pakistan", false))
        assertTrue(FreelancePakistanEligibility.isPakistanEligible("Worldwide", false))
        assertTrue(FreelancePakistanEligibility.isPakistanEligible("Anywhere / Global", false))
    }

    @Test fun remoteAloneOrCountrySpecificLocationIsNotEligible() {
        assertFalse(FreelancePakistanEligibility.isPakistanEligible("Remote", false))
        assertFalse(FreelancePakistanEligibility.isPakistanEligible("United States only", false))
        assertFalse(FreelancePakistanEligibility.isPakistanEligible("", false))
    }

    @Test fun blankLocationIsAcceptedOnlyWhenFeedExplicitlyUsesWorldwideScope() {
        assertTrue(FreelancePakistanEligibility.isPakistanEligible("", true))
        assertFalse(FreelancePakistanEligibility.isPakistanEligible("Remote", true))
    }

    @Test fun proposalStageRequiresExplicitEligibilityStatus() {
        assertEquals("PROPOSAL_DRAFTED", FreelancePakistanEligibility.stageForAnalysis("ELIGIBILITY_STATUS: ELIGIBLE"))
        assertEquals("NOT_ELIGIBLE", FreelancePakistanEligibility.stageForAnalysis("ELIGIBILITY_STATUS: NOT_ELIGIBLE"))
        assertEquals("ELIGIBILITY_REVIEW", FreelancePakistanEligibility.stageForAnalysis("No status returned"))
    }
}
