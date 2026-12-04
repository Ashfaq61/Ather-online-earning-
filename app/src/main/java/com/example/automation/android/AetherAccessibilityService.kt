package com.example.automation.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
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
        val nodes = mutableListOf<UiNodeSummary>()
        collectNodes(root, nodes, limit = 30)
        AutomationTelemetryBus.updateVisibleUiTree(pkg, nodes)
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
        val root = rootInActiveWindow ?: return 0
        val nodes = mutableListOf<UiNodeSummary>()
        collectNodes(root, nodes, limit = 30)
        AutomationTelemetryBus.updateVisibleUiTree(root.packageName?.toString() ?: "active", nodes)
        AutomationTelemetryBus.updateLastActionStatus("Captured ${nodes.size} visible UI nodes")
        return nodes.size
    }

    fun clickNodeByText(targetText: String): Boolean {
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
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        AutomationTelemetryBus.updateLastActionStatus("Input text into focused field: ${if (ok) "verified" else "failed"}")
        return ok
    }

    fun performScroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findFirstScrollable(root) ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val ok = scrollable.performAction(action)
        AutomationTelemetryBus.updateLastActionStatus("Scroll ${if (forward) "down" else "up"}: ${if (ok) "verified" else "failed"}")
        return ok
    }

    fun performSwipeUpGesture(): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.72f
        val endY = metrics.heightPixels * 0.28f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, out: MutableList<UiNodeSummary>, limit: Int) {
        if (node == null || out.size >= limit) return
        val label = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
        if (label.isNotBlank() || node.isClickable || node.isEditable) {
            out.add(
                UiNodeSummary(
                    className = node.className?.toString()?.substringAfterLast('.') ?: "View",
                    text = label.ifBlank { "[Interactive element]" },
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isScrollable = node.isScrollable
                )
            )
        }
        for (i in 0 until node.childCount) {
            if (out.size >= limit) break
            collectNodes(node.getChild(i), out, limit)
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
