package com.example

import com.example.automation.freelance.FreelanceAgentSession
import com.example.automation.freelance.FreelanceExecutionAgentPolicy
import com.example.automation.freelance.FreelanceScreenAction
import com.example.automation.freelance.FreelanceWorkStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreelanceExecutionAgentPolicyTests {
    private fun armedSession(
        url: String = "https://www.upwork.com/nx/find-work/",
        barrier: String? = null,
        emergencyStop: Boolean = false
    ) = FreelanceAgentSession(
        accessibilityEnabled = true,
        automationArmedByOwner = true,
        emergencyStop = emergencyStop,
        currentUrl = url,
        securityBarrier = barrier
    )

    @Test
    fun researchAndDraftActionsRequireAnArmedSessionAndAllowedMarketplaceHost() {
        val allowed = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE, armedSession()
        )
        val unarmed = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE,
            FreelanceAgentSession(true, false, false, "https://www.upwork.com/")
        )
        val offsite = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE,
            armedSession("https://example.com/")
        )
        assertTrue(allowed.allowed)
        assertFalse(unarmed.allowed)
        assertFalse(offsite.allowed)
    }

    @Test
    fun missingOrUntrustedMarketplaceDestinationFailsClosed() {
        val missing = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE, armedSession(url = "")
        )
        val nonHttps = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE, armedSession(url = "http://www.upwork.com/")
        )
        val lookalikeHost = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE, armedSession(url = "https://upwork.com.example.org/")
        )
        assertFalse(missing.allowed)
        assertFalse(nonHttps.allowed)
        assertFalse(lookalikeHost.allowed)
    }

    @Test
    fun externalCommitmentsAndFinancialActionsAlwaysRequireOwnerApproval() {
        val protected = listOf(
            FreelanceScreenAction.SEND_MESSAGE,
            FreelanceScreenAction.SUBMIT_PROPOSAL,
            FreelanceScreenAction.ACCEPT_CONTRACT,
            FreelanceScreenAction.UPLOAD_DELIVERABLE,
            FreelanceScreenAction.MARK_DELIVERED,
            FreelanceScreenAction.CHANGE_PAYOUT,
            FreelanceScreenAction.WITHDRAW_FUNDS
        )
        protected.forEach { action ->
            val decision = FreelanceExecutionAgentPolicy.evaluate(action, armedSession())
            assertFalse("Unexpected automatic permission for $action", decision.allowed)
            assertTrue(decision.requiresOwnerApproval)
        }
    }

    @Test
    fun emergencyStopAndSecurityBarriersFailClosed() {
        val stopped = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE, armedSession(emergencyStop = true)
        )
        val challenged = FreelanceExecutionAgentPolicy.evaluate(
            FreelanceScreenAction.READ_PAGE,
            armedSession(barrier = "CAPTCHA detected")
        )
        assertFalse(stopped.allowed)
        assertFalse(challenged.allowed)
        assertTrue(challenged.requiresOwnerApproval)
    }

    @Test
    fun generatedWorkPlanContainsQualityAndOwnerReviewBeforeDelivery() {
        val plan = FreelanceExecutionAgentPolicy.createWorkPlan(
            "Build a business website",
            "Create website source files and deliver a tested build"
        )
        val stages = plan.map { it.stage }
        assertTrue(stages.indexOf(FreelanceWorkStage.QUALITY_CHECK) < stages.indexOf(FreelanceWorkStage.OWNER_REVIEW))
        assertTrue(stages.indexOf(FreelanceWorkStage.OWNER_REVIEW) < stages.indexOf(FreelanceWorkStage.SEND_DELIVERY))
        assertTrue(plan.first { it.stage == FreelanceWorkStage.OWNER_REVIEW }.requiresOwnerApproval)
        assertTrue(plan.first { it.stage == FreelanceWorkStage.SEND_DELIVERY }.requiresOwnerApproval)
        assertEquals(FreelanceWorkStage.RESEARCH, stages.first())
    }

    @Test
    fun staleTelemetryCannotAuthorizea differentForegroundPackage() {
        assertTrue(FreelanceExecutionAgentPolicy.isAuthorizedForegroundPackage("com.example.aether", "com.example.aether"))
        assertFalse(FreelanceExecutionAgentPolicy.isAuthorizedForegroundPackage("com.example.aether", "com.other.app"))
        assertFalse(FreelanceExecutionAgentPolicy.isAuthorizedForegroundPackage("com.example.aether", null))
        assertFalse(FreelanceExecutionAgentPolicy.isAuthorizedForegroundPackage("", "com.example.aether"))
    }

    @Test
    fun screenshotCaptureFailsClosedWhenSecurityBarrierIsPresent() {
        assertTrue(FreelanceExecutionAgentPolicy.canCaptureScreenshot(null))
        assertTrue(FreelanceExecutionAgentPolicy.canCaptureScreenshot(""))
        assertFalse(FreelanceExecutionAgentPolicy.canCaptureScreenshot("Sensitive financial or identity field detected"))
        assertFalse(FreelanceExecutionAgentPolicy.canCaptureScreenshot("CAPTCHA detected"))
        assertFalse(FreelanceExecutionAgentPolicy.canCaptureScreenshot("Login field detected"))
    }

    @Test
    fun passwordOtpAndPhoneFieldsAreNeverTreatedAsOrdinaryInputs() {
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("password"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "OTP verification code"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("tel"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Bank account number"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "IBAN"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Credit card number"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "CVV"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Passport number"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Account No."))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "SWIFT / BIC"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Sort code"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Card expiry date"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Social Security Number"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "SSN"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Date of birth"))
        assertTrue(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Driver's license"))
        assertFalse(FreelanceExecutionAgentPolicy.isSensitiveField("text", "Project description"))
        assertEquals("[Sensitive field hidden]", FreelanceExecutionAgentPolicy.safeAccessibilityLabel("text", "Bank account number"))
        assertEquals("[Sensitive field hidden]", FreelanceExecutionAgentPolicy.safeAccessibilityLabel("password", ""))
        assertEquals("Project description", FreelanceExecutionAgentPolicy.safeAccessibilityLabel("text", "Project description"))
    }
}
