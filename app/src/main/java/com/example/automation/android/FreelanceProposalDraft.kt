package com.example.automation.android

import com.example.data.local.ClientLeadEntity

/**
 * Creates a truthful first-draft proposal from an existing, user-saved lead.
 * This function never sends messages or claims unverified experience/results.
 */
internal object FreelanceProposalDraft {
    fun create(lead: ClientLeadEntity): String {
        val title = lead.projectTitle.trim().take(180)
        val client = lead.clientName.trim().take(100).ifBlank { "there" }
        val budgetLine = lead.budgetNote.trim().take(160)
            .takeIf { it.isNotBlank() }
            ?.let { "\n\nBudget note for review: $it" }
            .orEmpty()

        return buildString {
            append("Hello ")
            append(client)
            append(",\n\n")
            append("I reviewed your project brief: “")
            append(title)
            append("”. I can help clarify the requirements and prepare a practical implementation plan. ")
            append("Before confirming scope, delivery time, or price, I would like to understand the expected deliverables, ")
            append("available materials, and acceptance criteria.")
            append(budgetLine)
            append("\n\n")
            append("If the requirements are a good fit, I can share a milestone-based plan and relevant work samples. ")
            append("I will only include experience, samples, timelines, and results that can be verified.")
            append("\n\nRegards,\nAETHER Studio")
        }
    }
}
