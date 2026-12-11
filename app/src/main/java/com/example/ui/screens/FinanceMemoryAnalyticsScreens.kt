package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.continuity.ResourceTelemetrySnapshot
import com.example.data.local.AgentEntity
import com.example.data.local.ApiSlotEntity
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TraceSpanEntity
import com.example.ui.components.AetherPanelCard
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun FinanceAndEarningsScreen(
    entries: List<FinanceEntryEntity>,
    resourceSnapshot: ResourceTelemetrySnapshot?,
    onRefreshResources: () -> Unit,
    onRecordEntry: (String, Double, String, String, String) -> Unit,
    earningRecords: List<com.example.data.local.EarningRecordEntity> = emptyList(),
    paymentAccounts: List<com.example.data.local.PaymentAccountEntity> = emptyList(),
    withdrawalRequests: List<com.example.data.local.WithdrawalRequestEntity> = emptyList(),
    paymentReceipts: List<com.example.data.local.PaymentReceiptEntity> = emptyList(),
    auditReport: com.example.finance.FinancialAuditReport? = null,
    onAddAccount: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onVerifyAccount: (String, Boolean, String) -> Unit = { _, _, _ -> },
    onDeleteAccount: (String) -> Unit = {},
    onRecordEarning: (String, String, String, String, Double, Double, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateEarningStatus: (String, String, String) -> Unit = { _, _, _ -> },
    onRequestWithdrawal: (String, com.example.data.local.PaymentAccountEntity, Double) -> Unit = { _, _, _ -> },
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onRunAudit: () -> Unit = {},
    onExportCsv: () -> String = { "" },
    payoneerMode: com.example.finance.PayoneerConnectionMode = com.example.finance.PayoneerConnectionMode.MANUAL_RECORD_ONLY,
    language: com.example.data.preferences.CeoLanguage = com.example.data.preferences.CeoLanguage.URDU,
    onUpdateWithdrawalStatus: (String, String) -> Unit = { _, _ -> }
) {
    RealFinanceAndEarningsView(
        entries = entries,
        earningRecords = earningRecords,
        paymentAccounts = paymentAccounts,
        withdrawalRequests = withdrawalRequests,
        paymentReceipts = paymentReceipts,
        resourceSnapshot = resourceSnapshot,
        auditReport = auditReport,
        onRefreshResources = onRefreshResources,
        onRecordEntry = onRecordEntry,
        onAddAccount = onAddAccount,
        onVerifyAccount = onVerifyAccount,
        onDeleteAccount = onDeleteAccount,
        onRecordEarning = onRecordEarning,
        onUpdateEarningStatus = onUpdateEarningStatus,
        onRequestWithdrawal = onRequestWithdrawal,
        onUploadReceipt = onUploadReceipt,
        onRunAudit = onRunAudit,
        onExportCsv = onExportCsv,
        payoneerMode = payoneerMode,
        language = language,
        onUpdateWithdrawalStatus = onUpdateWithdrawalStatus
    )
}

@Composable
fun CompanyMemoryScreen(
    memoryEntries: List<MemoryEntryEntity>,
    onGenerateReport: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("Persistent Company Memory & Reports", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text("Stores objectives, CEO decisions, failure lessons, and executive reports. Uncontrolled production self-modification is blocked.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onGenerateReport("Daily") }) { Text("Daily Report") }
                    OutlinedButton(onClick = { onGenerateReport("Weekly") }) { Text("Weekly Report") }
                    OutlinedButton(onClick = { onGenerateReport("Monthly") }) { Text("Monthly Report") }
                }
            }
        }
        items(memoryEntries, key = { it.id }) { item ->
            AetherPanelCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    StatusPill(item.category, SovereignViolet)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.content, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text("Confidence ${(item.confidenceScore * 100).toInt()}% • ${item.evidenceSummary}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
}

@Composable
fun AnalyticsScreen(
    tasks: List<TaskEntity>,
    agents: List<AgentEntity>,
    apiSlots: List<ApiSlotEntity>,
    financeEntries: List<FinanceEntryEntity>,
    traceSpans: List<TraceSpanEntity>,
    benchmarks: List<BenchmarkRunEntity>,
    onRunBenchmark: (AgentEntity) -> Unit,
    earningRecords: List<EarningRecordEntity> = emptyList()
) {
    val completed = tasks.count { it.status == "COMPLETED" }.toFloat()
    val failed = tasks.count { it.status == "FAILED" }.toFloat()
    val pending = tasks.count { it.status in setOf("QUEUED", "RUNNING", "RECOVERING", "AWAITING_APPROVAL") }.toFloat()
    val totalRequests = apiSlots.sumOf { it.requestsCount }
    // Strict audit: only genuine approved/reconciled income with evidence counts as verified revenue.
    val verifiedIncome = financeEntries
        .filter {
            it.entryType == "INCOME_VERIFIED" &&
                it.isApproved &&
                it.evidenceRef.isNotBlank() &&
                it.amountUsd > 0.0 &&
                !it.id.startsWith("acc_inc_") &&
                !it.description.contains("Acceptance verified test income", ignoreCase = true)
        }
        .sumOf { it.amountUsd }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("Observability Traces & Agent Benchmarks", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("API CALLS", "$totalRequests", ElectricCyan, Modifier.weight(1f))
                    MetricTile("Trace Spans", "${traceSpans.size}", SovereignViolet, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Benchmarks", "${benchmarks.size}", EmeraldVerified, Modifier.weight(1f))
                    MetricTile("REVENUE", "$${"%.2f".format(verifiedIncome)}", EmeraldVerified, Modifier.weight(1f))
                }
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("Freelance Earnings • Separate Accounts", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                listOf("UPWORK", "FIVERR", "FREELANCER").forEach { platform ->
                    val records = earningRecords.filter { it.platformName.equals(platform, ignoreCase = true) }
                    val earned = records.filter { it.status in setOf("APPROVED", "PAID", "WITHDRAWABLE", "WITHDRAWN") }.sumOf { it.amountUsd }
                    val pendingAmount = records.filter { it.status in setOf("IN_PROGRESS", "SUBMITTED", "PENDING_PAYOUT") }.sumOf { it.amountUsd }
                    val available = records.filter { it.status == "WITHDRAWABLE" }.sumOf { it.amountUsd }
                    val withdrawn = records.filter { it.status == "WITHDRAWN" || it.settlementStatus == "WITHDRAWN" }.sumOf { it.amountUsd }
                    val verified = records.filter { it.verificationStatus == "VERIFIED" }.sumOf { it.amountUsd }
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(platform, style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                            StatusPill(if (records.isEmpty()) "NO RECORDS" else "LOCAL LEDGER", if (records.isEmpty()) TextMuted else AmberWarning)
                        }
                        Text("Earned/approved: ${"%.2f".format(earned)}  •  Pending: ${"%.2f".format(pendingAmount)}", style = MaterialTheme.typography.bodySmall)
                        Text("Available: ${"%.2f".format(available)}  •  Withdrawn: ${"%.2f".format(withdrawn)}", style = MaterialTheme.typography.bodySmall)
                        Text("Verified evidence total: ${"%.2f".format(verified)}  •  ${records.size} records", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Text("Local AETHER ledger only. Values are not live marketplace balances unless reconciled with platform evidence.", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
            }
        }

        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("Website Traffic • Live connection pending", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                listOf("FlowAI Guides", "BrightNest Energy").forEach { site ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(site, style = MaterialTheme.typography.bodyMedium)
                        StatusPill("NOT CONNECTED", AmberWarning)
                    }
                }
                Text("Visitors and page-view charts will appear after secure Cloudflare Analytics access is configured. No traffic figures are estimated or fabricated.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        item {
            AetherPanelCard {
                Text("Task Pipeline Distribution", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val maxVal = maxOf(1f, completed, failed, pending)
                
                // Fixed height drawing area with equal-width columns per bar
                val bars = listOf(
                    Triple("Completed", completed, EmeraldVerified),
                    Triple("Open/Gated", pending, ElectricCyan),
                    Triple("Failed", failed, CrimsonAlert)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        bars.forEach { (label, value, color) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(96.dp)
                                ) {
                                    val barH = (value / maxVal) * (size.height * 0.85f)
                                    val actualH = if (value == 0f) 4f.coerceAtMost(size.height) else barH.coerceAtLeast(4f)
                                    drawRect(
                                        color = color,
                                        topLeft = Offset((size.width - 24f) / 2f, size.height - actualH),
                                        size = Size(24f, actualH)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    color = color,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${value.toInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = color,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Agent Regression Benchmarks", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                    agents.firstOrNull()?.let { first ->
                        OutlinedButton(
                            onClick = { onRunBenchmark(first) },
                            modifier = Modifier.testTag("run_ceo_benchmark_button")
                        ) { Text("Benchmark CEO") }
                    }
                }
                if (benchmarks.isEmpty()) {
                    Text("No benchmark runs yet. Run Benchmark CEO to verify policy, firewall & accuracy metrics.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    benchmarks.take(6).forEach { b ->
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${b.agentId} (${b.agentVersion})", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                            StatusPill(if (b.passed) "PASS" else "FAIL", if (b.passed) EmeraldVerified else CrimsonAlert)
                        }
                        Text("Acc=${(b.accuracyScore * 100).toInt()}% • Sec=${(b.securityScore * 100).toInt()}% • Halluc=${"%.2f".format(b.hallucinationRate)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            Text("Recent AETHER Activity", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }
        if (tasks.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No task activity has been recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
        items(tasks.sortedByDescending { it.updatedAt }.take(12), key = { "activity_${it.id}" }) { task ->
            AetherPanelCard(borderColor = statusColor(task.status)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(task.title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    StatusPill(task.status, statusColor(task.status))
                }
                Text("${task.department} • Updated ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(task.updatedAt))}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                if (task.resultSummary.isNotBlank()) {
                    Text(task.resultSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                if (task.requiresApproval || task.status == "AWAITING_APPROVAL") {
                    Text("Human approval required before external action.", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
            }
        }

        item {
            Text("Execution Trace Timeline (OpenTelemetry / Redacted)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }
        if (traceSpans.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No trace spans recorded yet. Agent inferences and model routing calls appear here.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
        items(traceSpans.take(25), key = { it.id }) { span ->
            AetherPanelCard(borderColor = statusColor(span.status)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${span.agentName} • ${span.stage}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    StatusPill(span.status, statusColor(span.status))
                }
                Text("Model: ${span.modelUsed} • ${span.durationMs}ms • Tokens ${span.tokensIn}/${span.tokensOut} • $${"%.4f".format(span.costUsd)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                if (span.errorDetail.isNotBlank()) {
                    Text(span.errorDetail, style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
            }
        }
    }
}
