package com.example.ai

import com.example.core.security.KeystoreVault
import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.ApiSlotEntity
import com.example.observability.ObservabilityTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean,
    val supportsFreeTier: Boolean,
    val estimatedCostPer1kTokensUsd: Double
) {
    GEMINI_FIREBASE(
        displayName = "Google Gemini (Firebase AI Logic)",
        defaultBaseUrl = "firebase://ai-logic",
        defaultModel = "gemini-4-hydrogen",
        requiresApiKey = false,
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
    HUGGINGFACE(
        displayName = "Hugging Face Inference",
        defaultBaseUrl = "https://router.huggingface.co/v1/chat/completions",
        defaultModel = "Qwen/Qwen2.5-72B-Instruct",
        requiresApiKey = true,
        supportsFreeTier = true,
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
    OLLAMA(
        displayName = "Ollama (Local / Self-Hosted)",
        defaultBaseUrl = "http://127.0.0.1:11434/v1/chat/completions",
        defaultModel = "qwen2.5:7b",
        requiresApiKey = false,
        supportsFreeTier = true,
        estimatedCostPer1kTokensUsd = 0.0
    )
}

enum class TaskComplexity {
    FAST_LIGHTWEIGHT,
    STANDARD_REASONING,
    CODING_DEVELOPMENT,
    RESEARCH_ANALYSIS
}

sealed interface AiCompletionResult {
    data class LiveSuccess(
        val content: String,
        val providerLabel: String,
        val modelId: String,
        val latencyMs: Long,
        val tokensIn: Int,
        val tokensOut: Int,
        val estimatedCostUsd: Double
    ) : AiCompletionResult

    data class FirebaseNoticePlaceholder(
        val sampleContent: String,
        val noticeMessage: String,
        val modelId: String
    ) : AiCompletionResult

    data class Failure(
        val errorMessage: String,
        val triedProviders: List<String>
    ) : AiCompletionResult
}

data class ProviderTestResult(
    val success: Boolean,
    val statusLabel: String,
    val latencyMs: Long,
    val details: String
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

    suspend fun testSlot(slot: ApiSlotEntity): ProviderTestResult
}

class UnifiedAiGateway(
    private val dao: AetherDao,
    private val vault: KeystoreVault,
    private val observability: ObservabilityTracker = ObservabilityTracker(dao)
) : AiRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        preferredProvider: String?,
        preferredModel: String?,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        complexity: TaskComplexity,
        agentName: String,
        monthlySpendLimitUsd: Double,
        emergencyStopActive: Boolean,
        otlpEndpoint: String
    ): AiCompletionResult = withContext(Dispatchers.IO) {
        val traceId = UUID.randomUUID().toString().replace("-", "").take(16)
        if (emergencyStopActive) {
            observability.recordSpan(
                traceId = traceId,
                agentName = agentName,
                stage = "AI_ROUTER_GATE",
                modelUsed = "none",
                tokensIn = 0,
                tokensOut = 0,
                costUsd = 0.0,
                durationMs = 0L,
                status = "BLOCKED",
                errorDetail = "Emergency Stop is active.",
                otlpEndpoint = otlpEndpoint
            )
            return@withContext AiCompletionResult.Failure(
                errorMessage = "Emergency Stop is active. Resume automation in Security Center before invoking AI models.",
                triedProviders = emptyList()
            )
        }

        val allEnabled = dao.getEnabledApiSlotsOnce()
        if (allEnabled.isEmpty()) {
            return@withContext AiCompletionResult.Failure(
                errorMessage = "No enabled AI provider slots. Add or enable a provider in Settings -> API Management.",
                triedProviders = emptyList()
            )
        }

        val currentSpend = allEnabled.sumOf { it.estimatedCostUsd }
        val spendCapReached = currentSpend >= monthlySpendLimitUsd

        val orderedSlots = buildOrderedSlots(allEnabled, preferredProvider, prioritizeFree, complexity)
        val tried = mutableListOf<String>()
        var lastError = "No configured external provider succeeded."
        var sawGeminiFirebase = false

        for (slot in orderedSlots) {
            val providerType = runCatching { AiProviderType.valueOf(slot.providerType) }
                .getOrDefault(AiProviderType.OPENAI_COMPAT)

            if (providerType == AiProviderType.GEMINI_FIREBASE) {
                sawGeminiFirebase = true
                tried.add("${slot.label} (Firebase AI Logic unprovisioned)")
                continue
            }

            if (spendCapReached && !slot.isFreeTier && providerType != AiProviderType.OLLAMA) {
                tried.add("${slot.label} (paused by spending limit $$monthlySpendLimitUsd)")
                lastError = "Paid provider paused because spending limit ($$monthlySpendLimitUsd) was reached."
                continue
            }

            val apiKey = vault.getSecret(slot.secretAlias)
            if (providerType.requiresApiKey && apiKey.isNullOrBlank()) {
                tried.add("${slot.label} (missing key)")
                lastError = "${slot.label} requires an API key in Android Keystore."
                if (!allowFailover) break
                continue
            }

            val modelToUse = if (!preferredModel.isNullOrBlank() && slot.providerType == preferredProvider) {
                preferredModel
            } else {
                slot.modelId
            }

            tried.add("${slot.label} [$modelToUse]")
            val start = System.currentTimeMillis()
            val callResult = executeOpenAiCompatibleChat(
                baseUrl = slot.baseUrl,
                apiKey = apiKey,
                modelId = modelToUse,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt
            )
            val latency = System.currentTimeMillis() - start

            if (callResult.isSuccess) {
                val reply = callResult.getOrThrow()
                val tokensIn = ((systemPrompt.length + userPrompt.length) / 4).coerceAtLeast(1)
                val tokensOut = (reply.length / 4).coerceAtLeast(1)
                val estCost = if (slot.isFreeTier) 0.0 else ((tokensIn + tokensOut) / 1000.0) * providerType.estimatedCostPer1kTokensUsd

                dao.upsertApiSlot(
                    slot.copy(
                        lastTestStatus = "ONLINE",
                        lastTestLatencyMs = latency,
                        requestsCount = slot.requestsCount + 1,
                        estimatedCostUsd = slot.estimatedCostUsd + estCost
                    )
                )
                observability.recordSpan(
                    traceId = traceId,
                    agentName = agentName,
                    stage = "MODEL_INFERENCE:${complexity.name}",
                    modelUsed = modelToUse,
                    tokensIn = tokensIn,
                    tokensOut = tokensOut,
                    costUsd = estCost,
                    durationMs = latency,
                    status = "OK",
                    otlpEndpoint = otlpEndpoint
                )
                return@withContext AiCompletionResult.LiveSuccess(
                    content = reply,
                    providerLabel = slot.label,
                    modelId = modelToUse,
                    latencyMs = latency,
                    tokensIn = tokensIn,
                    tokensOut = tokensOut,
                    estimatedCostUsd = estCost
                )
            } else {
                val err = PromptInjectionFirewall.redactSecrets(callResult.exceptionOrNull()?.message ?: "Request failed")
                lastError = "${slot.label}: $err"
                val statusTag = if ("429" in err) "RATE_LIMITED" else "ERROR"
                dao.upsertApiSlot(
                    slot.copy(
                        lastTestStatus = statusTag,
                        lastTestLatencyMs = latency
                    )
                )
                observability.recordSpan(
                    traceId = traceId,
                    agentName = agentName,
                    stage = "MODEL_INFERENCE:${complexity.name}",
                    modelUsed = modelToUse,
                    tokensIn = (systemPrompt.length + userPrompt.length) / 4,
                    tokensOut = 0,
                    costUsd = 0.0,
                    durationMs = latency,
                    status = "ERROR",
                    errorDetail = err,
                    otlpEndpoint = otlpEndpoint
                )
                if (!allowFailover) break
            }
        }

        if (sawGeminiFirebase && (preferredProvider == null || preferredProvider == AiProviderType.GEMINI_FIREBASE.name)) {
            val noticeMsg = "Gemini (Firebase AI Logic) requires Firebase setup, which is currently disabled. Output above is a clearly labeled structural sample. Configure OpenRouter, Groq, Hugging Face, LiteLLM, or Ollama in Settings -> API Hub for live inference."
            observability.recordSpan(
                traceId = traceId,
                agentName = agentName,
                stage = "MODEL_INFERENCE:${complexity.name}",
                modelUsed = "gemini-4-hydrogen (unprovisioned)",
                tokensIn = 0,
                tokensOut = 0,
                costUsd = 0.0,
                durationMs = 0L,
                status = "NOTICE",
                errorDetail = "Firebase AI Logic not enabled",
                otlpEndpoint = otlpEndpoint
            )
            return@withContext AiCompletionResult.FirebaseNoticePlaceholder(
                sampleContent = buildLabeledSampleResponse(userPrompt),
                noticeMessage = noticeMsg,
                modelId = "gemini-4-hydrogen (sample-unconnected)"
            )
        }

        AiCompletionResult.Failure(
            errorMessage = lastError,
            triedProviders = tried
        )
    }

    override suspend fun testSlot(slot: ApiSlotEntity): ProviderTestResult = withContext(Dispatchers.IO) {
        val providerType = runCatching { AiProviderType.valueOf(slot.providerType) }
            .getOrDefault(AiProviderType.OPENAI_COMPAT)

        if (providerType == AiProviderType.GEMINI_FIREBASE) {
            return@withContext ProviderTestResult(
                success = false,
                statusLabel = "FIREBASE_REQUIRED",
                latencyMs = 0L,
                details = "Gemini via Firebase AI Logic requires enabling Firebase in AI Studio. No direct Gemini API key is embedded."
            )
        }

        val apiKey = vault.getSecret(slot.secretAlias)
        if (providerType.requiresApiKey && apiKey.isNullOrBlank()) {
            return@withContext ProviderTestResult(
                success = false,
                statusLabel = "NO_API_KEY",
                latencyMs = 0L,
                details = "Add an API key in this slot to test ${providerType.displayName}."
            )
        }

        val start = System.currentTimeMillis()
        val result = executeOpenAiCompatibleChat(
            baseUrl = slot.baseUrl,
            apiKey = apiKey,
            modelId = slot.modelId,
            systemPrompt = "Respond with exactly: AETHER_OK",
            userPrompt = "Health check"
        )
        val latency = System.currentTimeMillis() - start

        if (result.isSuccess) {
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = "ONLINE",
                    lastTestLatencyMs = latency
                )
            )
            ProviderTestResult(
                success = true,
                statusLabel = "ONLINE",
                latencyMs = latency,
                details = "Connected to ${slot.modelId} in ${latency}ms."
            )
        } else {
            val msg = PromptInjectionFirewall.redactSecrets(result.exceptionOrNull()?.message ?: "Connection failed")
            val status = if ("429" in msg) "RATE_LIMITED" else "ERROR"
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = status,
                    lastTestLatencyMs = latency
                )
            )
            ProviderTestResult(
                success = false,
                statusLabel = status,
                latencyMs = latency,
                details = msg
            )
        }
    }

    private fun buildOrderedSlots(
        slots: List<ApiSlotEntity>,
        preferredProvider: String?,
        prioritizeFree: Boolean,
        complexity: TaskComplexity
    ): List<ApiSlotEntity> {
        val externalConfigured = slots.filter { slot ->
            val type = runCatching { AiProviderType.valueOf(slot.providerType) }.getOrNull()
            type != AiProviderType.GEMINI_FIREBASE &&
                (type?.requiresApiKey == false || vault.hasSecret(slot.secretAlias))
        }
        val remaining = slots.filterNot { it in externalConfigured }
        val sortedExternal = externalConfigured.sortedWith(
            compareByDescending<ApiSlotEntity> { it.providerType == preferredProvider }
                .thenByDescending { if (prioritizeFree) it.isFreeTier else false }
                .thenByDescending {
                    // For lightweight fast tasks prioritize Groq/local low latency; for coding prioritize larger models
                    when (complexity) {
                        TaskComplexity.FAST_LIGHTWEIGHT -> it.providerType == AiProviderType.GROQ.name || it.providerType == AiProviderType.OLLAMA.name
                        TaskComplexity.CODING_DEVELOPMENT -> it.providerType == AiProviderType.OPENROUTER.name || it.providerType == AiProviderType.OPENAI_COMPAT.name
                        else -> false
                    }
                }
                .thenBy { it.lastTestLatencyMs.let { lat -> if (lat <= 0L) 9999L else lat } }
                .thenBy { it.priorityOrder }
        )
        return sortedExternal + remaining
    }

    private fun executeOpenAiCompatibleChat(
        baseUrl: String,
        apiKey: String?,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> {
        return try {
            val payload = JSONObject().apply {
                put("model", modelId)
                put("temperature", 0.3)
                put("max_tokens", 1024)
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    }
                )
            }
            val requestBuilder = Request.Builder()
                .url(baseUrl)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Content-Type", "application/json")
            if (!apiKey.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $apiKey")
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("HTTP ${response.code}: ${rawBody.take(220)}"))
                }
                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val first = choices?.optJSONObject(0)
                val message = first?.optJSONObject("message")?.optString("content").orEmpty()
                if (message.isBlank()) {
                    return Result.failure(IllegalStateException("Empty completion payload returned by provider."))
                }
                Result.success(message.trim())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildLabeledSampleResponse(userPrompt: String): String {
        return "[SAMPLE STRUCTURAL OUTPUT — FIREBASE AI LOGIC NOT CONNECTED]\n" +
            "Directive received: \"${userPrompt.take(120)}\"\n\n" +
            "1. Research Gate: Verify Pakistan eligibility, payout rails (Payoneer/Wise/bank wire), and platform ToS before committing effort.\n" +
            "2. Consultation Protocol: Research, Finance, Compliance, Developer, and Marketing departments must provide evidence and confidence scores before execution.\n" +
            "3. Human Approval Required: Publishing listings, external outreach, and financial transactions remain gated until you approve them.\n\n" +
            "Connect Firebase AI Logic or add an OpenRouter / Groq / Hugging Face / LiteLLM / Ollama slot in Settings -> API Hub for live model reasoning."
    }
}
