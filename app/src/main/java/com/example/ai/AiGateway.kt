package com.example.ai

import com.example.core.security.PromptInjectionFirewall
import com.example.core.security.SecretStore
import com.example.data.local.AetherDao
import com.example.data.local.ApiSlotEntity
import com.example.data.preferences.AppSettingsDataStore
import com.example.observability.ObservabilityTracker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Resolve the model for a provider slot.
 * The user's explicitly selected primary slot owns its persisted model ID;
 * an agent's preferred model is only a fallback preference for non-primary slots.
 */
internal fun resolveModelIdForSlot(
    slot: ApiSlotEntity,
    activePrimarySlotId: String,
    preferredProvider: String?,
    preferredModel: String?
): String {
    if (slot.id == activePrimarySlotId) return slot.modelId
    if (!preferredModel.isNullOrBlank() && slot.providerType == preferredProvider) return preferredModel
    return slot.modelId
}

internal data class ProviderCallOutcome(
    val success: Boolean,
    val content: String = "",
    val tokensIn: Int = 0,
    val tokensOut: Int = 0,
    val httpCode: Int? = null,
    val classification: HttpErrorClassification? = null
)

class UnifiedAiGateway(
    private val dao: AetherDao,
    private val vault: SecretStore,
    private val observability: ObservabilityTracker = ObservabilityTracker(dao),
    private val settingsStore: AppSettingsDataStore? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val discoveryEngine: ModelDiscoveryEngine = ModelDiscoveryEngine(httpClient, ioDispatcher)
) : AiRepository {

    private val _discoveredModelsBySlot = MutableStateFlow<Map<String, List<DiscoveredModel>>>(emptyMap())
    val discoveredModelsBySlot: StateFlow<Map<String, List<DiscoveredModel>>> = _discoveredModelsBySlot.asStateFlow()

    private val _fallbackHistory = MutableStateFlow<List<FallbackEvent>>(emptyList())
    val fallbackHistory: StateFlow<List<FallbackEvent>> = _fallbackHistory.asStateFlow()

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
    ): AiCompletionResult = withContext(ioDispatcher) {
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
                triedProviders = emptyList(),
                statusTag = "BLOCKED"
            )
        }

        val allEnabled = dao.getEnabledApiSlotsOnce()
        if (allEnabled.isEmpty()) {
            return@withContext AiCompletionResult.Failure(
                errorMessage = "No enabled AI provider slots. Enable and configure at least one provider in Settings -> API Provider Hub.",
                triedProviders = emptyList(),
                statusTag = "NO_PROVIDERS"
            )
        }

        val activePrimarySlotId = settingsStore?.settingsFlow?.firstOrNull()?.activePrimarySlotId.orEmpty()
        val currentSpend = allEnabled.sumOf { it.estimatedCostUsd }
        val spendCapReached = if (monthlySpendLimitUsd <= 0.0) true else currentSpend >= monthlySpendLimitUsd

        val orderedSlots = buildOrderedSlots(
            slots = allEnabled,
            activePrimarySlotId = activePrimarySlotId,
            preferredProvider = preferredProvider,
            prioritizeFree = prioritizeFree,
            complexity = complexity
        )

        val tried = mutableListOf<String>()
        var lastError = "No configured AI provider succeeded."
        var lastStatusTag = "ERROR"
        var lastHttpCode: Int? = null
        var firstFailedLabel: String? = null
        var firstFailureReason: String? = null

        for ((index, slot) in orderedSlots.withIndex()) {
            val providerType = AiProviderType.fromStoredName(slot.providerType)

            if (spendCapReached && !slot.isFreeTier && providerType != AiProviderType.OLLAMA) {
                tried.add("${slot.label} (paused at $$monthlySpendLimitUsd spend cap)")
                lastError = "${slot.label} paused because monthly spending limit ($$monthlySpendLimitUsd) was reached."
                lastStatusTag = "SPEND_CAP"
                continue
            }

            val apiKey = vault.getSecret(slot.secretAlias)
            if (providerType.requiresApiKey && apiKey.isNullOrBlank()) {
                tried.add("${slot.label} (KEY_NOT_CONFIGURED)")
                lastError = "${slot.label} requires an API key in Settings -> API Provider Hub."
                lastStatusTag = "KEY_NOT_CONFIGURED"
                if (firstFailedLabel == null) {
                    firstFailedLabel = slot.label
                    firstFailureReason = "API key not configured"
                }
                if (!allowFailover) break
                continue
            }

            var activeSlotState = slot
            var modelToUse = resolveModelIdForSlot(
                slot = slot,
                activePrimarySlotId = activePrimarySlotId,
                preferredProvider = preferredProvider,
                preferredModel = preferredModel
            )

            // Route default free OpenRouter requests to models matched to the task.
            // Any custom model explicitly selected by the user remains untouched.
            if (providerType == AiProviderType.OPENROUTER &&
                slot.isFreeTier &&
                (modelToUse == AiProviderType.OPENROUTER.defaultModel ||
                    modelToUse == "meta-llama/llama-3.3-70b-instruct:free")
            ) {
                modelToUse = when (complexity) {
                    TaskComplexity.CODING_DEVELOPMENT -> OpenRouterFreeModelDefaults.CODING
                    TaskComplexity.STANDARD_REASONING,
                    TaskComplexity.RESEARCH_ANALYSIS -> OpenRouterFreeModelDefaults.REASONING
                    TaskComplexity.FAST_LIGHTWEIGHT -> "openrouter/free"
                }
            }

            tried.add("${slot.label} [$modelToUse]")
            val start = System.currentTimeMillis()
            var outcome = invokeProviderWithSingleTransientRetry(
                providerType = providerType,
                baseUrl = slot.baseUrl,
                apiKey = apiKey,
                modelId = modelToUse,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt
            )

            // Self-heal HTTP 404 by running real model discovery & selecting a verified chat model
            if (!outcome.success && outcome.classification?.shouldDiscoverReplacementModel == true) {
                val disc = discoveryEngine.discoverModels(slot, apiKey)
                if (disc.success && disc.models.isNotEmpty()) {
                    _discoveredModelsBySlot.value = _discoveredModelsBySlot.value + (slot.id to disc.models)
                    val replacement = discoveryEngine.pickReplacementModel(
                        discovered = disc.models,
                        currentModel = modelToUse,
                        preferFree = prioritizeFree || slot.isFreeTier
                    )
                    if (replacement != null) {
                        recordFallback(
                            fromLabel = "${slot.label} [$modelToUse]",
                            toLabel = "${slot.label} [${replacement.id}]",
                            reason = "HTTP 404 model unavailable; auto-selected discovered model ${replacement.id}",
                            httpCode = 404
                        )
                        modelToUse = replacement.id
                        tried.add("${slot.label} [${replacement.id}] (discovered)")
                        activeSlotState = slot.copy(
                            modelId = replacement.id,
                            discoveredModelsSummary = disc.models.take(5).joinToString { it.id }
                        )
                        outcome = invokeProviderOnce(
                            providerType = providerType,
                            baseUrl = slot.baseUrl,
                            apiKey = apiKey,
                            modelId = replacement.id,
                            systemPrompt = systemPrompt,
                            userPrompt = userPrompt
                        )
                    }
                }
            }

            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)

            if (outcome.success) {
                val tokensIn = outcome.tokensIn.takeIf { it > 0 }
                    ?: ((systemPrompt.length + userPrompt.length) / 4).coerceAtLeast(1)
                val tokensOut = outcome.tokensOut.takeIf { it > 0 }
                    ?: (outcome.content.length / 4).coerceAtLeast(1)
                val estCost = if (activeSlotState.isFreeTier) 0.0
                else ((tokensIn + tokensOut) / 1000.0) * providerType.estimatedCostPer1kTokensUsd

                val now = System.currentTimeMillis()
                dao.upsertApiSlot(
                    activeSlotState.copy(
                        lastTestStatus = "ONLINE",
                        lastTestLatencyMs = latency,
                        lastSuccessAtMs = now,
                        lastErrorDetail = "",
                        requestsCount = activeSlotState.requestsCount + 1,
                        successCount = activeSlotState.successCount + 1,
                        estimatedCostUsd = activeSlotState.estimatedCostUsd + estCost
                    )
                )

                val usedFallback = firstFailedLabel != null && index > 0
                if (usedFallback) {
                    recordFallback(
                        fromLabel = firstFailedLabel,
                        toLabel = "${activeSlotState.label} [$modelToUse]",
                        reason = firstFailureReason ?: "Failover selected healthy provider",
                        httpCode = lastHttpCode
                    )
                }

                observability.recordSpan(
                    traceId = traceId,
                    agentName = agentName,
                    stage = "MODEL_INFERENCE:${complexity.name}",
                    modelUsed = modelToUse,
                    tokensIn = tokensIn,
                    tokensOut = tokensOut,
                    costUsd = estCost,
                    durationMs = latency,
                    status = if (usedFallback) "OK_FALLBACK" else "OK",
                    errorDetail = if (usedFallback) "Fallback from $firstFailedLabel: $firstFailureReason" else "",
                    otlpEndpoint = otlpEndpoint
                )

                return@withContext AiCompletionResult.LiveSuccess(
                    content = outcome.content,
                    providerLabel = activeSlotState.label,
                    modelId = modelToUse,
                    latencyMs = latency,
                    tokensIn = tokensIn,
                    tokensOut = tokensOut,
                    estimatedCostUsd = estCost,
                    usedFallback = usedFallback,
                    fallbackFromLabel = firstFailedLabel,
                    fallbackReason = firstFailureReason,
                    httpCode = outcome.httpCode ?: 200
                )
            } else {
                val cls = outcome.classification
                val safeMsg = PromptInjectionFirewall.redactSecrets(
                    cls?.userFriendlyMessage ?: "Provider request failed."
                )
                lastError = safeMsg
                lastStatusTag = cls?.statusTag ?: "ERROR"
                lastHttpCode = cls?.httpCode
                if (firstFailedLabel == null) {
                    firstFailedLabel = "${slot.label} [$modelToUse]"
                    firstFailureReason = safeMsg
                }

                dao.upsertApiSlot(
                    activeSlotState.copy(
                        lastTestStatus = lastStatusTag,
                        lastTestLatencyMs = latency,
                        lastErrorDetail = safeMsg,
                        requestsCount = activeSlotState.requestsCount + 1,
                        errorCount = activeSlotState.errorCount + 1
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
                    status = lastStatusTag,
                    errorDetail = safeMsg,
                    otlpEndpoint = otlpEndpoint
                )
                if (!allowFailover) break
            }
        }

        AiCompletionResult.Failure(
            errorMessage = lastError,
            triedProviders = tried,
            statusTag = lastStatusTag,
            httpCode = lastHttpCode,
            hint = buildFailureHint(lastStatusTag)
        )
    }

    override suspend fun testSlot(slot: ApiSlotEntity): ProviderTestResult = withContext(ioDispatcher) {
        val providerType = AiProviderType.fromStoredName(slot.providerType)
        val apiKey = vault.getSecret(slot.secretAlias)

        if (providerType.requiresApiKey && apiKey.isNullOrBlank()) {
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = "KEY_NOT_CONFIGURED",
                    lastErrorDetail = "No API key saved in Android Keystore."
                )
            )
            return@withContext ProviderTestResult(
                success = false,
                statusLabel = "KEY_NOT_CONFIGURED",
                latencyMs = 0L,
                details = "Enter and save an API key for ${slot.label} to test connection."
            )
        }

        val start = System.currentTimeMillis()
        // Step 1: Discover available models & verify endpoint reachability
        val discovery = discoveryEngine.discoverModels(slot, apiKey)
        if (discovery.models.isNotEmpty()) {
            _discoveredModelsBySlot.value = _discoveredModelsBySlot.value + (slot.id to discovery.models)
        }

        // If Ollama has 0 installed models, fail honestly instead of throwing generic HTTP error
        if (providerType == AiProviderType.OLLAMA && !discovery.success) {
            val latency = System.currentTimeMillis() - start
            val err = PromptInjectionFirewall.redactSecrets(discovery.errorDetail)
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = discovery.statusTag,
                    lastTestLatencyMs = latency,
                    lastErrorDetail = err,
                    errorCount = slot.errorCount + 1
                )
            )
            return@withContext ProviderTestResult(
                success = false,
                statusLabel = discovery.statusTag,
                latencyMs = latency,
                details = err,
                discoveredModelsCount = discovery.models.size
            )
        }

        // Step 2: Check active model chat completion
        var activeModel = slot.modelId
        var outcome = invokeProviderOnce(
            providerType = providerType,
            baseUrl = slot.baseUrl,
            apiKey = apiKey,
            modelId = activeModel,
            systemPrompt = "Reply with OK.",
            userPrompt = "Ping"
        )

        var autoSwitchedNote = ""
        if (!outcome.success &&
            outcome.classification?.shouldDiscoverReplacementModel == true &&
            discovery.models.isNotEmpty()
        ) {
            val replacement = discoveryEngine.pickReplacementModel(
                discovered = discovery.models,
                currentModel = activeModel,
                preferFree = slot.isFreeTier
            )
            if (replacement != null) {
                activeModel = replacement.id
                autoSwitchedNote = " (auto-switched from unavailable '${slot.modelId}' to '${replacement.id}')"
                outcome = invokeProviderOnce(
                    providerType = providerType,
                    baseUrl = slot.baseUrl,
                    apiKey = apiKey,
                    modelId = activeModel,
                    systemPrompt = "Reply with OK.",
                    userPrompt = "Ping"
                )
            }
        }

        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        val summaryModels = discovery.models.take(6).joinToString(", ") { it.id }

        if (outcome.success) {
            val now = System.currentTimeMillis()
            dao.upsertApiSlot(
                slot.copy(
                    modelId = activeModel,
                    lastTestStatus = "ONLINE",
                    lastTestLatencyMs = latency,
                    lastSuccessAtMs = now,
                    lastErrorDetail = "",
                    successCount = slot.successCount + 1,
                    discoveredModelsSummary = summaryModels
                )
            )
            val modelCountMsg = if (discovery.models.isNotEmpty()) {
                " Discovered ${discovery.models.size} chat models."
            } else ""
            ProviderTestResult(
                success = true,
                statusLabel = "ONLINE",
                latencyMs = latency,
                details = "Connected to $activeModel in ${latency}ms.$autoSwitchedNote$modelCountMsg",
                discoveredModelsCount = discovery.models.size,
                activeModelVerified = true
            )
        } else {
            val cls = outcome.classification
            val status = cls?.statusTag ?: "ERROR"
            val msg = PromptInjectionFirewall.redactSecrets(cls?.userFriendlyMessage ?: "Connection failed.")
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = status,
                    lastTestLatencyMs = latency,
                    lastErrorDetail = msg,
                    errorCount = slot.errorCount + 1,
                    discoveredModelsSummary = summaryModels
                )
            )
            ProviderTestResult(
                success = false,
                statusLabel = status,
                latencyMs = latency,
                details = msg,
                discoveredModelsCount = discovery.models.size,
                activeModelVerified = false
            )
        }
    }

    suspend fun discoverModelsForSlot(slot: ApiSlotEntity): ModelDiscoveryResult =
        withContext(ioDispatcher) {
            val apiKey = vault.getSecret(slot.secretAlias)
            val result = discoveryEngine.discoverModels(slot, apiKey)
            if (result.models.isNotEmpty()) {
                _discoveredModelsBySlot.value = _discoveredModelsBySlot.value + (slot.id to result.models)
                dao.upsertApiSlot(
                    slot.copy(
                        discoveredModelsSummary = result.models.take(6).joinToString(", ") { it.id },
                        lastErrorDetail = if (result.success) "" else result.errorDetail
                    )
                )
            } else if (!result.success) {
                dao.upsertApiSlot(
                    slot.copy(
                        lastTestStatus = result.statusTag,
                        lastErrorDetail = PromptInjectionFirewall.redactSecrets(result.errorDetail)
                    )
                )
            }
            result
        }

    suspend fun ensureSelectedModelAvailable(
        slot: ApiSlotEntity,
        preferFree: Boolean
    ): ModelDiscoveryResult = withContext(ioDispatcher) {
        val apiKey = vault.getSecret(slot.secretAlias)
        val result = discoveryEngine.discoverModels(slot, apiKey)
        if (result.success && result.models.isNotEmpty()) {
            _discoveredModelsBySlot.value = _discoveredModelsBySlot.value + (slot.id to result.models)
            val selectedStillAvailable = result.models.any { it.supportsChat && it.id == slot.modelId }
            val replacement = if (selectedStillAvailable) null else {
                discoveryEngine.pickReplacementModel(
                    discovered = result.models,
                    currentModel = slot.modelId,
                    preferFree = preferFree || slot.isFreeTier
                ) ?: result.models.firstOrNull { it.supportsChat }
            }
            dao.upsertApiSlot(
                slot.copy(
                    modelId = replacement?.id ?: slot.modelId,
                    discoveredModelsSummary = result.models.take(6).joinToString(", ") { it.id },
                    lastTestStatus = if (replacement != null) "NOT_TESTED" else slot.lastTestStatus,
                    lastErrorDetail = ""
                )
            )
        } else if (!result.success) {
            dao.upsertApiSlot(
                slot.copy(
                    lastTestStatus = result.statusTag,
                    lastErrorDetail = PromptInjectionFirewall.redactSecrets(result.errorDetail)
                )
            )
        }
        result
    }

    fun analyzeOllamaUrl(url: String): OllamaHostMode = discoveryEngine.analyzeOllamaUrl(url)

    private suspend fun invokeProviderWithSingleTransientRetry(
        providerType: AiProviderType,
        baseUrl: String,
        apiKey: String?,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderCallOutcome {
        val first = invokeProviderOnce(providerType, baseUrl, apiKey, modelId, systemPrompt, userPrompt)
        if (first.success || first.classification?.retryable != true) {
            return first
        }
        delay(650L)
        return invokeProviderOnce(providerType, baseUrl, apiKey, modelId, systemPrompt, userPrompt)
    }

    internal fun invokeProviderOnce(
        providerType: AiProviderType,
        baseUrl: String,
        apiKey: String?,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): ProviderCallOutcome {
        return try {
            val endpoint = discoveryEngine.resolveChatEndpoint(providerType, baseUrl, modelId)
            val request = when (providerType) {
                AiProviderType.GEMINI_DIRECT -> buildGeminiDirectRequest(endpoint, apiKey, systemPrompt, userPrompt)
                AiProviderType.OLLAMA -> {
                    if (endpoint.endsWith("/api/chat")) {
                        buildOllamaNativeChatRequest(endpoint, apiKey, modelId, systemPrompt, userPrompt)
                    } else {
                        buildOpenAiCompatRequest(providerType, endpoint, apiKey, modelId, systemPrompt, userPrompt)
                    }
                }
                else -> buildOpenAiCompatRequest(providerType, endpoint, apiKey, modelId, systemPrompt, userPrompt)
            }

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val cls = HttpErrorClassifier.classifyHttpCode(response.code, rawBody, providerType.displayName)
                    return ProviderCallOutcome(
                        success = false,
                        httpCode = response.code,
                        classification = cls
                    )
                }
                parseProviderSuccessResponse(providerType, endpoint, response.code, rawBody)
            }
        } catch (e: Exception) {
            val cls = HttpErrorClassifier.classifyException(e, providerType, baseUrl)
            ProviderCallOutcome(success = false, httpCode = null, classification = cls)
        }
    }

    internal fun buildGeminiDirectRequest(
        endpoint: String,
        apiKey: String?,
        systemPrompt: String,
        userPrompt: String
    ): Request {
        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.3)
                    .put("maxOutputTokens", 1536)
            )
        }
        return Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")
            .apply {
                if (!apiKey.isNullOrBlank()) header("x-goog-api-key", apiKey)
            }
            .build()
    }

    internal fun buildOllamaNativeChatRequest(
        endpoint: String,
        apiKey: String?,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Request {
        val payload = JSONObject().apply {
            put("model", modelId)
            put("stream", false)
            put(
                "messages",
                JSONArray().apply {
                    if (systemPrompt.isNotBlank()) {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                    }
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                }
            )
        }
        return Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")
            .apply {
                if (!apiKey.isNullOrBlank()) header("Authorization", "Bearer $apiKey")
            }
            .build()
    }

    internal fun buildOpenAiCompatRequest(
        providerType: AiProviderType,
        endpoint: String,
        apiKey: String?,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): Request {
        val payload = JSONObject().apply {
            put("model", modelId)
            put("temperature", 0.3)
            put("max_tokens", 1536)
            put(
                "messages",
                JSONArray().apply {
                    if (systemPrompt.isNotBlank()) {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                    }
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                }
            )
        }
        return Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")
            .apply {
                if (!apiKey.isNullOrBlank()) header("Authorization", "Bearer $apiKey")
                if (providerType == AiProviderType.OPENROUTER) {
                    header("HTTP-Referer", "https://aether-ai.local")
                    header("X-Title", "Aether AI")
                }
            }
            .build()
    }

    private fun parseProviderSuccessResponse(
        providerType: AiProviderType,
        endpoint: String,
        httpCode: Int,
        rawBody: String
    ): ProviderCallOutcome {
        val json = JSONObject(rawBody)
        return when {
            providerType == AiProviderType.GEMINI_DIRECT -> {
                val candidates = json.optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                val text = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }.trim()
                if (text.isBlank()) {
                    return ProviderCallOutcome(
                        success = false,
                        httpCode = httpCode,
                        classification = HttpErrorClassification(
                            httpCode = httpCode,
                            statusTag = "ERROR",
                            retryable = false,
                            shouldDiscoverReplacementModel = false,
                            userFriendlyMessage = "Gemini Direct returned empty candidate text."
                        )
                    )
                }
                val usage = json.optJSONObject("usageMetadata")
                ProviderCallOutcome(
                    success = true,
                    content = text,
                    tokensIn = usage?.optInt("promptTokenCount", 0) ?: 0,
                    tokensOut = usage?.optInt("candidatesTokenCount", 0) ?: 0,
                    httpCode = httpCode
                )
            }
            providerType == AiProviderType.OLLAMA && endpoint.endsWith("/api/chat") -> {
                val text = json.optJSONObject("message")?.optString("content").orEmpty().trim()
                if (text.isBlank()) {
                    return ProviderCallOutcome(
                        success = false,
                        httpCode = httpCode,
                        classification = HttpErrorClassification(
                            httpCode = httpCode,
                            statusTag = "ERROR",
                            retryable = false,
                            shouldDiscoverReplacementModel = false,
                            userFriendlyMessage = "Ollama returned an empty message payload."
                        )
                    )
                }
                ProviderCallOutcome(
                    success = true,
                    content = text,
                    tokensIn = json.optInt("prompt_eval_count", 0),
                    tokensOut = json.optInt("eval_count", 0),
                    httpCode = httpCode
                )
            }
            else -> {
                val text = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .trim()
                if (text.isBlank()) {
                    return ProviderCallOutcome(
                        success = false,
                        httpCode = httpCode,
                        classification = HttpErrorClassification(
                            httpCode = httpCode,
                            statusTag = "ERROR",
                            retryable = false,
                            shouldDiscoverReplacementModel = false,
                            userFriendlyMessage = "Provider returned an empty completion message."
                        )
                    )
                }
                val usage = json.optJSONObject("usage")
                ProviderCallOutcome(
                    success = true,
                    content = text,
                    tokensIn = usage?.optInt("prompt_tokens", 0) ?: 0,
                    tokensOut = usage?.optInt("completion_tokens", 0) ?: 0,
                    httpCode = httpCode
                )
            }
        }
    }

    internal fun buildOrderedSlots(
        slots: List<ApiSlotEntity>,
        activePrimarySlotId: String,
        preferredProvider: String?,
        prioritizeFree: Boolean,
        complexity: TaskComplexity
    ): List<ApiSlotEntity> {
        val normalizedPreferred = preferredProvider?.let {
            if (it == "GEMINI_FIREBASE") AiProviderType.GEMINI_DIRECT.name else it
        }
        val configured = slots.filter { slot ->
            val type = AiProviderType.fromStoredName(slot.providerType)
            !type.requiresApiKey || vault.hasSecret(slot.secretAlias)
        }
        val unconfigured = slots.filterNot { it in configured }

        val sortedConfigured = configured.sortedWith(
            compareByDescending<ApiSlotEntity> {
                activePrimarySlotId.isNotBlank() && it.id == activePrimarySlotId
            }
                .thenByDescending { normalizedPreferred != null && it.providerType == normalizedPreferred }
                .thenByDescending { it.lastTestStatus == "ONLINE" }
                .thenBy { it.lastTestStatus in setOf("AUTH_ERROR", "CREDITS_REQUIRED", "PERMISSION_ERROR") }
                .thenByDescending { if (prioritizeFree) it.isFreeTier else false }
                .thenByDescending {
                    when (complexity) {
                        TaskComplexity.FAST_LIGHTWEIGHT ->
                            it.providerType == AiProviderType.GROQ.name || it.providerType == AiProviderType.OLLAMA.name
                        TaskComplexity.CODING_DEVELOPMENT ->
                            it.providerType == AiProviderType.DEEPSEEK.name ||
                                it.providerType == AiProviderType.OPENROUTER.name ||
                                it.providerType == AiProviderType.GEMINI_DIRECT.name
                        TaskComplexity.RESEARCH_ANALYSIS ->
                            it.providerType == AiProviderType.GEMINI_DIRECT.name ||
                                it.providerType == AiProviderType.OPENROUTER.name
                        else -> false
                    }
                }
                .thenBy { if (it.lastTestLatencyMs <= 0L) 9999L else it.lastTestLatencyMs }
                .thenBy { it.priorityOrder }
        )
        return sortedConfigured + unconfigured
    }

    private fun recordFallback(
        fromLabel: String,
        toLabel: String,
        reason: String,
        httpCode: Int?
    ) {
        val ev = FallbackEvent(
            id = UUID.randomUUID().toString(),
            timestampMs = System.currentTimeMillis(),
            fromProviderLabel = fromLabel,
            toProviderLabel = toLabel,
            reason = reason,
            httpCode = httpCode
        )
        _fallbackHistory.value = (listOf(ev) + _fallbackHistory.value).take(25)
    }

    private fun buildFailureHint(statusTag: String): String = when (statusTag) {
        "KEY_NOT_CONFIGURED" -> "Open Settings -> API Provider Hub and save an API key in Android Keystore for Gemini Direct, OpenRouter, Groq, Hugging Face, or DeepSeek (or configure a reachable Ollama server)."
        "AUTH_ERROR" -> "Verify that your pasted API key is valid and has no trailing spaces or quotes."
        "CREDITS_REQUIRED" -> "Selected provider requires credits (HTTP 402). Add a verified free-tier OpenRouter model, Gemini Direct key, Groq key, or Ollama instance."
        "MODEL_UNAVAILABLE" -> "Tap 'Discover Models' on the slot card to fetch currently supported chat models."
        "RATE_LIMITED" -> "Enable automatic failover and configure a second provider slot."
        else -> "Check internet connectivity / Ollama LAN URL and run 'Test Connection' in Settings -> API Provider Hub."
    }
}
