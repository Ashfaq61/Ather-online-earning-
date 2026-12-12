package com.example.automation.android

import com.example.data.local.ClientLeadEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreelanceProposalDraftTest {

    @Test
    fun draftUsesSavedProjectAndClientDetailsWithoutInventingCredentials() {
        val lead = ClientLeadEntity(
            id = "lead_test",
            clientName = "Test Client",
            platformName = "Upwork",
            projectTitle = "Build a small business website",
            stage = "AWAITING_APPROVAL",
            proposalDraft = "",
            budgetNote = "Budget to be discussed"
        )

        val draft = FreelanceProposalDraft.create(lead)

        assertTrue(draft.contains("Test Client"))
        assertTrue(draft.contains("Build a small business website"))
        assertTrue(draft.contains("Budget to be discussed"))
        assertTrue(draft.contains("only include experience, samples, timelines, and results that can be verified"))
        assertFalse(draft.contains("I have 10 years"))
        assertFalse(draft.contains("guaranteed results"))
    }

    @Test
    fun draftDoesNotRequireOrInventBudget() {
        val lead = ClientLeadEntity(
            id = "lead_test_2",
            clientName = "Client",
            platformName = "Freelancer",
            projectTitle = "Create a logo",
            stage = "DISCOVERED",
            proposalDraft = "",
            budgetNote = ""
        )

        val draft = FreelanceProposalDraft.create(lead)

        assertTrue(draft.contains("Create a logo"))
        assertFalse(draft.contains("Budget note for review"))
    }
}
