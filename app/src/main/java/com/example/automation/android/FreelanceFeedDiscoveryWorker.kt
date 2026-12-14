package com.example.automation.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import com.example.data.local.ClientLeadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Imports attributed, public remote contract opportunities from free feeds.
 * Sources are polled every six hours (within each provider's published limits).
 * This worker never signs into marketplaces, sends messages, bids, or submits applications.
 */
class FreelanceFeedDiscoveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? AetherApplication ?: return@withContext Result.retry()
        val settings = app.settingsStore.settingsFlow.first()
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) {
            AutomationTelemetryBus.updateLastActionStatus("Freelance discovery paused: Autonomous Mode is OFF or Emergency Stop is active.")
            return@withContext Result.success()
        }

        var successfulSources = 0
        var imported = 0
        val errors = mutableListOf<String>()

        // Jobicy: free public API, no key required. Contract-only, worldwide-eligible results.
        runCatching {
            val root = fetchJson(JOBICY_URL)
            val jobs = root.optJSONArray("jobs") ?: JSONArray()
            successfulSources++
            for (index in 0 until jobs.length()) {
                if (isStopped) return@withContext Result.retry()
                val job = jobs.optJSONObject(index) ?: continue
                val typeText = jsonText(job, "jobType", "jobTypeSlugs").lowercase()
                if (!typeText.contains("contract")) continue
                val title = jsonText(job, "jobTitle", "title").take(240)
                val url = jsonText(job, "url", "applicationLink")
                if (title.isBlank() || !isHttps(url)) continue
                val company = jsonText(job, "companyName", "company").ifBlank { "Company not listed" }.take(160)
                val description = cleanText(jsonText(job, "jobExcerpt", "jobDescription", "description")).take(3_500)
                val rawLocation = jsonText(job, "jobGeo", "location")
                if (!FreelancePakistanEligibility.isPakistanEligible(rawLocation, worldwideFeed = false)) continue
                val location = rawLocation.ifBlank { "Remote eligibility not stated" }
                val level = jsonText(job, "jobLevel", "seniority")
                val salary = jsonText(job, "salaryMin", "salaryMax", "salaryCurrency", "salaryPeriod")
                val note = buildString {
                    append("Source: Jobicy (public feed; attribution required)\nOriginal listing: $url\nLocation: $location\n")
                    if (level.isNotBlank()) append("Level: $level\n")
                    if (salary.isNotBlank()) append("Published pay fields: $salary (verify currency/period)\n")
                    append("\n$description")
                }
                if (saveLead(app, url, company, title, "Jobicy", note)) imported++
            }
        }.onFailure { errors += "Jobicy: ${it.message ?: "request failed"}" }

        // Himalayas: free public JSON API. Restrict to Contractor + worldwide.
        runCatching {
            val root = fetchJson(HIMALAYAS_URL)
            val jobs = root.optJSONArray("jobs") ?: JSONArray()
            successfulSources++
            for (index in 0 until jobs.length()) {
                if (isStopped) return@withContext Result.retry()
                val job = jobs.optJSONObject(index) ?: continue
                val employment = job.optString("employmentType").trim()
                if (!employment.equals("Contractor", ignoreCase = true)) continue
                val title = job.optString("title").trim().take(240)
                val url = job.optString("applicationLink").trim()
                if (title.isBlank() || !isHttps(url)) continue
                val company = job.optString("companyName").ifBlank { "Company not listed" }.take(160)
                val locationRestrictions = jsonArrayText(job.optJSONArray("locationRestrictions"))
                if (!FreelancePakistanEligibility.isPakistanEligible(locationRestrictions, worldwideFeed = locationRestrictions.isBlank())) continue
                val location = if (locationRestrictions.isBlank()) "Worldwide (API worldwide filter)" else locationRestrictions
                val description = cleanText(job.optString("excerpt").ifBlank { job.optString("description") }).take(3_500)
                val salary = buildString {
                    val min = job.optString("minSalary").takeIf { it.isNotBlank() && it != "null" }
                    val max = job.optString("maxSalary").takeIf { it.isNotBlank() && it != "null" }
                    if (min != null || max != null) append("${min ?: "?"}–${max ?: "?"} ${job.optString("currency")} / ${job.optString("salaryPeriod")}")
                }
                val note = buildString {
                    append("Source: Himalayas (public feed; attribution required)\nOriginal listing: $url\nLocation eligibility: $location\n")
                    if (salary.isNotBlank()) append("Published pay: $salary (not independently verified)\n")
                    append("\n$description")
                }
                if (saveLead(app, url, company, title, "Himalayas", note)) imported++
            }
        }.onFailure { errors += "Himalayas: ${it.message ?: "request failed"}" }

        if (successfulSources == 0) {
            AutomationTelemetryBus.updateLastActionStatus("Freelance discovery failed: ${errors.joinToString(" | ")}")
            return@withContext Result.retry()
        }

        val status = "Freelance discovery complete: $imported new remote contract lead(s); $successfulSources/2 sources reachable. Proposal drafts run separately. No applications or messages sent."
        AutomationTelemetryBus.updateLastActionStatus(if (errors.isEmpty()) status else "$status Feed warnings: ${errors.joinToString(" | ")}")
        if (imported > 0) {
            FreelanceNotificationHelper.notify(
                applicationContext,
                "AETHER found contract opportunities",
                "$imported new lead(s) saved. Open Clients & Sales to review; drafts are prepared separately.",
                4102
            )
        }
        Result.success()
    }

    private fun fetchJson(endpoint: String): JSONObject {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AETHER-Android/2.10 public job discovery")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun saveLead(
        app: AetherApplication,
        url: String,
        company: String,
        title: String,
        source: String,
        note: String
    ): Boolean {
        val id = "public_" + sha256(url).take(32)
        if (app.database.dao().getClientLeadByIdOnce(id) != null) return false
        app.database.dao().upsertClientLead(
            ClientLeadEntity(
                id = id,
                clientName = company,
                platformName = "Remote contract — $source",
                projectTitle = title,
                stage = "DISCOVERED",
                proposalDraft = "",
                budgetNote = note,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    private fun jsonText(job: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = job.opt(key) ?: continue
            if (value is JSONArray) {
                val joined = jsonArrayText(value)
                if (joined.isNotBlank()) return joined
            } else {
                val text = value.toString().trim()
                if (text.isNotBlank() && text != "null") return text
            }
        }
        return ""
    }

    private fun jsonArrayText(array: JSONArray?): String {
        if (array == null) return ""
        return (0 until array.length()).mapNotNull { index ->
            array.opt(index)?.toString()?.takeIf { it.isNotBlank() && it != "null" }
        }.joinToString(", ")
    }

    private fun cleanText(value: String): String =
        value.replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isHttps(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) && value.length < 2_048

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val WORK_NAME = "aether_freelance_public_feed_discovery"
        private const val JOBICY_URL =
            "https://jobicy.com/api/jobs?count=100&type=contract&geo=anywhere"
        private const val HIMALAYAS_URL =
            "https://himalayas.app/jobs/api/search?employment_type=Contractor&worldwide=true"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<FreelanceFeedDiscoveryWorker>(6, TimeUnit.HOURS)
                .addTag("aether_freelance_public_feed")
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
