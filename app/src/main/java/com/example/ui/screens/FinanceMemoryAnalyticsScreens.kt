package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.continuity.ResourceTelemetrySnapshot
import com.example.data.local.AgentEntity
import com.example.data.local.ApiSlotEntity
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.FinanceEntryEntity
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
    onRecordEntry: (String, Double, String, String, String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    val verifiedIncome = entries.filter { it.entryType == "INCOME_VERIFIED" }.sumOf { it.amountUsd }
    val pendingIncome = entries.filter { it.entryType == "INCOME_PENDING" }.sumOf { it.amountUsd }
    val expenses = entries.filter { it.entryType == "EXPENSE" }.sumOf { it.amountUsd }
    val netProfit = verifiedIncome - expenses

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("add_finance_fab"),
                containerColor = EmeraldVerified,
                contentColor = ObsidianBlack
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Record transaction")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AetherPanelCard(borderColor = EmeraldVerified) {
                    Text("Finance & Verified Ledger", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Strictly tracks verified actual income, pending payouts, expenses, net profit, and transaction evidence. Zero fabricated figures.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile("Verified Income", "$${"%.2f".format(verifiedIncome)}", EmeraldVerified, Modifier.weight(1f))
                        MetricTile("Pending Payouts", "$${"%.2f".format(pendingIncome)}", AmberWarning, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile("Expenses", "$${"%.2f".format(expenses)}", CrimsonAlert, Modifier.weight(1f))
                        MetricTile("Net Profit", "$${"%.2f".format(netProfit)}", if (netProfit >= 0) EmeraldVerified else CrimsonAlert, Modifier.weight(1f))
                    }
                }
            }

            item {
                AetherPanelCard(borderColor = SovereignViolet) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Resource & Cost Autonomy", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                        OutlinedButton(onClick = onRefreshResources) { Text("Refresh") }
                    }
                    if (resourceSnapshot != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "CPU: ${resourceSnapshot.cpuCores} cores • Heap: ${"%.1f".format(resourceSnapshot.heapUsedMb)}/${"%.0f".format(resourceSnapshot.heapMaxMb)} MB • Free Disk: ${resourceSnapshot.storageFreeMb} MB",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "Network Rx/Tx: ${"%.2f".format(resourceSnapshot.networkRxMb)} / ${"%.2f".format(resourceSnapshot.networkTxMb)} MB • Tokens: ${resourceSnapshot.totalTokensUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "API Spend: $${"%.4f".format(resourceSnapshot.totalApiCostUsd)} / $${"%.2f".format(resourceSnapshot.monthlySpendLimitUsd)} limit" +
                                if (resourceSnapshot.spendLimitReached) " (PAID PROVIDERS PAUSED)" else " (WITHIN CAP)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (resourceSnapshot.spendLimitReached) CrimsonAlert else EmeraldVerified
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No financial transactions recorded yet.", style = MaterialTheme.typography.titleMedium)
                        Text("Tap + to log verified payout evidence, pending invoices, or API/domain expenses.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            items(entries, key = { it.id }) { entry ->
                AetherPanelCard(borderColor = statusColor(entry.entryType)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.sourcePlatform} • $${"%.2f".format(entry.amountUsd)}", style = MaterialTheme.typography.titleMedium)
                            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusPill(entry.entryType, statusColor(entry.entryType))
                    }
                    Text("Evidence Ref: ${entry.evidenceRef.ifBlank { "None" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }

    if (showAdd) {
        var entryType by remember { mutableStateOf("INCOME_VERIFIED") }
        var amount by remember { mutableStateOf("") }
        var source by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var evidence by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Record Ledger Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("INCOME_VERIFIED", "INCOME_PENDING", "EXPENSE").forEach { t ->
                            FilterChip(
                                selected = entryType == t,
                                onClick = { entryType = t },
                                label = { Text(t.replace("_", " ")) }
                            )
                        }
                    }
                    OutlinedTextField(amount, { amount = it }, label = { Text("Amount (USD)") })
                    OutlinedTextField(source, { source = it }, label = { Text("Platform / Vendor") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") })
                    OutlinedTextField(evidence, { evidence = it }, label = { Text("Invoice / Receipt Reference") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0 && source.isNotBlank()) {
                        onRecordEntry(entryType, amt, source, desc, evidence)
                        showAdd = false
                    }
                }) { Text("Save Entry") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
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
    onRunBenchmark: (AgentEntity) -> Unit
) {
    val completed = tasks.count { it.status == "COMPLETED" }.toFloat()
    val failed = tasks.count { it.status == "FAILED" }.toFloat()
    val pending = tasks.count { it.status in setOf("QUEUED", "RUNNING", "RECOVERING", "AWAITING_APPROVAL") }.toFloat()
    val totalRequests = apiSlots.sumOf { it.requestsCount }
    val verifiedIncome = financeEntries.filter { it.entryType == "INCOME_VERIFIED" }.sumOf { it.amountUsd }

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
                    MetricTile("API Calls Logged", "$totalRequests", ElectricCyan, Modifier.weight(1f))
                    MetricTile("Trace Spans", "${traceSpans.size}", SovereignViolet, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Benchmarks", "${benchmarks.size}", EmeraldVerified, Modifier.weight(1f))
                    MetricTile("Verified Revenue", "$${"%.2f".format(verifiedIncome)}", EmeraldVerified, Modifier.weight(1f))
                }
            }
        }

        item {
            AetherPanelCard {
                Text("Task Pipeline Distribution", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val maxVal = maxOf(1f, completed, failed, pending)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val bars = listOf(
                        Triple("Done", completed, EmeraldVerified),
                        Triple("Open", pending, ElectricCyan),
                        Triple("Failed", failed, CrimsonAlert)
                    )
                    val slotW = size.width / bars.size
                    bars.forEachIndexed { idx, (_, value, color) ->
                        val barH = (value / maxVal) * (size.height * 0.8f)
                        val barW = slotW * 0.48f
                        val x = idx * slotW + (slotW - barW) / 2f
                        drawRect(
                            color = color,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH.coerceAtLeast(4.dp.toPx()))
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Text("Completed: ${completed.toInt()}", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                    Text("Open/Gated: ${pending.toInt()}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text("Failed: ${failed.toInt()}", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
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
