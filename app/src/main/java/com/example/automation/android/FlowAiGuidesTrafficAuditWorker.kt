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
import com.example.data.local.AetherDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.preferences.AppSettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Read-only daily public-site audit. It never generates traffic or changes site configuration.
 * Private analytics and Search Console metrics remain UNKNOWN until an authorized API is connected.
 */
class FlowAiGuidesTrafficAuditWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication
        val settingsStore = app?.settingsStore ?: AppSettingsDataStore(applicationContext)
        val settings = settingsStore.settingsFlow.first()
        if (settings.emergencyStopActive || !settings.autonomousModeEnabled) return Result.success()

        val dao = (app?.database ?: AetherDatabase.getInstance(applicationContext)).dao()
        return try {
            val report = withContext(Dispatchers.IO) { inspectSite() }
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "AETHER CEO — FlowAI Guides Traffic Audit",
                    action = "FLOWAI_DAILY_TRAFFIC_DIAGNOSTIC",
                    target = SITE_URL,
                    policyResult = "READ_ONLY",
                    details = report
                )
            )
            Result.success()
        } catch (error: Exception) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "AETHER CEO — FlowAI Guides Traffic Audit",
                    action = "FLOWAI_TRAFFIC_AUDIT_UNAVAILABLE",
                    target = SITE_URL,
                    policyResult = "UNKNOWN",
                    details = "Public-site audit failed: ${error.javaClass.simpleName}: ${error.message?.take(180)}"
                )
            )
            Result.retry()
        }
    }

    private fun inspectSite(): String {
        val home = fetch(SITE_URL)
        val robots = fetch("$SITE_URL/robots.txt")
        val sitemap = fetch("$SITE_URL/sitemap.xml")
        val html = home.body.lowercase()
        val robotsText = robots.body.lowercase()
        val sitemapText = sitemap.body.lowercase()
        val hasCanonical = Regex("<link[^>]+rel=[\"']canonical[\"'][^>]+href=", RegexOption.IGNORE_CASE).containsMatchIn(home.body) ||
            Regex("<link[^>]+href=[\"'][^\"']+[\"'][^>]+rel=[\"']canonical[\"']", RegexOption.IGNORE_CASE).containsMatchIn(home.body)
        val hasNoIndex = Regex("<meta[^>]+name=[\"']robots[\"'][^>]+content=[\"'][^\"']*noindex", RegexOption.IGNORE_CASE).containsMatchIn(home.body)
        val cloudflareBeacon = html.contains("static.cloudflareinsights.com/beacon.min.js") ||
            html.contains("data-cf-beacon")
        val sitemapListed = robotsText.contains("sitemap:")
        val sitemapLooksValid = sitemap.status in 200..299 && (sitemapText.contains("<urlset") || sitemapText.contains("<sitemapindex"))
        return buildString {
            append("CheckedAt=${System.currentTimeMillis()}; site=$SITE_URL; ")
            append("homepageHttp=${home.status}; robotsHttp=${robots.status}; sitemapHttp=${sitemap.status}; ")
            append("robotsDisallowAll=${Regex("(?m)^\\s*disallow:\\s*/\\s*$").containsMatchIn(robotsText)}; ")
            append("robotsListsSitemap=$sitemapListed; sitemapLooksValid=$sitemapLooksValid; ")
            append("canonicalPresent=$hasCanonical; homepageNoindex=$hasNoIndex; ")
            append("cloudflareWebAnalyticsBeaconPresent=$cloudflareBeacon; ")
            append("privateAnalyticsVisits=UNKNOWN (no authorized analytics API); ")
            append("searchConsoleIndexingAndQueries=UNKNOWN (no Search Console connection); ")
            append("interpretation=HTTP checks show public reachability only, not visitor counts or Google indexing.")
        }
    }

    private fun fetch(url: String): HttpResult {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AETHER-CEO-TrafficAudit/1.0")
        }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..399) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText().take(MAX_BODY_CHARS) }.orEmpty()
            HttpResult(status, body)
        } finally {
            connection.disconnect()
        }
    }

    private data class HttpResult(val status: Int, val body: String)

    companion object {
        const val SITE_URL = "https://flowai-guides-site.pages.dev"
        private const val WORK_NAME = "flowai_guides_daily_traffic_audit"
        private const val MAX_BODY_CHARS = 250_000

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<FlowAiGuidesTrafficAuditWorker>(24, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .addTag(WORK_NAME)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
