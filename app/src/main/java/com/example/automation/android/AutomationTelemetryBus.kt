package com.example.automation.android

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class UiNodeSummary(
    val className: String,
    val text: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val boundsSummary: String = ""
)

data class NotificationEventSummary(
    val packageName: String,
    val title: String,
    val timestamp: Long
)

data class AndroidAutomationState(
    val accessibilityConnected: Boolean = false,
    val notificationListenerConnected: Boolean = false,
    val foregroundServiceRunning: Boolean = false,
    val automationArmedByUser: Boolean = false,
    val emergencyStopActive: Boolean = false,
    val currentPackageName: String = "None",
    val currentMarketplaceUrl: String = "",
    val visibleNodes: List<UiNodeSummary> = emptyList(),
    val screenTextPreview: String = "",
    val securityBarrierDetected: String? = null,
    val lastScreenshotBitmap: Bitmap? = null,
    val recentNotifications: List<NotificationEventSummary> = emptyList(),
    val lastActionStatus: String = "Idle — awaiting user authorization"
)

object AutomationTelemetryBus {
    private val _state = MutableStateFlow(AndroidAutomationState())
    val state: StateFlow<AndroidAutomationState> = _state.asStateFlow()

    fun setAccessibilityConnected(connected: Boolean) {
        _state.update {
            it.copy(
                accessibilityConnected = connected,
                lastActionStatus = if (connected) "Accessibility service connected (standby)" else "Accessibility service disconnected"
            )
        }
    }

    fun setNotificationConnected(connected: Boolean) {
        _state.update { it.copy(notificationListenerConnected = connected) }
    }

    fun setForegroundServiceRunning(running: Boolean, status: String? = null) {
        _state.update {
            it.copy(
                foregroundServiceRunning = running,
                lastActionStatus = status ?: it.lastActionStatus
            )
        }
    }

    fun setEmergencyStopActive(active: Boolean) {
        _state.update {
            it.copy(
                emergencyStopActive = active,
                automationArmedByUser = if (active) false else it.automationArmedByUser,
                lastActionStatus = if (active) "Emergency Stop active — screen automation blocked" else "Emergency Stop cleared by owner"
            )
        }
    }

    fun setAutomationArmed(armed: Boolean) {
        _state.update {
            it.copy(
                automationArmedByUser = armed,
                lastActionStatus = if (armed) "Visible automation session armed" else "Automation disarmed"
            )
        }
    }

    fun setCurrentMarketplaceUrl(url: String?) {
        _state.update { it.copy(currentMarketplaceUrl = url.orEmpty().take(2_048)) }
    }

    fun updateVisibleUiTree(
        packageName: String,
        nodes: List<UiNodeSummary>,
        screenTextPreview: String = "",
        securityBarrierDetected: String? = null
    ) {
        _state.update {
            it.copy(
                currentPackageName = packageName,
                visibleNodes = nodes.take(35),
                screenTextPreview = screenTextPreview.take(1500),
                securityBarrierDetected = securityBarrierDetected
            )
        }
    }

    fun updateScreenshotBitmap(bitmap: Bitmap?, statusMessage: String) {
        _state.update {
            it.copy(
                lastScreenshotBitmap = bitmap,
                lastActionStatus = statusMessage
            )
        }
    }

    fun recordNotification(packageName: String, title: String) {
        // Never retain sensitive OTPs or verification codes in telemetry history
        val sanitizedTitle = if (title.contains("otp", ignoreCase = true) ||
            title.contains("verification code", ignoreCase = true)
        ) {
            "[Redacted sensitive verification notification — human action required]"
        } else {
            title.take(80)
        }
        _state.update { current ->
            val updated = (listOf(NotificationEventSummary(packageName, sanitizedTitle, System.currentTimeMillis())) +
                current.recentNotifications).take(15)
            current.copy(recentNotifications = updated)
        }
    }

    fun updateLastActionStatus(status: String) {
        _state.update { it.copy(lastActionStatus = status) }
    }

    fun resetForTests() {
        _state.value = AndroidAutomationState()
    }
}
