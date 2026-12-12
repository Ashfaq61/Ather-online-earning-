package com.example.quality

import com.example.data.network.DiscoveredRepository
import com.example.data.network.OpenSourceResearchClient

/**
 * Free-first tool discovery pipeline. Search results are untrusted candidates:
 * this class ranks and recommends them but never executes downloaded code.
 * Installation is only allowed through the existing PR + CI ToolRegistry gate.
 */
data class ToolCandidateAssessment(
    val candidate: DiscoveredRepository,
    val score: Int,
    val eligibleForIntegrationPr: Boolean,
    val reasons: List<String>,
    val blockers: List<String>
)

data class ToolDiscoveryReport(
    val query: String,
    val candidates: List<ToolCandidateAssessment>,
    val githubSearchSucceeded: Boolean,
    val huggingFaceSearchSucceeded: Boolean,
    val summary: String
)

class AutonomousToolDiscovery(
    private val researchClient: OpenSourceResearchClient
) {
    suspend fun research(
        query: String,
        githubToken: String? = null,
        huggingFaceToken: String? = null
    ): ToolDiscoveryReport {
        val cleanQuery = query.trim().take(160)
        if (cleanQuery.isBlank()) {
            return ToolDiscoveryReport(
                query = "",
                candidates = emptyList(),
                githubSearchSucceeded = false,
                huggingFaceSearchSucceeded = false,
                summary = "Enter a tool or capability to research."
            )
        }

        val github = researchClient.searchGitHub(cleanQuery, githubToken)
        val hf = researchClient.searchHuggingFace(cleanQuery, huggingFaceToken)
        val combined = (github.getOrNull().orEmpty() + hf.getOrNull().orEmpty())
            .distinctBy { it.url.trim().lowercase() }
            .map(::assess)
            .sortedWith(compareByDescending<ToolCandidateAssessment> { it.eligibleForIntegrationPr }
                .thenByDescending { it.score })
        val eligible = combined.count { it.eligibleForIntegrationPr }
        val summary = when {
            combined.isEmpty() -> "No candidates found. Check connectivity or broaden the search."
            eligible == 0 -> "Found ${combined.size} candidates, but none passed the initial license and source checks. No tool was installed."
            else -> "Reviewed ${combined.size} candidates; ${eligible} passed initial checks. Highest-ranked candidates are recommendations only and must pass isolated CI before registration."
        }
        return ToolDiscoveryReport(
            query = cleanQuery,
            candidates = combined,
            githubSearchSucceeded = github.isSuccess,
            huggingFaceSearchSucceeded = hf.isSuccess,
            summary = summary
        )
    }

    fun assess(candidate: DiscoveredRepository): ToolCandidateAssessment {
        val reasons = mutableListOf<String>()
        val blockers = mutableListOf<String>()
        val license = candidate.licenseName.trim().uppercase()
        val allowed = license in ALLOWED_LICENSES
        if (allowed) reasons += "Recognized permissive OSS license: ${candidate.licenseName}"
        else blockers += "License missing, unknown, or not allowlisted: ${candidate.licenseName}"

        val https = candidate.url.startsWith("https://", ignoreCase = true)
        if (https) reasons += "HTTPS source URL"
        else blockers += "Source URL is not HTTPS"

        val runtime = candidate.languageOrTask.lowercase()
        val runtimeFit = runtime in setOf("kotlin", "java", "android", "typescript", "javascript", "python") ||
            (candidate.source.equals("HuggingFace", ignoreCase = true) && runtime.isNotBlank())
        if (runtimeFit) reasons += "Known runtime; inspect adapter/dependency compatibility"
        else blockers += "Runtime compatibility needs manual review"

        val popularity = candidate.starsOrDownloads.coerceAtLeast(0L)
        val popularityPoints = when {
            popularity >= 100_000 -> 20
            popularity >= 10_000 -> 16
            popularity >= 1_000 -> 12
            popularity >= 100 -> 8
            popularity > 0 -> 4
            else -> 0
        }
        if (popularityPoints > 0) reasons += "Community/download signal: $popularity"

        val freshness = candidate.updatedAt.take(10)
        val freshPoints = if (freshness.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            val year = freshness.take(4).toIntOrNull() ?: 0
            if (year >= 2025) 10 else 2
        } else 0
        if (freshPoints > 0) reasons += "Recent activity signal: $freshness"
        else blockers += "Recent maintenance could not be established"

        val score = (40 + popularityPoints + freshPoints +
            if (runtimeFit) 10 else 0).coerceIn(0, 100)
        val eligible = allowed && https && runtimeFit
        return ToolCandidateAssessment(
            candidate = candidate,
            score = score,
            eligibleForIntegrationPr = eligible,
            reasons = reasons,
            blockers = blockers
        )
    }

    private companion object {
        val ALLOWED_LICENSES = setOf(
            "MIT", "APACHE-2.0", "APACHE 2.0", "BSD-2-CLAUSE",
            "BSD-3-CLAUSE", "ISC", "MPL-2.0", "UNLICENSE", "CC0-1.0"
        )
    }
}
