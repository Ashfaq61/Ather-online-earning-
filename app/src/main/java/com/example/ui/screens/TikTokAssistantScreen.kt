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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun TikTokAssistantScreen() {
    val context = LocalContext.current
    var replyLanguage by rememberSaveable { mutableStateOf("Auto-detect") }
    var hostMode by rememberSaveable { mutableStateOf("Manual co-host") }
    val languages = listOf("Auto-detect", "Urdu", "English", "Roman Urdu", "Punjabi", "Arabic", "Hindi")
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
        Text(
            "JARVIS-PRO se bilkul alag module. Ye panel TikTok app aur Android accessibility setup tak quick access deta hai.",
            style = MaterialTheme.typography.bodyMedium
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("LIVE assistant settings", style = MaterialTheme.typography.titleMedium)
                Text("Reply language: $replyLanguage")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val i = languages.indexOf(replyLanguage)
                        replyLanguage = languages[(i + 1) % languages.size]
                    }) { Text("Change language") }
                    OutlinedButton(onClick = {
                        hostMode = if (hostMode == "Manual co-host") "Comment drafting" else "Manual co-host"
                    }) { Text(hostMode) }
                }
                Text("Language selection is a local UI preference in this first module; AI reply generation is not connected yet.")
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Connect TikTok", style = MaterialTheme.typography.titleMedium)
                Text(if (tiktokInstalled) "TikTok appears to be installed." else "TikTok app was not detected. Install it from the official app store first.")
                Button(
                    onClick = {
                        val launch = context.packageManager.getLaunchIntentForPackage("com.zhiliaoapp.musically")
                        if (launch != null) context.startActivity(launch)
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
                Text("Supported workflow", style = MaterialTheme.typography.titleMedium)
                Text("• TikTok screens ko samajhne ke liye accessibility permission user khud enable karega.")
                Text("• Comments ke Urdu / English / Roman Urdu replies ka draft banane ka workflow aglay integration step mein AI Gateway se connect hoga.")
                Text("• LIVE hosting, gifts, battles aur moderation ke actions manual confirmation ke sath hi chalne chahiye.")
                Text("• Realistic face/voice clone ke liye apni recording, explicit consent aur TikTok synthetic-media disclosure zaroori hai.")
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Integration status", style = MaterialTheme.typography.titleMedium)
                Text("UI module and navigation: added on feature branch.")
                Text("AI comment translation/reply engine: pending.")
                Text("LIVE screen automation and battle controls: pending testing.")
                Text("Face/voice clone: not enabled; no sample recording supplied.")
            }
        }
    }
}
