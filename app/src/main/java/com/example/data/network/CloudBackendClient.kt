package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CloudStatusResponse(
    val reachable: Boolean,
    val serviceName: String,
    val workerActive: Boolean,
    val queueDepth: Int,
    val details: String
)

data class CloudTaskDto(
    val id: String,
    val title: String,
    val description: String,
    val department: String,
    val status: String,
    val priority: Int,
    val verificationEvidence: String,
    val errorMessage: String,
    val createdAt: String,
    val updatedAt: String
)

class CloudBackendClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun checkHealth(baseUrl: String): CloudStatusResponse = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext CloudStatusResponse(
                reachable = false,
                serviceName = "Not Configured",
                workerActive = false,
                queueDepth = 0,
                details = "Deploy the included /backend service and enter its URL in Settings to enable 24/7 cloud workers."
            )
        }
        val normalized = baseUrl.trimEnd('/')
        try {
            val req = Request.Builder().url("$normalized/health").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext CloudStatusResponse(
                        reachable = false,
                        serviceName = "Unreachable (HTTP ${res.code})",
                        workerActive = false,
                        queueDepth = 0,
                        details = raw.take(180)
                    )
                }
                val json = JSONObject(raw)
                CloudStatusResponse(
                    reachable = true,
                    serviceName = json.optString("service", "aether-cloud-engine"),
                    workerActive = json.optBoolean("workerActive", false),
                    queueDepth = json.optInt("queueDepth", 0),
                    details = "Connected to cloud engine (${json.optString("uptime", "live")})."
                )
            }
        } catch (e: Exception) {
            CloudStatusResponse(
                reachable = false,
                serviceName = "Offline",
                workerActive = false,
                queueDepth = 0,
                details = e.localizedMessage ?: "Connection failed"
            )
        }
    }

    suspend fun fetchCloudTasks(baseUrl: String, adminToken: String, limit: Int = 50): Result<List<CloudTaskDto>> =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank()) return@withContext Result.failure(IllegalStateException("Cloud backend URL is not configured."))
            if (adminToken.isBlank()) return@withContext Result.failure(IllegalStateException("Cloud admin token is not configured."))
            try {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/api/ceo/objectives?limit=${limit.coerceIn(1, 100)}")
                    .header("Authorization", "Bearer $adminToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) return@withContext Result.failure(IllegalStateException("HTTP ${res.code}: $raw"))
                    val rows = JSONObject(raw).optJSONArray("tasks") ?: org.json.JSONArray()
                    val tasks = (0 until rows.length()).mapNotNull { index ->
                        val item = rows.optJSONObject(index) ?: return@mapNotNull null
                        CloudTaskDto(
                            id = item.optString("id"),
                            title = item.optString("title"),
                            description = item.optString("description"),
                            department = item.optString("department"),
                            status = item.optString("status", "UNKNOWN"),
                            priority = item.optInt("priority", 2),
                            verificationEvidence = item.optString("verification_evidence"),
                            errorMessage = item.optString("error_message"),
                            createdAt = item.optString("created_at"),
                            updatedAt = item.optString("updated_at")
                        )
                    }
                    Result.success(tasks)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun dispatchObjective(baseUrl: String, adminToken: String, title: String, directive: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Cloud backend URL is not configured."))
            }
            val normalized = baseUrl.trimEnd('/')
            try {
                val body = JSONObject().apply {
                    put("title", title)
                    put("directive", directive)
                }.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

                if (adminToken.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Cloud admin token is not configured."))
                }
                val req = Request.Builder()
                    .url("$normalized/api/ceo/objectives")
                    .header("Authorization", "Bearer $adminToken")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("HTTP ${res.code}: $raw"))
                    }
                    Result.success(raw)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
