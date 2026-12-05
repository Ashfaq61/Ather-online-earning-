package com.example.paperclip

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Authenticated private HTTPS client for AETHER AI's Paperclip Cloud Bridge (/api/paperclip/ routes).
 * Never talks to Firebase, never logs bearer tokens, and blocks insecure non-HTTPS remote URLs.
 */
class PaperclipEngineClient(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val overviewAdapter = moshi.adapter(PaperclipOverview::class.java)
    private val statusAdapter = moshi.adapter(PaperclipStatusDto::class.java)
    private val issueAdapter = moshi.adapter(PaperclipIssueDto::class.java)
    private val heartbeatAdapter = moshi.adapter(PaperclipHeartbeatDto::class.java)
    private val agentAdapter = moshi.adapter(PaperclipAgentDto::class.java)
    private val mapAdapter = moshi.adapter(Map::class.java)

    companion object {
        const val KEYSTORE_PAPERCLIP_TOKEN_ALIAS = "paperclip_admin_token"

        fun isValidPrivateEndpoint(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return false
            return try {
                val uri = URI(trimmed)
                val scheme = uri.scheme?.lowercase().orEmpty()
                val host = uri.host?.lowercase().orEmpty()
                when (scheme) {
                    "https" -> host.isNotBlank()
                    "http" -> host == "127.0.0.1" || host == "localhost"
                    else -> false
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun fetchStatus(baseUrl: String, bearerToken: String?): Result<PaperclipStatusDto> =
        executeGet(baseUrl, bearerToken, "/api/paperclip/status") { raw ->
            val dto = statusAdapter.fromJson(raw)
                ?: throw IllegalStateException("Malformed Paperclip status response")
            dto.copy(
                summaryMessage = "Cloud Paperclip bridge live • PostgreSQL=${dto.databaseConnected} • Upstream=${dto.upstream.reachable}"
            )
        }

    suspend fun fetchOverview(baseUrl: String, bearerToken: String?): Result<PaperclipOverview> =
        executeGet(baseUrl, bearerToken, "/api/paperclip/overview") { raw ->
            val dto = overviewAdapter.fromJson(raw)
                ?: throw IllegalStateException("Malformed Paperclip overview response")
            dto.copy(cloudConnected = true)
        }

    suspend fun syncCompany(baseUrl: String, bearerToken: String?): Result<String> =
        executePost(baseUrl, bearerToken, "/api/paperclip/sync-company", emptyMap<String, Any>()) { raw ->
            raw
        }

    suspend fun createIssue(
        baseUrl: String,
        bearerToken: String?,
        title: String,
        description: String,
        department: String,
        workflowType: String,
        requiresApproval: Boolean
    ): Result<PaperclipIssueDto> = executePost(
        baseUrl,
        bearerToken,
        "/api/paperclip/issues",
        mapOf(
            "title" to title,
            "description" to description,
            "department" to department,
            "workflowType" to workflowType,
            "requiresApproval" to requiresApproval,
            "priority" to "HIGH"
        )
    ) { raw ->
        issueAdapter.fromJson(raw) ?: throw IllegalStateException("Malformed Paperclip issue JSON")
    }

    suspend fun invokeHeartbeat(
        baseUrl: String,
        bearerToken: String?,
        agentId: String,
        issueId: String?,
        estimatedCostCents: Int
    ): Result<PaperclipHeartbeatDto> = executePost(
        baseUrl,
        bearerToken,
        "/api/paperclip/agents/$agentId/heartbeat",
        buildMap {
            if (!issueId.isNullOrBlank()) put("issueId", issueId)
            put("estimatedCostCents", estimatedCostCents)
        }
    ) { raw ->
        heartbeatAdapter.fromJson(raw) ?: throw IllegalStateException("Malformed Paperclip heartbeat JSON")
    }

    suspend fun updateBudgetCap(
        baseUrl: String,
        bearerToken: String?,
        budgetMonthlyCents: Int,
        agentId: String? = null
    ): Result<String> = executePost(
        baseUrl,
        bearerToken,
        "/api/paperclip/budgets",
        buildMap {
            put("budgetMonthlyCents", budgetMonthlyCents)
            if (!agentId.isNullOrBlank()) put("agentId", agentId)
        }
    ) { raw -> raw }

    suspend fun assignAgentAdapter(
        baseUrl: String,
        bearerToken: String?,
        agentId: String,
        adapterType: String
    ): Result<PaperclipAgentDto> = executePost(
        baseUrl,
        bearerToken,
        "/api/paperclip/agents/$agentId/adapter",
        mapOf("adapterType" to adapterType)
    ) { raw ->
        agentAdapter.fromJson(raw) ?: throw IllegalStateException("Malformed Paperclip agent JSON")
    }

    private suspend fun <T> executeGet(
        baseUrl: String,
        bearerToken: String?,
        path: String,
        parser: (String) -> T
    ): Result<T> = withContext(ioDispatcher) {
        if (!isValidPrivateEndpoint(baseUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Paperclip endpoint must use HTTPS (or loopback HTTP for local testing)."))
        }
        val token = bearerToken?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Paperclip admin token missing in Keystore."))
        }
        try {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}$path")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${res.code}: ${raw.take(180)}"))
                }
                Result.success(parser(raw))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun <T> executePost(
        baseUrl: String,
        bearerToken: String?,
        path: String,
        payload: Map<String, Any>,
        parser: (String) -> T
    ): Result<T> = withContext(ioDispatcher) {
        if (!isValidPrivateEndpoint(baseUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Paperclip endpoint must use HTTPS (or loopback HTTP for local testing)."))
        }
        val token = bearerToken?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Paperclip admin token missing in Keystore."))
        }
        try {
            val json = mapAdapter.toJson(payload)
            val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}$path")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful && res.code != 409) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${res.code}: ${raw.take(180)}"))
                }
                Result.success(parser(raw))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
