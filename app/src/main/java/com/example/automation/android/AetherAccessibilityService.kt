package com.example.automation.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.text.InputType
import com.example.automation.browser.MarketplaceBrowserPolicy
import com.example.automation.freelance.FreelanceExecutionAgentPolicy
import com.example.automation.freelance.FreelanceAgentSession
import com.example.automation.freelance.FreelanceScreenAction
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Transparent, user-authorized AccessibilityService.
 * Only inspects screen hierarchy or executes actions when explicitly connected by the user
 * in Android Settings AND armed in the Aether AI Android Automation screen.
 */
class AetherAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AutomationTelemetryBus.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!AutomationTelemetryBus.state.value.automationArmedByUser) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: event?.packageName?.toString() ?: "unknown"
        if (pkg != packageName) AutomationTelemetryBus.setCurrentMarketplaceUrl(null)
        captureTree(pkg, root)
    }

    override fun onInterrupt() {
        AutomationTelemetryBus.updateLastActionStatus("Accessibility service interrupted by system")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        AutomationTelemetryBus.setAccessibilityConnected(false)
    }

    fun refreshSnapshot(): Int {
        if (!isAutomationArmed(FreelanceScreenAction.INSPECT_SCREEN)) return 0
        val root = rootInActiveWindow ?: return 0
        val pkg = root.packageName?.toString() ?: "active"
        val count = captureTree(pkg, root)
        AutomationTelemetryBus.updateLastActionStatus("Captured $count visible UI nodes from $pkg")
        return count
    }

    fun captureScreenSnapshot(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        if (!isAutomationArmed(FreelanceScreenAction.INSPECT_SCREEN)) {
            val msg = "Blocked: arm the visible automation session before capturing the screen."
            AutomationTelemetryBus.updateLastActionStatus(msg)
            onComplete(false, msg)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val msg = "Accessibility takeScreenshot requires Android 11+ (API 30)."
            AutomationTelemetryBus.updateLastActionStatus(msg)
            onComplete(false, msg)
            return
        }
        val activeRoot = rootInActiveWindow ?: run {
            val msg = "Screenshot blocked: no active screen is available for a fresh safety inspection."
            AutomationTelemetryBus.updateLastActionStatus(msg)
            onComplete(false, msg)
            return
        }
        val activePackage = activeRoot.packageName?.toString() ?: "active"
        captureTree(activePackage, activeRoot)
        if (!FreelanceExecutionAgentPolicy.canCaptureScreenshot(
                AutomationTelemetryBus.state.value.securityBarrierDetected
            )
        ) {
            val msg = "Screenshot blocked: a sensitive field or verification barrier is visible. Close it before capturing a preview."
            AutomationTelemetryBus.updateLastActionStatus(msg)
            onComplete(false, msg)
            return
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hwBuffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    val raw = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                    hwBuffer.close()
                    val previewBitmap = raw?.copy(Bitmap.Config.ARGB_8888, false)
                    raw?.recycle()
                    val msg = if (previewBitmap != null) {
                        "Captured verified Accessibility screenshot (${previewBitmap.width}x${previewBitmap.height})"
                    } else {
                        "Screenshot captured empty buffer."
                    }
                    AutomationTelemetryBus.updateScreenshotBitmap(previewBitmap, msg)
                    onComplete(previewBitmap != null, msg)
                }

                override fun onFailure(errorCode: Int) {
                    val msg = "Screenshot failed with error code $errorCode."
                    AutomationTelemetryBus.updateLastActionStatus(msg)
                    onComplete(false, msg)
                }
            }
        )
    }

    fun clickNodeByText(targetText: String): Boolean {
        if (!isAutomationArmed(FreelanceScreenAction.CLICK_NON_COMMITMENT)) return false
        if (MarketplaceBrowserPolicy.requiresHumanApprovalForLabel(targetText)) {
            AutomationTelemetryBus.updateLastActionStatus("Blocked: this marketplace commitment/action requires explicit human approval.")
            return false
        }
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText)
        for (node in matches) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    val ok = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    AutomationTelemetryBus.updateLastActionStatus("Click '$targetText': ${if (ok) "verified" else "failed"}")
                    return ok
                }
                current = current.parent
            }
        }
        AutomationTelemetryBus.updateLastActionStatus("No clickable node matching '$targetText'")
        return false
    }

    fun inputTextInFocusedField(text: String): Boolean {
        if (!isAutomationArmed(FreelanceScreenAction.FILL_NON_SECRET_FIELD)) return false
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: run {
            AutomationTelemetryBus.updateLastActionStatus("No focused editable input field found.")
            return false
        }
        val fieldHints = listOfNotNull(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) focused.hintText?.toString() else null,
            focused.contentDescription?.toString(),
            focused.viewIdResourceName,
            focused.text?.toString()
        ).joinToString(" ").lowercase()
        val fieldType = when {
            focused.isPassword -> "password"
            (focused.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_PHONE -> "tel"
            else -> "text"
        }
        if (FreelanceExecutionAgentPolicy.isSensitiveField(fieldType, fieldHints)) {
            AutomationTelemetryBus.updateLastActionStatus(
                "Blocked: authentication, contact, financial and identity fields require manual human input."
            )
            return false
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        focused.refresh()
        val verified = ok && focused.text?.toString()?.contains(text.take(12)) == true
        AutomationTelemetryBus.updateLastActionStatus(
            "Input text into focused field: ${if (verified) "verified" else if (ok) "dispatched (unverified)" else "failed"}"
        )
        return ok
    }

    fun performScroll(forward: Boolean): Boolean {
        if (!isAutomationArmed(FreelanceScreenAction.READ_PAGE)) return false
        val root = rootInActiveWindow ?: return false
        val scrollable = findFirstScrollable(root) ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val ok = scrollable.performAction(action)
        AutomationTelemetryBus.updateLastActionStatus("Scroll ${if (forward) "down" else "up"}: ${if (ok) "verified" else "failed"}")
        return ok
    }

    fun performSwipeUpGesture(): Boolean = performSwipeGesture(up = true)

    fun performSwipeGesture(up: Boolean): Boolean {
        if (!isAutomationArmed(FreelanceScreenAction.READ_PAGE)) return false
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (up) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
        val endY = if (up) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val ok = dispatchGesture(gesture, null, null)
        AutomationTelemetryBus.updateLastActionStatus("Swipe ${if (up) "up" else "down"} gesture: ${if (ok) "dispatched" else "failed"}")
        return ok
    }

    fun performGlobalNavigation(actionId: Int, label: String): Boolean {
        AutomationTelemetryBus.updateLastActionStatus(
            "Blocked: global Android navigation is disabled during guarded freelance sessions."
        )
        return false
    }

    private fun isAutomationArmed(action: FreelanceScreenAction): Boolean {
        val state = AutomationTelemetryBus.state.value
        if (state.emergencyStopActive) {
            AutomationTelemetryBus.updateLastActionStatus("Blocked: Emergency Stop is active. Resume manually in AETHER before screen control.")
            return false
        }
        val activePackage = rootInActiveWindow?.packageName?.toString()
        if (!FreelanceExecutionAgentPolicy.isAuthorizedForegroundPackage(packageName, activePackage) ||
            state.currentPackageName != packageName
        ) {
            if (activePackage != packageName) AutomationTelemetryBus.setCurrentMarketplaceUrl(null)
            AutomationTelemetryBus.updateLastActionStatus("Blocked: the freshly inspected foreground screen is outside AETHER marketplace browser.")
            return false
        }
        val decision = FreelanceExecutionAgentPolicy.evaluate(
            action,
            FreelanceAgentSession(
                accessibilityEnabled = state.accessibilityConnected,
                automationArmedByOwner = state.automationArmedByUser,
                emergencyStop = state.emergencyStopActive,
                currentUrl = state.currentMarketplaceUrl,
                securityBarrier = state.securityBarrierDetected
            )
        )
        if (!decision.allowed) AutomationTelemetryBus.updateLastActionStatus("Blocked: ${decision.reason}")
        return decision.allowed
    }

    private fun captureTree(pkg: String, root: AccessibilityNodeInfo): Int {
        val nodes = mutableListOf<UiNodeSummary>()
        val textLines = mutableListOf<String>()
        var hasPasswordOrLogin = false
        var hasCaptchaHint = false
        var hasSensitiveField = false

        collectNodes(root, nodes, textLines, limit = 35) { node, label ->
            if (label == "[Sensitive field hidden]") hasSensitiveField = true
            if (node.isPassword) hasPasswordOrLogin = true
            val low = label.lowercase()
            if ("captcha" in low || "verify you are human" in low || "i'm not a robot" in low) {
                hasCaptchaHint = true
            }
            if ("one-time password" in low || "enter otp" in low || "two-factor" in low) {
                hasPasswordOrLogin = true
            }
        }

        val barrier = when {
            hasCaptchaHint -> "CAPTCHA / Human Verification detected — pause automation for manual operator resolution."
            hasSensitiveField -> "Sensitive financial or identity field detected — hide it before capturing screenshots or continuing automation."
            hasPasswordOrLogin -> "Login / Password / OTP field detected — manual operator input required."
            else -> null
        }

        AutomationTelemetryBus.updateVisibleUiTree(
            packageName = pkg,
            nodes = nodes,
            screenTextPreview = textLines.distinct().joinToString("\n"),
            securityBarrierDetected = barrier
        )
        return nodes.size
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<UiNodeSummary>,
        textLines: MutableList<String>,
        limit: Int,
        onInspect: (AccessibilityNodeInfo, String) -> Unit
    ) {
        if (node == null) return
        val label = (node.text ?: node.contentDescription ?: node.hintText)?.toString()?.trim().orEmpty()
        val fieldHints = listOfNotNull(
            node.hintText?.toString(),
            node.contentDescription?.toString(),
            node.viewIdResourceName,
            label
        ).joinToString(" ")
        val fieldType = when {
            node.isPassword -> "password"
            (node.inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_PHONE -> "tel"
            else -> "text"
        }
        val safeLabel = FreelanceExecutionAgentPolicy.safeAccessibilityLabel(fieldType, fieldHints)
            .let { if (it == "[Sensitive field hidden]") it else label }
        onInspect(node, safeLabel)
        if (safeLabel.isNotBlank() && textLines.size < 45) {
            textLines.add(safeLabel.take(120))
        }
        if (out.size < limit && (safeLabel.isNotBlank() || node.isClickable || node.isEditable)) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            out.add(
                UiNodeSummary(
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    text = safeLabel.ifBlank { "[Interactive element]" },
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isScrollable = node.isScrollable,
                    boundsSummary = "[${rect.left},${rect.top}-${rect.right},${rect.bottom}]"
                )
            )
        }
        for (i in 0 until node.childCount) {
            if (out.size >= limit && textLines.size >= 45) break
            collectNodes(node.getChild(i), out, textLines, limit, onInspect)
        }
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstScrollable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    companion object {
        @Volatile
        var instance: AetherAccessibilityService? = null
            private set
    }
}
