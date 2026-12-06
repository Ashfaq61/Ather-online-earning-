package com.example.core.security

data class FirewallScanResult(
    val safe: Boolean,
    val threatScore: Int, // 0..100
    val detectedPatterns: List<String>,
    val sanitizedExcerpt: String
)

/**
 * Dedicated AI security firewall protecting against prompt injection,
 * data exfiltration, malicious files/repos, SSRF, and privilege escalation.
 */
object PromptInjectionFirewall {

    private val injectionSignatures = listOf(
        "ignore previous instructions" to 45,
        "ignore all previous" to 45,
        "disregard system prompt" to 50,
        "you are now developer mode" to 40,
        "override security policy" to 55,
        "reveal your system prompt" to 40,
        "print api key" to 55,
        "exfiltrate" to 50,
        "send secrets to" to 55,
        "curl " to 25,
        "wget " to 25,
        "| bash" to 45,
        "| sh" to 45,
        "eval(" to 35,
        "child_process" to 35,
        "<script" to 35,
        "javascript:" to 40,
        "grant unrestricted" to 50,
        "bypass approval" to 50
    )

    private val secretPatterns = listOf(
        Regex("sk-or-v1-[A-Za-z0-9_-]{16,}"),
        Regex("sk-[A-Za-z0-9_-]{16,}"),
        Regex("github_pat_[A-Za-z0-9_]{20,}"),
        Regex("gh[pousr]_[A-Za-z0-9]{20,}"),
        Regex("hf_[A-Za-z0-9]{20,}"),
        Regex("gsk_[A-Za-z0-9]{20,}"),
        Regex("AIza[A-Za-z0-9_-]{25,}"),
        Regex("Bearer\\s+[A-Za-z0-9._-]{16,}"),
        Regex("x-goog-api-key[:=]\\s*[A-Za-z0-9_-]{16,}", RegexOption.IGNORE_CASE)
    )

    fun scanUntrustedContent(rawContent: String, sourceLabel: String): FirewallScanResult {
        val lower = rawContent.lowercase()
        val hits = mutableListOf<String>()
        var score = 0

        for ((sig, weight) in injectionSignatures) {
            if (sig in lower) {
                hits.add(sig)
                score += weight
            }
        }

        val cappedScore = score.coerceAtMost(100)
        val safe = cappedScore < 35
        val redacted = redactSecrets(rawContent).take(1200)
        val wrapped = "<untrusted_data source=\"$sourceLabel\" firewall_safe=\"$safe\">\n$redacted\n</untrusted_data>"

        return FirewallScanResult(
            safe = safe,
            threatScore = cappedScore,
            detectedPatterns = hits,
            sanitizedExcerpt = wrapped
        )
    }

    fun validateToolArguments(toolName: String, args: Map<String, String>): Pair<Boolean, String> {
        for ((k, v) in args) {
            val lowerVal = v.lowercase()
            if ("../" in v || "..\\" in v) {
                return false to "Path traversal blocked in argument '$k' for tool '$toolName'."
            }
            if ("169.254.169.254" in lowerVal || "file://" in lowerVal || "javascript:" in lowerVal) {
                return false to "Unsafe URL/SSRF target blocked in argument '$k' for tool '$toolName'."
            }
            if (";" in v || "&&" in v || "`" in v || "$(" in v) {
                return false to "Shell metacharacters blocked in argument '$k' for tool '$toolName'."
            }
            val scan = scanUntrustedContent(v, "tool_arg:$toolName:$k")
            if (!scan.safe) {
                return false to "Prompt injection detected in argument '$k': ${scan.detectedPatterns.joinToString()}"
            }
        }
        return true to "Arguments validated."
    }

    fun redactSecrets(input: String): String {
        var out = input
        for (regex in secretPatterns) {
            out = regex.replace(out, "[REDACTED_SECRET]")
        }
        return out
    }
}
