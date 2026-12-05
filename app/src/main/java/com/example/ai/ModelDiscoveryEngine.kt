package com.example.ai

import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.ApiSlotEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Discovers live, verified chat-capable models across direct AI providers without trusting
 * marketing suffixes (like OpenRouter `:free`) or unverified static strings.
 */
class ModelDiscoveryEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    fun analyzeOllamaUrl(rawUrl: String): OllamaHostMode {
        val normalized = normalizeRootUrl(AiProviderType.OLLAMA, rawUrl)
        val uri = runCatching { URI(normalized) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        val scheme = uri?.scheme?.lowercase().orEmpty()
        return when {
            host == "127.0.0.1" || host == "localhost" || host == "::1" ->
                OllamaHostMode.ANDROID_DEVICE_LOCALHOST
            host == "10.0.2.2" ->
                OllamaHostMode.EMULATOR_HOST_LOOPBACK
            isPrivateLanHost(host) ->
                OllamaHostMode.LAN_PRIVATE_SERVER
            scheme == "https" ->
                OllamaHostMode.REMOTE_HTTPS
            else ->
                OllamaHostMode.REMOTE_HTTP_UNENCRYPTED
        }
    }

    fun normalizeRootUrl(providerType: AiProviderType, rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return normalizeRootUrl(providerType, providerType.defaultBaseUrl)
        }
        return when (providerType) {
            AiProviderType.GEMINI_DIRECT -> {
                trimmed
                    .replace(Regex("/models/.*$"), "")
                    .trimEnd('/')
                    .let { base ->
                        if (base.endsWith("/v1beta") || base.endsWith("/v1")) base else "$base/v1beta"
                    }
            }
            AiProviderType.OLLAMA -> {
                trimmed
                    .removeSuffix("/api/chat")
                    .removeSuffix("/api/generate")
                    .removeSuffix("/api/tags")
                    .removeSuffix("/v1/chat/completions")
                    .removeSuffix("/v1/models")
                    .removeSuffix("/v1")
                    .trimEnd('/')
            }
            else -> {
                trimmed
                    .removeSuffix("/chat/completions")
                    .removeSuffix("/models")
                    .trimEnd('/')
            }
        }
    }

    fun resolveChatEndpoint(providerType: AiProviderType, rawUrl: String, modelId: String): String {
        val root = normalizeRootUrl(providerType, rawUrl)
        return when (providerType) {
            AiProviderType.GEMINI_DIRECT -> {
                val cleanModel = modelId.trim().removePrefix("models/")
                "$root/models/$cleanModel:generateContent"
            }
            AiProviderType.OLLAMA -> {
                val rawLower = rawUrl.trim().lowercase()
                if (rawLower.endsWith("/v1") || rawLower.endsWith("/v1/chat/completions")) {
                    "$root/v1/chat/completions"
                } else {
                    "$root/api/chat"
                }
            }
            else -> "$root/chat/completions"
        }
    }

    fun resolveModelsEndpoint(providerType: AiProviderType, rawUrl: String): String {
        val root = normalizeRootUrl(providerType, rawUrl)
        return when (providerType) {
            AiProviderType.GEMINI_DIRECT -> "$root/models"
            AiProviderType.OLLAMA -> "$root/api/tags"
            else -> "$root/models"
        }
    }

    suspend fun discoverModels(
        slot: ApiSlotEntity,
        apiKey: String?
    ): ModelDiscoveryResult = withContext(ioDispatcher) {
        val providerType = AiProviderType.fromStoredName(slot.providerType)
        if (providerType.requiresApiKey && apiKey.isNullOrBlank()) {
            return@withContext ModelDiscoveryResult(
                success = false,
                providerType = providerType,
                models = emptyList(),
                statusTag = "KEY_NOT_CONFIGURED",
                errorDetail = "Configure an API key for ${slot.label} before discovering live models."
            )
        }

        when (providerType) {
            AiProviderType.OPENROUTER -> discoverOpenRouterModels(slot.baseUrl, apiKey)
            AiProviderType.HUGGINGFACE -> discoverHuggingFaceModels(slot.baseUrl, apiKey)
            AiProviderType.GEMINI_DIRECT -> discoverGeminiDirectModels(slot.baseUrl, apiKey)
            AiProviderType.OLLAMA -> discoverOllamaModels(slot.baseUrl, apiKey)
            AiProviderType.GROQ, AiProviderType.DEEPSEEK, AiProviderType.OPENAI_COMPAT ->
                discoverOpenAiCompatModels(providerType, slot.baseUrl, apiKey)
        }
    }

    fun pickReplacementModel(
        discovered: List<DiscoveredModel>,
        currentModel: String,
        preferFree: Boolean
    ): DiscoveredModel? {
        val candidates = discovered.filter { it.supportsChat && it.id != currentModel }
        if (candidates.isEmpty()) return null
        return if (preferFree) {
            candidates.firstOrNull { it.isVerifiedFree } ?: candidates.first()
        } else {
            candidates.first()
        }
    }

    internal fun parseOpenRouterModelsJson(rawJson: String): List<DiscoveredModel> {
        val root = JSONObject(rawJson)
        val data = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<DiscoveredModel>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val name = obj.optString("name").ifBlank { id }
            val arch = obj.optJSONObject("architecture")
            val modality = arch?.optString("modality")?.lowercase().orEmpty()
            val outMods = arch?.optJSONArray("output_modalities")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it).lowercase() }
            }.orEmpty()

            val supportsChat = when {
                outMods.isNotEmpty() -> "text" in outMods
                modality.contains("->") -> modality.substringAfter("->").contains("text")
                else -> !isLikelyNonChatModelId(id)
            }
            if (!supportsChat) continue

            val pricing = obj.optJSONObject("pricing")
            val promptPrice = pricing?.optString("prompt")?.toDoubleOrNull()
            val completionPrice = pricing?.optString("completion")?.toDoubleOrNull()
            val verifiedFree = promptPrice != null &&
                completionPrice != null &&
                promptPrice == 0.0 &&
                completionPrice == 0.0

            val pricingLabel = if (verifiedFree) {
                "Verified Free ($0/tok)"
            } else if (promptPrice != null && completionPrice != null) {
                "Paid (prompt=${promptPrice}, comp=${completionPrice})"
            } else {
                "Pricing unverified"
            }

            list.add(
                DiscoveredModel(
                    id = id,
                    displayName = name,
                    providerType = AiProviderType.OPENROUTER,
                    supportsChat = true,
                    isVerifiedFree = verifiedFree,
                    contextLength = obj.optInt("context_length", 0),
                    pricingNote = pricingLabel
                )
            )
        }
        return list.sortedWith(compareByDescending<DiscoveredModel> { it.isVerifiedFree }.thenByDescending { it.contextLength })
    }

    internal fun parseGeminiModelsJson(rawJson: String): List<DiscoveredModel> {
        val root = JSONObject(rawJson)
        val models = root.optJSONArray("models") ?: return emptyList()
        val out = mutableListOf<DiscoveredModel>()
        for (i in 0 until models.length()) {
            val obj = models.optJSONObject(i) ?: continue
            val rawName = obj.optString("name").trim()
            val id = rawName.removePrefix("models/")
            if (id.isBlank()) continue

            val methods = obj.optJSONArray("supportedGenerationMethods")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }
            }.orEmpty()
            val supportsGenerate = "generateContent" in methods
            if (!supportsGenerate || isLikelyNonChatModelId(id)) continue

            out.add(
                DiscoveredModel(
                    id = id,
                    displayName = obj.optString("displayName").ifBlank { id },
                    providerType = AiProviderType.GEMINI_DIRECT,
                    supportsChat = true,
                    isVerifiedFree = true,
                    contextLength = obj.optInt("inputTokenLimit", 0),
                    pricingNote = "Gemini Direct API"
                )
            )
        }
        return out.sortedByDescending { it.contextLength }
    }

    internal fun parseOllamaTagsJson(rawJson: String): List<DiscoveredModel> {
        val root = JSONObject(rawJson)
        val models = root.optJSONArray("models") ?: return emptyList()
        val out = mutableListOf<DiscoveredModel>()
        for (i in 0 until models.length()) {
            val obj = models.optJSONObject(i) ?: continue
            val name = obj.optString("name").ifBlank { obj.optString("model") }.trim()
            if (name.isBlank()) continue
            val details = obj.optJSONObject("details")
            val paramSize = details?.optString("parameter_size").orEmpty()
            val quant = details?.optString("quantization_level").orEmpty()
            val note = listOf(paramSize, quant).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Local Ollama model" }
            out.add(
                DiscoveredModel(
                    id = name,
                    displayName = name,
                    providerType = AiProviderType.OLLAMA,
                    supportsChat = !isLikelyNonChatModelId(name),
                    isVerifiedFree = true,
                    contextLength = 0,
                    pricingNote = note
                )
            )
        }
        return out.filter { it.supportsChat }
    }

    internal fun parseOpenAiCompatModelsJson(
        providerType: AiProviderType,
        rawJson: String
    ): List<DiscoveredModel> {
        val root = JSONObject(rawJson)
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<DiscoveredModel>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank() || isLikelyNonChatModelId(id)) continue
            val contextLen = obj.optInt("context_window", obj.optInt("context_length", 0))
            out.add(
                DiscoveredModel(
                    id = id,
                    displayName = id,
                    providerType = providerType,
                    supportsChat = true,
                    isVerifiedFree = providerType.supportsFreeTier,
                    contextLength = contextLen,
                    pricingNote = providerType.displayName
                )
            )
        }
        return out
    }

    private fun discoverOpenRouterModels(baseUrl: String, apiKey: String?): ModelDiscoveryResult {
        val url = resolveModelsEndpoint(AiProviderType.OPENROUTER, baseUrl)
        return executeGet(AiProviderType.OPENROUTER, url, apiKey) { body ->
            parseOpenRouterModelsJson(body)
        }
    }

    private fun discoverGeminiDirectModels(baseUrl: String, apiKey: String?): ModelDiscoveryResult {
        val url = resolveModelsEndpoint(AiProviderType.GEMINI_DIRECT, baseUrl)
        return try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .apply {
                    if (!apiKey.isNullOrBlank()) header("x-goog-api-key", apiKey)
                }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val cls = HttpErrorClassifier.classifyHttpCode(resp.code, body, AiProviderType.GEMINI_DIRECT.displayName)
                    return ModelDiscoveryResult(false, AiProviderType.GEMINI_DIRECT, emptyList(), cls.statusTag, cls.userFriendlyMessage)
                }
                val parsed = parseGeminiModelsJson(body)
                ModelDiscoveryResult(
                    success = parsed.isNotEmpty(),
                    providerType = AiProviderType.GEMINI_DIRECT,
                    models = parsed,
                    statusTag = if (parsed.isNotEmpty()) "ONLINE" else "MODEL_UNAVAILABLE",
                    errorDetail = if (parsed.isEmpty()) "No generateContent models returned by Gemini Direct API." else ""
                )
            }
        } catch (e: Exception) {
            val cls = HttpErrorClassifier.classifyException(e, AiProviderType.GEMINI_DIRECT, baseUrl)
            ModelDiscoveryResult(false, AiProviderType.GEMINI_DIRECT, emptyList(), cls.statusTag, PromptInjectionFirewall.redactSecrets(cls.userFriendlyMessage))
        }
    }

    private fun discoverHuggingFaceModels(baseUrl: String, apiKey: String?): ModelDiscoveryResult {
        val routerModelsUrl = resolveModelsEndpoint(AiProviderType.HUGGINGFACE, baseUrl)
        val routerRes = executeGet(AiProviderType.HUGGINGFACE, routerModelsUrl, apiKey) { body ->
            parseOpenAiCompatModelsJson(AiProviderType.HUGGINGFACE, body)
        }
        if (routerRes.success && routerRes.models.isNotEmpty()) {
            return routerRes
        }
        // Fallback to public Hugging Face Hub Inference Provider catalog when router /models returns 404 or limited list
        if (routerRes.statusTag in setOf("AUTH_ERROR", "CREDITS_REQUIRED", "PERMISSION_ERROR")) {
            return routerRes
        }
        return try {
            val hubUrl = "https://huggingface.co/api/models?pipeline_tag=text-generation&inference_provider=all&sort=downloads&direction=-1&limit=25"
            val req = Request.Builder()
                .url(hubUrl)
                .get()
                .apply {
                    if (!apiKey.isNullOrBlank()) header("Authorization", "Bearer $apiKey")
                }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val cls = HttpErrorClassifier.classifyHttpCode(resp.code, body, AiProviderType.HUGGINGFACE.displayName)
                    return ModelDiscoveryResult(false, AiProviderType.HUGGINGFACE, emptyList(), cls.statusTag, cls.userFriendlyMessage)
                }
                val arr = JSONArray(body)
                val out = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        if (id.isBlank() || isLikelyNonChatModelId(id)) continue
                        add(
                            DiscoveredModel(
                                id = id,
                                displayName = id,
                                providerType = AiProviderType.HUGGINGFACE,
                                supportsChat = true,
                                isVerifiedFree = true,
                                pricingNote = "HF Inference Provider"
                            )
                        )
                    }
                }
                ModelDiscoveryResult(
                    success = out.isNotEmpty(),
                    providerType = AiProviderType.HUGGINGFACE,
                    models = out,
                    statusTag = if (out.isNotEmpty()) "ONLINE" else "MODEL_UNAVAILABLE",
                    errorDetail = if (out.isEmpty()) "No active HF text-generation models found." else ""
                )
            }
        } catch (e: Exception) {
            val cls = HttpErrorClassifier.classifyException(e, AiProviderType.HUGGINGFACE, baseUrl)
            ModelDiscoveryResult(false, AiProviderType.HUGGINGFACE, emptyList(), cls.statusTag, PromptInjectionFirewall.redactSecrets(cls.userFriendlyMessage))
        }
    }

    private fun discoverOllamaModels(baseUrl: String, apiKey: String?): ModelDiscoveryResult {
        val tagsUrl = resolveModelsEndpoint(AiProviderType.OLLAMA, baseUrl)
        return try {
            val req = Request.Builder()
                .url(tagsUrl)
                .get()
                .apply {
                    if (!apiKey.isNullOrBlank()) header("Authorization", "Bearer $apiKey")
                }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val root = normalizeRootUrl(AiProviderType.OLLAMA, baseUrl)
                    return executeGet(AiProviderType.OLLAMA, "$root/v1/models", apiKey) { b ->
                        parseOpenAiCompatModelsJson(AiProviderType.OLLAMA, b)
                    }
                }
                val parsed = parseOllamaTagsJson(body)
                ModelDiscoveryResult(
                    success = true,
                    providerType = AiProviderType.OLLAMA,
                    models = parsed,
                    statusTag = if (parsed.isNotEmpty()) "ONLINE" else "MODEL_UNAVAILABLE",
                    errorDetail = if (parsed.isEmpty()) "Ollama reachable, but 0 models are installed. Run 'ollama pull qwen2.5:7b' on your Ollama host." else ""
                )
            }
        } catch (e: Exception) {
            val cls = HttpErrorClassifier.classifyException(e, AiProviderType.OLLAMA, baseUrl)
            ModelDiscoveryResult(false, AiProviderType.OLLAMA, emptyList(), cls.statusTag, PromptInjectionFirewall.redactSecrets(cls.userFriendlyMessage))
        }
    }

    private fun discoverOpenAiCompatModels(
        providerType: AiProviderType,
        baseUrl: String,
        apiKey: String?
    ): ModelDiscoveryResult {
        val url = resolveModelsEndpoint(providerType, baseUrl)
        return executeGet(providerType, url, apiKey) { body ->
            parseOpenAiCompatModelsJson(providerType, body)
        }
    }

    private fun executeGet(
        providerType: AiProviderType,
        url: String,
        apiKey: String?,
        parser: (String) -> List<DiscoveredModel>
    ): ModelDiscoveryResult {
        return try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .apply {
                    if (!apiKey.isNullOrBlank()) header("Authorization", "Bearer $apiKey")
                }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val cls = HttpErrorClassifier.classifyHttpCode(resp.code, body, providerType.displayName)
                    return ModelDiscoveryResult(false, providerType, emptyList(), cls.statusTag, PromptInjectionFirewall.redactSecrets(cls.userFriendlyMessage))
                }
                val parsed = parser(body)
                ModelDiscoveryResult(
                    success = parsed.isNotEmpty(),
                    providerType = providerType,
                    models = parsed,
                    statusTag = if (parsed.isNotEmpty()) "ONLINE" else "MODEL_UNAVAILABLE",
                    errorDetail = if (parsed.isEmpty()) "No compatible chat models found in provider catalog." else ""
                )
            }
        } catch (e: Exception) {
            val cls = HttpErrorClassifier.classifyException(e, providerType, url)
            ModelDiscoveryResult(false, providerType, emptyList(), cls.statusTag, PromptInjectionFirewall.redactSecrets(cls.userFriendlyMessage))
        }
    }

    private fun isLikelyNonChatModelId(id: String): Boolean {
        val lower = id.lowercase()
        val blocked = listOf(
            "embedding", "embed", "whisper", "tts", "dall-e", "imagen",
            "moderation", "aqa", "rerank", "transcribe", "speech", "audio-only", "guard"
        )
        return blocked.any { it in lower }
    }

    private fun isPrivateLanHost(host: String): Boolean {
        if (host.endsWith(".local")) return true
        val parts = host.split('.')
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
    }
}
