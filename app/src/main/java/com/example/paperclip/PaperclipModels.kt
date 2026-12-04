package com.example.paperclip

enum class PaperclipAdapterType(val displayName: String, val supportsLocalZeroCost: Boolean) {
    OPENROUTER_WORKER("OpenRouter Cloud", false),
    GROQ_WORKER("Groq Fast Inference", false),
    HF_WORKER("Hugging Face Inference", false),
    OLLAMA_LOCAL("Ollama Local Runtime", true),
    PLAYWRIGHT_BROWSER("Playwright Browser Agent", true),
    CLAUDE_CODE_CLI("Claude Code CLI", false),
    CODEX_CLI("Codex CLI Runtime", false),
    HTTP_WEBHOOK("Custom HTTP Webhook", false)
}

enum class PaperclipWorkflowType(val label: String) {
    EARNING_RESEARCH("Online Earning Research"),
    BROWSER_AUTOMATION("Browser Automation"),
    ANDROID_AUTOMATION("Android Accessibility"),
    AI_SOFTWARE_DEV("AI Software Dev"),
    DIGITAL_PRODUCT("Digital Product"),
    CUSTOMER_ACQUISITION("Customer Acquisition"),
    FINANCIAL_REPORTING("Verified Finance")
}

data class PaperclipCompanyDto(
    val id: String = "cmp_aether_ai",
    val name: String = "AETHER AI",
    val issuePrefix: String = "AETH",
    val budgetMonthlyCents: Int = 5000,
    val spentMonthlyCents: Int = 0,
    val upstreamCompanyId: String? = null
)

data class PaperclipAgentDto(
    val id: String,
    val companyId: String = "cmp_aether_ai",
    val name: String,
    val role: String,
    val department: String,
    val reportsToId: String? = "agent_ceo",
    val adapterType: String = PaperclipAdapterType.OPENROUTER_WORKER.name,
    val modelProvider: String = "OPENROUTER",
    val modelId: String = "",
    val permissions: List<String> = emptyList(),
    val budgetMonthlyCents: Int = 500,
    val spentMonthlyCents: Int = 0,
    val status: String = "ACTIVE",
    val lastHeartbeatAt: String? = null
)

data class PaperclipGoalDto(
    val id: String,
    val companyId: String = "cmp_aether_ai",
    val title: String,
    val description: String,
    val department: String,
    val status: String = "ACTIVE"
)

data class PaperclipIssueDto(
    val id: String,
    val companyId: String = "cmp_aether_ai",
    val goalId: String? = null,
    val identifier: String,
    val title: String,
    val description: String,
    val department: String,
    val workflowType: String = PaperclipWorkflowType.EARNING_RESEARCH.name,
    val assigneeAgentId: String? = null,
    val checkedOutByAgentId: String? = null,
    val status: String = "TODO",
    val priority: String = "MEDIUM",
    val requiresApproval: Boolean = false,
    val verificationEvidence: String = "",
    val updatedAt: String = ""
)

data class PaperclipHeartbeatDto(
    val id: String,
    val agentId: String,
    val issueId: String? = null,
    val adapterType: String,
    val status: String,
    val costCents: Int = 0,
    val summary: String,
    val startedAt: String = "",
    val finishedAt: String = ""
)

data class PaperclipOverview(
    val cloudConnected: Boolean = false,
    val company: PaperclipCompanyDto = PaperclipCompanyDto(),
    val agents: List<PaperclipAgentDto> = emptyList(),
    val goals: List<PaperclipGoalDto> = emptyList(),
    val issues: List<PaperclipIssueDto> = emptyList(),
    val heartbeats: List<PaperclipHeartbeatDto> = emptyList()
)

data class PaperclipUpstreamInfo(
    val configured: Boolean = false,
    val reachable: Boolean = false,
    val baseUrlRedacted: String = "Not configured",
    val upstreamVersion: String? = null,
    val error: String? = null
)

data class PaperclipCountsDto(
    val agents: Int = 0,
    val goals: Int = 0,
    val issues: Int = 0,
    val heartbeats: Int = 0
)

data class PaperclipStatusDto(
    val bridgeActive: Boolean = false,
    val databaseConnected: Boolean = false,
    val emergencyStopActive: Boolean = false,
    val upstream: PaperclipUpstreamInfo = PaperclipUpstreamInfo(),
    val company: PaperclipCompanyDto = PaperclipCompanyDto(),
    val counts: PaperclipCountsDto = PaperclipCountsDto(),
    val summaryMessage: String = "Local Paperclip mirror active. Configure HTTPS URL + Keystore Bearer token in Settings for private cloud orchestration."
)
