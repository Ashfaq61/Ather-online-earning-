package com.example.automation.android

/**
 * Conservative location gate for public freelance feeds.
 * "Remote" alone is not proof that Pakistan applicants are accepted.
 */
internal object FreelancePakistanEligibility {
    fun isPakistanEligible(location: String, worldwideFeed: Boolean): Boolean {
        val value = location.trim().lowercase()
        if (value.isBlank()) return worldwideFeed
        if (Regex("\\b(pakistan|worldwide|anywhere|global|all countries)\\b").containsMatchIn(value)) return true
        return false
    }

    fun stageForAnalysis(content: String): String {
        val status = Regex("(?im)^\\s*ELIGIBILITY_STATUS:\\s*(ELIGIBLE|REVIEW|NOT_ELIGIBLE)\\s*$")
            .find(content)?.groupValues?.get(1)?.uppercase()
        return when (status) {
            "ELIGIBLE" -> "PROPOSAL_DRAFTED"
            "NOT_ELIGIBLE" -> "NOT_ELIGIBLE"
            else -> "ELIGIBILITY_REVIEW"
        }
    }
}
