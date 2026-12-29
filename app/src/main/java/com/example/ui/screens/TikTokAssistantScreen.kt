package com.example.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.TikTokReplyUiState
import com.example.automation.android.AndroidAutomationState

@Composable
fun TikTokAssistantScreen(
    replyState: TikTokReplyUiState,
    automationState: AndroidAutomationState,
    onUseVisibleText: (String) -> Unit,
    onRefreshScreen: () -> Unit,
    onGenerateReply: (String, String) -> Unit
) {
    val context = LocalContext.current
    var replyLanguage by rememberSaveable { mutableStateOf("Urdu") }
    var hostMode by rememberSaveable { mutableStateOf("Manual co-host") }
    var viewerComment by rememberSaveable { mutableStateOf("") }
    val languages = listOf("Urdu", "English", "Roman Urdu", "Punjabi", "Arabic", "Hindi")
    val tiktokInstalled = rememberSaveable {
        try {
            context.packageManager.getPackageInfo("com.zhiliaoapp.musically", PackageManager.PackageInfoFlags.of(0))
            true
        } catch (_: Exception) { false }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AETHER • TikTok LIVE Assistant", style = MaterialTheme.typography.headlineSmall)
        Text("JARVIS-PRO se alag module. Viewer comment ka AI reply draft banayein; post karne se pehle khud review karein.")

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live screen reader (user-controlled)", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !automationState.accessibilityConnected -> "Accessibility service is not connected."
                        !automationState.automationArmedByUser -> "Service connected. Arm the session in Android Automation before reading."
                        automationState.currentPackageName != "com.zhiliaoapp.musically" -> "Open TikTok LIVE first. Current app: ${automationState.currentPackageName}"
                        else -> "TikTok screen detected. Review the visible text below before using it."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = onRefreshScreen,
                    enabled = automationState.accessibilityConnected && automationState.automationArmedByUser,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Refresh TikTok screen text") }
                if (automationState.currentPackageName == "com.zhiliaoapp.musically" && automationState.screenTextPreview.isNotBlank()) {
                    Text(automationState.screenTextPreview.take(900), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("No TikTok screen text captured yet.", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        viewerComment = automationState.screenTextPreview.take(1000)
                        onUseVisibleText(automationState.screenTextPreview)
                    },
                    enabled = automationState.accessibilityConnected &&
                        automationState.automationArmedByUser &&
                        automationState.currentPackageName == "com.zhiliaoapp.musically" &&
                        automationState.screenTextPreview.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Use captured text in reply box") }
                Text("Nothing is posted automatically. Check the captured text and edit it before generating a reply.")
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI comment reply draft", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = viewerComment,
                    onValueChange = { viewerComment = it.take(1000) },
                    label = { Text("TikTok LIVE viewer comment") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val i = languages.indexOf(replyLanguage)
                        replyLanguage = languages[(i + 1) % languages.size]
                    }) { Text("Language: $replyLanguage") }
                    OutlinedButton(onClick = {
                        hostMode = if (hostMode == "Manual co-host") "Comment drafting" else "Manual co-host"
                    }) { Text(hostMode) }
                }
                Button(
                    onClick = { onGenerateReply(viewerComment, replyLanguage) },
                    enabled = viewerComment.isNotBlank() && !replyState.isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Generate reply draft (free-first AI)") }
                if (replyState.isLoading) CircularProgressIndicator()
                if (replyState.error != null) Text(replyState.error, color = MaterialTheme.colorScheme.error)
                if (replyState.draft.isNotBlank()) {
                    Text("Review before posting", style = MaterialTheme.typography.labelLarge)
                    Text(replyState.draft, style = MaterialTheme.typography.bodyLarge)
                }
                Text("AETHER AI router is configured to prioritize free providers. If no free provider is configured, the app will show an error; it will not silently select a paid model.")
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Connect TikTok", style = MaterialTheme.typography.titleMedium)
                Text(if (tiktokInstalled) "TikTok appears to be installed." else "TikTok app was not detected. Install it from the official app store first.")
                Button(
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage("com.zhiliaoapp.musically")?.let(context::startActivity)
                    },
                    enabled = tiktokInstalled,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Open TikTok") }
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Open Android Accessibility settings") }
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Safety and next integrations", style = MaterialTheme.typography.titleMedium)
                Text("• Screen reading/action requires the user to enable Android Accessibility permission.")
                Text("• Replies are drafts only; no automatic comment posting.")
                Text("• LIVE hosting, gifts, Battles and moderation actions remain manual-confirmation tasks.")
                Text("• A realistic face/voice clone requires your own recording, explicit consent and applicable TikTok synthetic-media disclosure.")
            }
        }
    }
}
