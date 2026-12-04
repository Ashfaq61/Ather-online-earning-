package com.example.automation.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AetherDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.network.CloudBackendClient
import com.example.data.preferences.AppSettingsDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

class AetherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AetherDatabase.getInstance(applicationContext)
        val dao = db.dao()
        val settings = AppSettingsDataStore(applicationContext).settingsFlow.first()
        val runnable = dao.getRunnableTasksOnce()

        val cloudStatus = if (settings.cloudBackendUrl.isNotBlank()) {
            CloudBackendClient().checkHealth(settings.cloudBackendUrl)
        } else {
            null
        }

        val summary = buildString {
            append("WorkManager check: ${runnable.size} queued/recovering tasks.")
            if (cloudStatus != null) {
                append(" Cloud backend: ${cloudStatus.serviceName} (${cloudStatus.details})")
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "WorkManager Scheduler",
                action = "PERIODIC_SYNC_CHECK",
                target = "TaskQueue & CloudEngine",
                policyResult = "ALLOWED",
                details = summary
            )
        )
        AutomationTelemetryBus.updateLastActionStatus(summary)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "aether_periodic_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AetherSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
