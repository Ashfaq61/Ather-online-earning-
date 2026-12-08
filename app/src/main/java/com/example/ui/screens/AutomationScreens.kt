package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.automation.android.AetherAccessibilityService
import com.example.automation.android.AndroidAutomationState
import com.example.automation.browser.BrowserAgentController
import com.example.automation.browser.BrowserDomSnapshot
import com.example.data.local.BrowserHistoryEntity
import com.example.ui.BrowserTabState
import com.example.ui.components.AetherPanelCard
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserAutomationScreen(
    tabs: List<BrowserTabState>,
    activeTabIndex: Int,
    history: List<BrowserHistoryEntity>,
    onSelectTab: (Int) -> Unit,
    onAddTab: (String, String) -> Unit,
    onRecordVerification: (String, String, String, String, String, Boolean) -> Unit
) {
    val activeTab = tabs.getOrElse(activeTabIndex) { BrowserTabState("tab_default", "Hugging Face", "https://huggingface.co") }
    var urlInput by remember(activeTabIndex) { mutableStateOf(activeTab.url) }
    var selectorInput by remember { mutableStateOf("") }
    var textValueInput by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<BrowserDomSnapshot?>(null) }
    var verificationBanner by remember { mutableStateOf("Ready — WebView agent verifies DOM state after every action.") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("Autonomous Browser Agent", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Inspects live DOM elements, fills/clicks/scrolls with post-action verification, captures screenshots, and respects anti-bot rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(tabs) { idx, tab ->
                        FilterChip(
                            selected = idx == activeTabIndex,
                            onClick = { onSelectTab(idx) },
                            label = { Text(tab.title) }
                        )
                    }
                    item {
                        OutlinedButton(onClick = { onAddTab("GitHub", "https://github.com/Ashfaq61") }) {
                            Text("+ Tab")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("GitHub Account & Repository — same embedded browser", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onAddTab("GitHub Account", "https://github.com/Ashfaq61") },
                        modifier = Modifier.testTag("open_github_account")
                    ) { Text("Open GitHub Account") }
                    OutlinedButton(
                        onClick = { onAddTab("AETHER Repository", "https://github.com/Ashfaq61/Ather-online-earning-") },
                        modifier = Modifier.testTag("open_aether_github_repo")
                    ) { Text("Open AETHER Repo") }
                }
                Spacer(Modifier.height(6.dp))
                Text("Freelance Marketplace Workbench — same embedded browser, no marketplace API keys", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onAddTab("Upwork — Find Work", "https://www.upwork.com/nx/find-work/") },
                        modifier = Modifier.testTag("open_upwork_workbench")
                    ) { Text("Open Upwork Jobs") }
                    OutlinedButton(
                        onClick = { onAddTab("Fiverr — Seller Home", "https://www.fiverr.com/") },
                        modifier = Modifier.testTag("open_fiverr_workbench")
                    ) { Text("Open Fiverr Seller") }
                }
                Text(
                    "AETHER can research jobs, inspect requirements, draft tailored proposals, prepare gigs and routine buyer replies here. Sign in and complete OTP/CAPTCHA yourself. Proposal submission needs your explicit authorization; contracts, refunds, payouts and security changes always need your approval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Text("Social Media Accounts — X and LinkedIn excluded", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(onClick = { onAddTab("Facebook Account", "https://www.facebook.com/") }, modifier = Modifier.testTag("open_facebook_login")) {
                            Text("Facebook")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onAddTab("Instagram Account", "https://www.instagram.com/") }, modifier = Modifier.testTag("open_instagram_login")) {
                            Text("Instagram")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onAddTab("TikTok Account", "https://www.tiktok.com/login") }, modifier = Modifier.testTag("open_tiktok_login")) {
                            Text("TikTok")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onAddTab("YouTube Studio", "https://studio.youtube.com/") }, modifier = Modifier.testTag("open_youtube_login")) {
                            Text("YouTube")
                        }
                    }
                }
                Text(
                    "Sign in on each platform yourself. Session cookies are retained by the embedded browser where the platform permits it. Google may require its official sign-in flow instead of embedded WebView; OTP/CAPTCHA and security checks remain yours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Permitted URL") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_url_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (BrowserAgentController.isUrlPermitted(urlInput)) {
                                webViewRef?.loadUrl(urlInput)
                                verificationBanner = "Navigated to $urlInput"
                                onRecordVerification(urlInput, activeTab.title, "NAVIGATE", "-", "Requested URL load", true)
                            } else {
                                verificationBanner = "Blocked unsafe URL scheme (only http/https permitted)."
                                onRecordVerification(urlInput, activeTab.title, "NAVIGATE", "-", verificationBanner, false)
                            }
                        },
                        modifier = Modifier.testTag("browser_go_button")
                    ) { Text("Go") }
                }
            }
        }

        item {
            AetherPanelCard {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (view != null) {
                                        CookieManager.getInstance().flush()
                                        BrowserAgentController.inspectDom(view) { snap ->
                                            snapshot = snap
                                            verificationBanner = "Verified page load: ${snap.title} (${snap.interactiveElements.size} interactive nodes)"
                                        }
                                    }
                                }
                            }
                            loadUrl(activeTab.url)
                            webViewRef = this
                        }
                    },
                    update = { webView ->
                        webViewRef = webView
                        if (webView.url != activeTab.url && BrowserAgentController.isUrlPermitted(activeTab.url)) {
                            webView.loadUrl(activeTab.url)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(520.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(verificationBanner, style = MaterialTheme.typography.labelMedium, color = EmeraldVerified)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        webViewRef?.let { wv ->
                            BrowserAgentController.inspectDom(wv) { snap ->
                                snapshot = snap
                                verificationBanner = "Captured ${snap.interactiveElements.size} DOM elements & screenshot"
                                onRecordVerification(snap.url, snap.title, "INSPECT_DOM", "body", verificationBanner, true)
                            }
                        }
                    }, modifier = Modifier.testTag("browser_inspect_button")) { Text("Inspect & Capture") }

                    OutlinedButton(onClick = {
                        webViewRef?.let { wv ->
                            BrowserAgentController.scrollPage(wv, down = true) { ok, msg ->
                                verificationBanner = msg
                                onRecordVerification(wv.url.orEmpty(), wv.title.orEmpty(), "SCROLL_DOWN", "window", msg, ok)
                            }
                        }
                    }) { Text("Scroll") }
                }
            }
        }

        item {
            AetherPanelCard {
                Text("Verified DOM Action Runner", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = selectorInput,
                    onValueChange = { selectorInput = it },
                    label = { Text("CSS Selector (tap element below to auto-fill)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = textValueInput,
                    onValueChange = { textValueInput = it },
                    label = { Text("Input Value (for form fill)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        webViewRef?.let { wv ->
                            BrowserAgentController.clickSelector(wv, selectorInput) { ok, msg ->
                                verificationBanner = msg
                                onRecordVerification(wv.url.orEmpty(), wv.title.orEmpty(), "CLICK", selectorInput, msg, ok)
                            }
                        }
                    }) { Text("Click & Verify") }
                    OutlinedButton(onClick = {
                        webViewRef?.let { wv ->
                            BrowserAgentController.fillInputSelector(wv, selectorInput, textValueInput) { ok, msg ->
                                verificationBanner = msg
                                onRecordVerification(wv.url.orEmpty(), wv.title.orEmpty(), "FILL_INPUT", selectorInput, msg, ok)
                            }
                        }
                    }) { Text("Type & Verify") }
                }
            }
        }

        snapshot?.let { snap ->
            snap.securityBarrierDetected?.let { barrier ->
                item {
                    AetherPanelCard(borderColor = AmberWarning) {
                        Text("Human Verification Required", style = MaterialTheme.typography.titleSmall, color = AmberWarning)
                        Spacer(Modifier.height(4.dp))
                        Text(barrier, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            if (snap.screenshotBitmap != null) {
                item {
                    AetherPanelCard(borderColor = SovereignViolet) {
                        Text("Latest Verified Screenshot Capture", style = MaterialTheme.typography.titleSmall, color = SovereignViolet)
                        Spacer(Modifier.height(6.dp))
                        Image(
                            bitmap = snap.screenshotBitmap.asImageBitmap(),
                            contentDescription = "Captured WebView screenshot",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                    }
                }
            }
            item {
                AetherPanelCard {
                    Text("Detected Interactive Elements (${snap.interactiveElements.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    snap.interactiveElements.take(10).forEach { el ->
                        OutlinedButton(
                            onClick = { selectorInput = el.selector },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Text("${el.tag}: ${el.label} (${el.selector})", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                AetherPanelCard {
                    Text("Verified Browser Task History", style = MaterialTheme.typography.titleSmall)
                    history.take(8).forEach { h ->
                        Text(
                            text = "${h.actionType} • ${if (h.verifiedSuccess) "VERIFIED" else "FAILED"} • ${h.verificationResult}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (h.verifiedSuccess) EmeraldVerified else AmberWarning
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AndroidAutomationScreen(
    state: AndroidAutomationState,
    onArmToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotificationPermission = granted }
    )

    var targetNodeText by remember { mutableStateOf("") }
    var inputFieldText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("Android Autonomous Automation", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Uses Android-approved AccessibilityService, NotificationListenerService, and a visible Foreground Service. Never runs hidden monitoring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Visible Automation Session", style = MaterialTheme.typography.titleSmall)
                        Text(state.lastActionStatus, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Switch(
                        checked = state.automationArmedByUser,
                        onCheckedChange = onArmToggle,
                        modifier = Modifier.testTag("android_automation_arm_switch")
                    )
                }
            }
        }

        item {
            AetherPanelCard {
                Text("Permission & Service Readiness", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ServiceStatusRow(
                    label = "Accessibility Service",
                    enabled = state.accessibilityConnected,
                    actionText = "Open Settings",
                    onAction = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )
                Spacer(Modifier.height(6.dp))
                ServiceStatusRow(
                    label = "Notification Listener",
                    enabled = state.notificationListenerConnected,
                    actionText = "Open Settings",
                    onAction = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
                Spacer(Modifier.height(6.dp))
                ServiceStatusRow(
                    label = "Post Notifications (FGS)",
                    enabled = hasNotificationPermission,
                    actionText = "Grant",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("UI Tree & Gesture Controls", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = targetNodeText,
                    onValueChange = { targetNodeText = it },
                    label = { Text("Node Text to Click") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = inputFieldText,
                    onValueChange = { inputFieldText = it },
                    label = { Text("Text for Focused Input") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { AetherAccessibilityService.instance?.refreshSnapshot() },
                        enabled = state.accessibilityConnected
                    ) { Text("Read Screen") }
                    OutlinedButton(
                        onClick = { AetherAccessibilityService.instance?.clickNodeByText(targetNodeText) },
                        enabled = state.accessibilityConnected && targetNodeText.isNotBlank()
                    ) { Text("Click Node") }
                    OutlinedButton(
                        onClick = { AetherAccessibilityService.instance?.performScroll(true) },
                        enabled = state.accessibilityConnected
                    ) { Text("Scroll") }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { AetherAccessibilityService.instance?.inputTextInFocusedField(inputFieldText) },
                        enabled = state.accessibilityConnected && inputFieldText.isNotBlank()
                    ) { Text("Type Focused") }
                    OutlinedButton(
                        onClick = { AetherAccessibilityService.instance?.performSwipeGesture(true) },
                        enabled = state.accessibilityConnected
                    ) { Text("Swipe Up") }
                    OutlinedButton(
                        onClick = { AetherAccessibilityService.instance?.captureScreenSnapshot() },
                        enabled = state.accessibilityConnected && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ) { Text("Screenshot") }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            AetherAccessibilityService.instance?.performGlobalNavigation(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK,
                                "Back"
                            )
                        },
                        enabled = state.accessibilityConnected
                    ) { Text("Back") }
                    OutlinedButton(
                        onClick = {
                            AetherAccessibilityService.instance?.performGlobalNavigation(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME,
                                "Home"
                            )
                        },
                        enabled = state.accessibilityConnected
                    ) { Text("Home") }
                    OutlinedButton(
                        onClick = {
                            AetherAccessibilityService.instance?.performGlobalNavigation(
                                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS,
                                "Recents"
                            )
                        },
                        enabled = state.accessibilityConnected
                    ) { Text("Recents") }
                }
            }
        }

        state.securityBarrierDetected?.let { barrier ->
            item {
                AetherPanelCard(borderColor = AmberWarning) {
                    Text("Automation Guard Alert", style = MaterialTheme.typography.titleSmall, color = AmberWarning)
                    Spacer(Modifier.height(4.dp))
                    Text(barrier, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        state.lastScreenshotBitmap?.let { bmp ->
            item {
                AetherPanelCard(borderColor = ElectricCyan) {
                    Text("Latest Accessibility Screenshot (${bmp.width}x${bmp.height})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Captured Accessibility screen",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }
        }

        item {
            AetherPanelCard {
                Text("Captured Screen Hierarchy (${state.currentPackageName})", style = MaterialTheme.typography.titleSmall)
                if (state.screenTextPreview.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Extracted Screen Text:\n${state.screenTextPreview.take(360)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (state.visibleNodes.isEmpty()) {
                    Text("No screen nodes captured yet. Enable Accessibility Service & arm session above.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    state.visibleNodes.take(12).forEach { node ->
                        Text(
                            text = "${node.className}: ${node.text} ${node.boundsSummary} ${if (node.isClickable) "[Clickable]" else ""}${if (node.isEditable) "[Input]" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("Captured Notifications (${state.recentNotifications.size}) • OTP Redacted", style = MaterialTheme.typography.titleSmall, color = SovereignViolet)
                Spacer(Modifier.height(4.dp))
                if (state.recentNotifications.isEmpty()) {
                    Text("No notifications captured yet. Enable Notification Listener and arm session.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    state.recentNotifications.take(10).forEach { ev ->
                        Text(
                            text = "[${ev.packageName}] ${ev.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceStatusRow(
    label: String,
    enabled: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            StatusPill(
                text = if (enabled) "CONNECTED" else "NOT ENABLED",
                color = statusColor(if (enabled) "ACTIVE" else "PENDING")
            )
        }
        OutlinedButton(onClick = onAction) { Text(actionText) }
    }
}
