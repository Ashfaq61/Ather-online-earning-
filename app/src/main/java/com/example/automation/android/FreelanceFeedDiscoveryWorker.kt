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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Imports public, attributed freelance/contract opportunities from AETHER's
 * scheduled GitHub feed. It never signs into marketplaces or submits applications.
 */
class FreelanceFeedDiscoveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? AetherApplication ?: return@withContext Result.retry()
        val settings = app.settingsStore.settingsFlow.first()
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) {
            AutomationTelemetryBus.updateLastActionStatus("Freelance public-feed discovery paused by Autonomous Mode / Emergency Stop.")
            return@withContext Result.success()
        }

        val connection = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AETHER-Android/2.7 public freelance feed reader")
        }

        try {
            if (connection.responseCode !in 200..299) {
                AutomationTelemetryBus.updateLastActionStatus("Freelance feed HTTP ${connection.responseCode}; will retry.")
                return@withContext Result.retry()
            }
            val payload = connection.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(payload)
            val jobs = root.optJSONArray("jobs") ?: return@withContext Result.success()
            var imported = 0
            for (index in 0 until jobs.length()) {
                if (isStopped) return@withContext Result.retry()
                val job = jobs.optJSONObject(index) ?: continue
                val title = job.optString("title").trim()
                val url = job.optString("url").trim()
                if (title.isBlank() || !url.startsWith("https://")) continue
                val id = "public_" + sha256(url).take(32)
                if (app.database.dao().getClientLeadByIdOnce(id) != null) continue

                val source = job.optString("source", "Public feed").take(80)
                val company = job.optString("company", "Company not listed").take(160)
                val description = job.optString("description").take(4_000)
                val note = "Source: $source\nOriginal listing: $url\n\n$description"
                app.database.dao().upsertClientLead(
                    ClientLeadEntity(
                        id = id,
                        clientName = company,
                        platformName = "Public freelance feed — $source",
                        projectTitle = title.take(240),
                        stage = "DISCOVERED",
                        proposalDraft = "",
                        budgetNote = note,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }
            AutomationTelemetryBus.updateLastActionStatus(
                "Freelance public-feed discovery complete: $imported new attributed leads imported. No applications sent."
            )
            if (imported > 0) FreelanceNotificationHelper.notify(applicationContext, "AETHER found freelance opportunities", "$imported new public lead(s) saved. Review details in AETHER Leads.", 4102)
            Result.success()
        } catch (error: Exception) {
            AutomationTelemetryBus.updateLastActionStatus("Freelance feed discovery error: ${error.message ?: "network error"}")
            Result.retry()
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val WORK_NAME = "aether_freelance_public_feed_discovery"
        private const val FEED_URL =
            "https://raw.githubusercontent.com/Ashfaq61/Ather-online-earning-/main/data/freelance-opportunities.json"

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
