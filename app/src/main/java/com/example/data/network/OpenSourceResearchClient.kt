package com.example.data.network

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DiscoveredRepository(
    val id: String,
    val source: String, // "GitHub" or "HuggingFace"
    val fullName: String,
    val description: String,
    val url: String,
    val licenseName: String,
    val starsOrDownloads: Long,
    val updatedAt: String,
    val languageOrTask: String,
    val compatibilityAssessment: String
)

data class PlatformUrlProbeResult(
    val url: String,
    val reachable: Boolean,
    val httpCode: Int?,
    val isHttps: Boolean,
    val details: String
)

class OpenSourceResearchClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun verifyOfficialPlatformUrl(officialUrl: String): PlatformUrlProbeResult =
        withContext(ioDispatcher) {
            val trimmed = officialUrl.trim()
            val isHttps = trimmed.startsWith("https://", ignoreCase = true)
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
                return@withContext PlatformUrlProbeResult(
                    url = trimmed,
                    reachable = false,
                    httpCode = null,
                    isHttps = false,
                    details = "Invalid scheme: official platform URL must start with https://"
                )
            }
            try {
                val req = Request.Builder()
                    .url(trimmed)
                    .head()
                    .header("User-Agent", "AetherAI-Research-Verifier/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val reachable = resp.code in 200..405
                    PlatformUrlProbeResult(
                        url = trimmed,
                        reachable = reachable,
                        httpCode = resp.code,
                        isHttps = isHttps,
                        details = if (reachable) {
                            "HTTP ${resp.code} (${if (isHttps) "HTTPS TLS" else "HTTP unencrypted"})"
                        } else {
                            "HTTP ${resp.code} unexpected status"
                        }
                    )
                }
            } catch (e: Exception) {
                PlatformUrlProbeResult(
                    url = trimmed,
                    reachable = false,
                    httpCode = null,
                    isHttps = isHttps,
                    details = "Probe error: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }

    suspend fun searchGitHub(query: String, githubToken: String? = null): Result<List<DiscoveredRepository>> =
        withContext(ioDispatcher) {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = "https://api.github.com/search/repositories?q=$encoded&sort=updated&order=desc&per_page=8"
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "AetherAI-Android-Research/1.0")
                if (!githubToken.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $githubToken")
                }

                client.newCall(builder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("GitHub API HTTP ${response.code}: ${body.take(180)}")
                        )
                    }
                    val root = JSONObject(body)
                    val items = root.optJSONArray("items") ?: JSONArray()
                    val list = buildList {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val license = obj.optJSONObject("license")?.optString("spdx_id")
                                ?.takeIf { it.isNotBlank() && it != "NOASSERTION" } ?: "Check License"
                            val stars = obj.optLong("stargazers_count", 0L)
                            val lang = obj.optString("language").ifBlank { "Multi" }
                            val compat = evaluateCompatibility(license, lang, stars)
                            add(
                                DiscoveredRepository(
                                    id = "gh_${obj.optLong("id")}",
                                    source = "GitHub",
                                    fullName = obj.optString("full_name"),
                                    description = obj.optString("description").ifBlank { "No description provided." },
                                    url = obj.optString("html_url"),
                                    licenseName = license,
                                    starsOrDownloads = stars,
                                    updatedAt = obj.optString("pushed_at").take(10),
                                    languageOrTask = lang,
                                    compatibilityAssessment = compat
                                )
                            )
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun searchHuggingFace(query: String, hfToken: String? = null): Result<List<DiscoveredRepository>> =
        withContext(ioDispatcher) {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = "https://huggingface.co/api/models?search=$encoded&sort=downloads&direction=-1&limit=8"
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AetherAI-Android-Research/1.0")
                if (!hfToken.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $hfToken")
                }

                client.newCall(builder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Hugging Face API HTTP ${response.code}: ${body.take(180)}")
                        )
                    }
                    val items = JSONArray(body)
                    val list = buildList {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val modelId = obj.optString("id")
                            val downloads = obj.optLong("downloads", 0L)
                            val pipeline = obj.optString("pipeline_tag").ifBlank { "inference" }
                            val lastMod = obj.optString("lastModified").take(10)
                            val tags = obj.optJSONArray("tags")
                            var license = "Check Model Card"
                            if (tags != null) {
                                for (t in 0 until tags.length()) {
                                    val tag = tags.optString(t)
                                    if (tag.startsWith("license:")) {
                                        license = tag.removePrefix("license:")
                                        break
                                    }
                                }
                            }
                            add(
                                DiscoveredRepository(
                                    id = "hf_${modelId.replace('/', '_')}",
                                    source = "HuggingFace",
                                    fullName = modelId,
                                    description = "Pipeline: $pipeline | Cloud/API compatible via HF Router or local GGUF",
                                    url = "https://huggingface.co/$modelId",
                                    licenseName = license,
                                    starsOrDownloads = downloads,
                                    updatedAt = lastMod.ifBlank { "Recent" },
                                    languageOrTask = pipeline,
                                    compatibilityAssessment = "Cloud API ready; verify license ($license) & VRAM before local run"
                                )
                            )
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun evaluateCompatibility(license: String, language: String, stars: Long): String {
        val permissive = license in setOf("MIT", "Apache-2.0", "BSD-3-Clause", "BSD-2-Clause", "ISC")
        val runtime = when (language.lowercase()) {
            "python", "typescript", "javascript" -> "Cloud Worker / Backend compatible"
            "kotlin", "java" -> "Android / JVM compatible"
            else -> "Inspect runtime dependencies"
        }
        val licenseNote = if (permissive) "Permissive ($license)" else "Review license ($license)"
        val health = if (stars >= 100) "Active community" else "Early-stage / verify code"
        return "$licenseNote • $runtime • $health"
    }
}
