package com.example.ai

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean,
    val supportsFreeTier: Boolean,
    val estimatedCostPer1kTokensUsd: Double
) {
    GEMINI_DIRECT(
        displayName = "Google Gemini Direct API",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        requiresApiKey = true,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
        requiresApiKey = true,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    ),
    GROQ(
        displayName = "Groq Cloud",
        defaultBaseUrl = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "llama-3.3-70b-versatile",
        requiresApiKey = true,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0006
    ),
    DEEPSEEK(
        displayName = "DeepSeek API",
        defaultBaseUrl = "https://api.deepseek.com/v1/chat/completions",
        defaultModel = "deepseek-chat",
        requiresApiKey = true,
        supportsFreeTier = false,
        estimatedCostPer1kTokensUsd = 0.0003
    ),
    HUGGINGFACE(
        displayName = "Hugging Face Inference",
        defaultBaseUrl = "https://router.huggingface.co/v1/chat/completions",
        defaultModel = "Qwen/Qwen2.5-72B-Instruct",
        requiresApiKey = true,
        // HF Inference Providers may consume credits; never assume a free tier.
        supportsFreeTier = false,
        estimatedCostPer1kTokensUsd = 0.0004
    ),
    OPENAI_COMPAT(
        displayName = "LiteLLM / OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        requiresApiKey = true,
        supportsFreeTier = false,
        estimatedCostPer1kTokensUsd = 0.0015
    ),
    NVIDIA_NIM(
        displayName = "NVIDIA NIM",
        defaultBaseUrl = "https://integrate.api.nvidia.com/v1/chat/completions",
        defaultModel = "meta/llama-3.1-8b-instruct",
        requiresApiKey = true,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    ),
    CLOUDFLARE_WORKERS_AI(
        displayName = "Cloudflare Workers AI",
        // Replace ACCOUNT_ID with the Cloudflare account ID before saving the provider slot.
        defaultBaseUrl = "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1/chat/completions",
        defaultModel = "@cf/meta/llama-3.1-8b-instruct",
        requiresApiKey = true,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    ),
    OLLAMA(
        displayName = "Ollama (Self-Hosted)",
        defaultBaseUrl = "http://192.168.1.10:11434/api/chat",
        defaultModel = "qwen2.5:7b",
        requiresApiKey = false,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    );

    companion object {
        fun fromStoredName(raw: String?): AiProviderType {
            if (raw.isNullOrBlank()) return OPENAI_COMPAT
            if (raw == "GEMINI_FIREBASE") return GEMINI_DIRECT
            return entries.firstOrNull { it.name == raw } ?: OPENAI_COMPAT
        }
    }
}

enum class TaskComplexity {
    FAST_LIGHTWEIGHT,
    STANDARD_REASONING,
    CODING_DEVELOPMENT,
    RESEARCH_ANALYSIS
}

enum class OllamaHostMode(val label: String, val guidance: String) {
    ANDROID_DEVICE_LOCALHOST(
        label = "On-Device Localhost",
        guidance = "On Android, 127.0.0.1/localhost points to the phone itself (e.g., Termux). For a PC/server on Wi-Fi use its LAN IP like http://192.168.1.x:11434, or http://10.0.2.2:11434 inside the Android Emulator."
    ),
    EMULATOR_HOST_LOOPBACK(
        label = "Android Emulator Host",
        guidance = "10.0.2.2 forwards to your host computer running Ollama on port 11434."
    ),
    LAN_PRIVATE_SERVER(
        label = "Local Network (LAN) Server",
        guidance = "Connects over Wi-Fi to your LAN Ollama host. Start Ollama with OLLAMA_HOST=0.0.0.0:11434 so the phone can reach it."
    ),
    REMOTE_HTTPS(
        label = "Remote HTTPS Endpoint",
        guidance = "Encrypted HTTPS self-hosted / reverse-proxied Ollama endpoint."
    ),
    REMOTE_HTTP_UNENCRYPTED(
        label = "Remote Unencrypted HTTP",
        guidance = "Warning: plain HTTP over public internet exposes prompts/tokens. Prefer HTTPS on remote servers."
    )
}

data class HttpErrorClassification(
    val httpCode: Int?,
    val statusTag: String,
    val retryable: Boolean,
    val shouldDiscoverReplacementModel: Boolean,
    val userFriendlyMessage: String
)

object HttpErrorClassifier {
    fun classifyHttpCode(
        code: Int,
        rawBody: String,
        providerName: String
    ): HttpErrorClassification {
        val snippet = rawBody.replace(Regex("\\s+"), " ").trim().take(200)
        return when (code) {
            401 -> HttpErrorClassification(
                httpCode = 401,
                statusTag = "AUTH_ERROR",
                retryable = false,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName authentication failed (HTTP 401). Check your API key in Keystore."
            )
            402 -> HttpErrorClassification(
                httpCode = 402,
                statusTag = "CREDITS_REQUIRED",
                retryable = false,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName inference credits depleted or paid plan required (HTTP 402). Not retrying; routing to fallback provider."
            )
            403 -> HttpErrorClassification(
                httpCode = 403,
                statusTag = "PERMISSION_ERROR",
                retryable = false,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName denied permission (HTTP 403). Verify token scopes, model license approval, or region access."
            )
            404 -> HttpErrorClassification(
                httpCode = 404,
                statusTag = "MODEL_UNAVAILABLE",
                retryable = false,
                shouldDiscoverReplacementModel = true,
                userFriendlyMessage = "$providerName reported model or endpoint unavailable (HTTP 404). ${if (snippet.isNotBlank()) snippet else "Will attempt compatible model discovery."}"
            )
            429 -> HttpErrorClassification(
                httpCode = 429,
                statusTag = "RATE_LIMITED",
                retryable = false,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName rate limit or quota reached (HTTP 429). Routing to next healthy provider."
            )
            in 500..599 -> HttpErrorClassification(
                httpCode = code,
                statusTag = "SERVER_ERROR",
                retryable = true,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName upstream server error (HTTP $code). $snippet"
            )
            else -> HttpErrorClassification(
                httpCode = code,
                statusTag = "ERROR",
                retryable = false,
                shouldDiscoverReplacementModel = false,
                userFriendlyMessage = "$providerName returned HTTP $code: $snippet"
            )
        }
    }

    fun classifyException(
        throwable: Throwable,
        providerType: AiProviderType,
        baseUrl: String
    ): HttpErrorClassification {
        val raw = throwable.message ?: throwable.javaClass.simpleName
        val isLocalhost = baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost")
        val ollamaHint = if (providerType == AiProviderType.OLLAMA && isLocalhost) {
            " Reminder: 127.0.0.1 on Android means the phone itself; for PC Ollama use your Wi-Fi LAN IP (e.g., http://192.168.1.x:11434) with OLLAMA_HOST=0.0.0.0:11434."
        } else {
            ""
        }
        return HttpErrorClassification(
            httpCode = null,
            statusTag = "UNREACHABLE",
            retryable = !(providerType == AiProviderType.OLLAMA && isLocalhost),
            shouldDiscoverReplacementModel = false,
            userFriendlyMessage = "${providerType.displayName} unreachable: $raw.$ollamaHint"
        )
    }
}

data class DiscoveredModel(
    val id: String,
    val displayName: String,
    val providerType: AiProviderType,
    val supportsChat: Boolean,
    val isVerifiedFree: Boolean,
    val contextLength: Int = 0,
    val pricingNote: String = ""
)

data class ModelDiscoveryResult(
    val success: Boolean,
    val providerType: AiProviderType,
    val models: List<DiscoveredModel>,
    val statusTag: String,
    val errorDetail: String = ""
)

data class FallbackEvent(
    val id: String,
    val timestampMs: Long,
    val fromProviderLabel: String,
    val toProviderLabel: String,
    val reason: String,
    val httpCode: Int?
)

sealed interface AiCompletionResult {
    data class LiveSuccess(
        val content: String,
        val providerLabel: String,
        val modelId: String,
        val latencyMs: Long,
        val tokensIn: Int,
        val tokensOut: Int,
        val estimatedCostUsd: Double,
        val usedFallback: Boolean = false,
        val fallbackFromLabel: String? = null,
        val fallbackReason: String? = null,
        val httpCode: Int = 200
    ) : AiCompletionResult

    data class Failure(
        val errorMessage: String,
        val triedProviders: List<String>,
        val statusTag: String = "ERROR",
        val httpCode: Int? = null,
        val hint: String = ""
    ) : AiCompletionResult
}

data class ProviderTestResult(
    val success: Boolean,
    val statusLabel: String,
    val latencyMs: Long,
    val details: String,
    val discoveredModelsCount: Int = 0,
    val activeModelVerified: Boolean = false
)

interface AiRepository {
    suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        preferredProvider: String? = null,
        preferredModel: String? = null,
        allowFailover: Boolean = true,
        prioritizeFree: Boolean = true,
        complexity: TaskComplexity = TaskComplexity.STANDARD_REASONING,
        agentName: String = "AETHER CEO",
        monthlySpendLimitUsd: Double = 5.0,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = ""
    ): AiCompletionResult

    suspend fun testSlot(slot: com.example.data.local.ApiSlotEntity): ProviderTestResult
}
