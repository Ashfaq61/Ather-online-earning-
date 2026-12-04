package com.example.automation.android

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AetherNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        AutomationTelemetryBus.setNotificationConnected(true)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!AutomationTelemetryBus.state.value.automationArmedByUser) return
        val title = sbn.notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        if (title.isNotBlank()) {
            AutomationTelemetryBus.recordNotification(sbn.packageName, title)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AutomationTelemetryBus.setNotificationConnected(false)
    }
}
