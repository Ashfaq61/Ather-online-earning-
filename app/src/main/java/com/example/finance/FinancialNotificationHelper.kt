package com.example.finance

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.local.AetherDao
import com.example.data.local.FinancialAlertEntity
import java.util.UUID

object FinancialNotificationHelper {

    private const val CHANNEL_ID = "money_matrix_financial_alerts"
    private const val CHANNEL_NAME = "Money Matrix Financial Alerts"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time payment verification, reconciliation discrepancy, and withdrawal status alerts."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    suspend fun emitAlert(
        dao: AetherDao,
        context: Context?,
        alertType: String,
        title: String,
        message: String,
        severity: String = "INFO",
        relatedEntityId: String = ""
    ): FinancialAlertEntity {
        val alert = FinancialAlertEntity(
            id = "flt_${UUID.randomUUID().toString().take(8)}",
            alertType = alertType,
            title = title,
            message = message,
            severity = severity,
            relatedEntityId = relatedEntityId,
            isRead = false,
            timestamp = System.currentTimeMillis()
        )
        dao.upsertFinancialAlert(alert)
        if (context != null) {
            postAndroidNotificationIfPermitted(context, alert)
        }
        return alert
    }

    fun postAndroidNotificationIfPermitted(context: Context, alert: FinancialAlertEntity) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            ensureNotificationChannel(context)
            val priority = when (alert.severity.uppercase()) {
                "CRITICAL", "WARNING" -> NotificationCompat.PRIORITY_HIGH
                else -> NotificationCompat.PRIORITY_DEFAULT
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(alert.title)
                .setContentText(alert.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .setPriority(priority)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
        }
    }
}
