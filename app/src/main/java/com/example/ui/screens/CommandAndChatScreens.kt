package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AgentEntity
import com.example.data.local.ApiSlotEntity
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.CycleRunEntity
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.PlatformEntity
import com.example.data.local.SandboxProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.network.CloudStatusResponse
import com.example.paperclip.PaperclipOverview
import com.example.paperclip.PaperclipStatusDto
import com.example.paperclip.PaperclipWorkflowType
import com.example.quality.AcceptanceStatus
import com.example.ui.AetherUiTransientState
import com.example.ui.components.AetherPanelCard
import com.example.ui.components.AnimatedAiBrainCanvas
import com.example.ui.components.MarkdownUrduText
import com.example.ui.components.MetricTile
import com.example.ui.components.ProviderStatusBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.navigation.AetherDestination
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun CeoCommandCenterScreen(
    agents: List<AgentEntity>,
    tasks: List<TaskEntity>,
    financeEntries: List<FinanceEntryEntity>,
    platforms: List<PlatformEntity>,
    approvals: List<ApprovalRequestEntity>,
    auditLogs: List<AuditLogEntity>,
    apiSlots: List<ApiSlotEntity>,
    cycleRuns: List<CycleRunEntity>,
    emergencyStopActive: Boolean,
    cloudStatus: CloudStatusResponse,
    paperclipOverview: PaperclipOverview,
    paperclipStatus: PaperclipStatusDto,
    transient: AetherUiTransientState,
    initialDirective: String,
    onRunConsultation: (String) -> Unit,
    onRun15StepCycle: (String) -> Unit,
    onRunAcceptanceSuite: () -> Unit,
    onSyncPaperclip: () -> Unit,
    onRunPaperclipIssue: (String, String, String, PaperclipWorkflowType, Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onResumeEmergencyStop: () -> Unit,
    onDismissBanner: () -> Unit = {},
    onNavigate: (AetherDestination) -> Unit,
    ceoDecisions: List<com.example.data.local.CeoDecisionEntity> = emptyList(),
    healingIncidents: List<com.example.data.local.HealingIncidentEntity> = emptyList(),
    language: com.example.data.preferences.CeoLanguage = com.example.data.preferences.CeoLanguage.URDU,
    onRunTenStageCycle: (String) -> Unit = {},
    sandboxProjects: List<SandboxProjectEntity> = emptyList(),
    autonomousModeEnabled: Boolean = false,
    lastSuccessfulRunAt: Long = 0L,
    monthlySpendLimitUsd: Double = 0.0,
    onToggleAutonomousMode: (Boolean) -> Unit = {},
    onPauseOperations: () -> Unit = {},
    onResumeOperations: () -> Unit = {}
) {
    var objectiveInput by remember(initialDirective) { mutableStateOf(initialDirective) }
    val timeFormatter = remember { java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.US) }

    val activeAgents = agents.count { it.status == "ACTIVE" }
    val runningTasks = tasks.count { it.status == "RUNNING" || it.status == "QUEUED" || it.status == "RECOVERING" }
    val completedTasks = tasks.count { it.status == "COMPLETED" }
    val failedTasks = tasks.count { it.status == "FAILED" }
    val nextScheduledTask = tasks
        .filter { it.status in setOf("QUEUED", "RECOVERING") && !it.requiresApproval }
        .minByOrNull { it.priority }
    val currentApiSpendUsd = apiSlots.sumOf { it.estimatedCostUsd }
    val securityBlockedCount = auditLogs.count { it.policyResult == "BLOCKED" }
    // Earnings audit: Compute strictly from genuine recorded, approved transactions
    // with non-blank evidence so unverified/demo rows show $0.00.
    val verifiedEarnings = financeEntries
        .filter {
            it.entryType == "INCOME_VERIFIED" &&
                it.isApproved &&
                it.evidenceRef.isNotBlank() &&
                !it.id.startsWith("acc_inc_") &&
                !it.description.contains("Acceptance verified test income", ignoreCase = true)
        }
        .sumOf { it.amountUsd }
    val pendingPayments = financeEntries
        .filter {
            it.entryType == "INCOME_PENDING" &&
                !it.id.startsWith("acc_inc_")
        }
        .sumOf { it.amountUsd }
    val pendingApprovals = approvals.count { it.status == "PENDING" }
    val liveExternalProviders = apiSlots.count { it.isEnabled && it.lastTestStatus == "ONLINE" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!transient.bannerMessage.isNullOrBlank()) {
            item(key = "ceo_status_banner") {
                AetherPanelCard(borderColor = ElectricCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Command status",
                            tint = ElectricCyan
                        )
                        Text(
                            text = transient.bannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.testTag("dismiss_ceo_banner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss notification",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = if (emergencyStopActive) CrimsonAlert else ElectricCyan) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(MaterialTheme.shapes.small)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_neural_core),
                        contentDescription = "Aether AI Neural Core Visualization",
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.32f),
                        contentScale = ContentScale.Crop
                    )
                    AnimatedAiBrainCanvas(
                        isThinking = transient.isBusy && !emergencyStopActive,
                        activeCount = activeAgents,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AETHER CEO COMMAND",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Central Brain • Multi-Agent Verification & Governance",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        text = when {
                            emergencyStopActive -> "E-STOP ACTIVE"
                            cloudStatus.reachable -> "CLOUD LIVE"
                            else -> "LOCAL MODE"
                        },
                        color = when {
                            emergencyStopActive -> CrimsonAlert
                            cloudStatus.reachable -> EmeraldVerified
                            else -> AmberWarning
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (emergencyStopActive) {
                        Button(
                            onClick = onResumeEmergencyStop,
                            modifier = Modifier.fillMaxWidth().testTag("resume_estop_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = ObsidianBlack)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Resume Operations", maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        Button(
                            onClick = onEmergencyStop,
                            modifier = Modifier.fillMaxWidth().testTag("emergency_stop_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Emergency Stop", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onNavigate(AetherDestination.SECURITY_CENTER) },
                        modifier = Modifier.fillMaxWidth().testTag("open_security_gate_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Approvals ($pendingApprovals)", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = if (autonomousModeEnabled && !emergencyStopActive) EmeraldVerified else SovereignViolet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Autonomous Control Panel", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text(
                            text = if (autonomousModeEnabled && !emergencyStopActive) "Mode: ON (WorkManager recovery active)" else "Mode: OFF (Manual/Supervised)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autonomousModeEnabled && !emergencyStopActive) EmeraldVerified else TextSecondary
                        )
                    }
                    Switch(
                        checked = autonomousModeEnabled && !emergencyStopActive,
                        onCheckedChange = onToggleAutonomousMode,
                        modifier = Modifier.testTag("autonomous_mode_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onPauseOperations,
                        enabled = !emergencyStopActive,
                        modifier = Modifier.weight(1f).testTag("pause_operations_button")
                    ) { Text("Pause", maxLines = 1, softWrap = false) }
                    Button(
                        onClick = onResumeOperations,
                        modifier = Modifier.weight(1f).testTag("resume_operations_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = ObsidianBlack)
                    ) { Text("Resume", maxLines = 1, softWrap = false) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Last Run: ${if (lastSuccessfulRunAt > 0L) timeFormatter.format(java.util.Date(lastSuccessfulRunAt)) else "None yet"} • Next Task: ${nextScheduledTask?.title?.take(38) ?: "Queue idle"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "Budget Cap: $${"%.2f".format(monthlySpendLimitUsd)} USD | API Spend: $${"%.4f".format(currentApiSpendUsd)} USD | Security Incidents: $securityBlockedCount blocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (currentApiSpendUsd > monthlySpendLimitUsd && monthlySpendLimitUsd > 0.0) CrimsonAlert else TextSecondary
                )
                Text(
                    text = "Daily/Weekly Objective: ${initialDirective.ifBlank { "No objective set" }.take(60)} ($completedTasks done / $runningTasks open)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                if (sandboxProjects.isNotEmpty()) {
                    Text(
                        text = "Active Projects (${sandboxProjects.size}): ${sandboxProjects.take(2).joinToString { "${it.name}[${it.status}]" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SovereignViolet
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Android Background Notice: WorkManager handles in-app crash/network recovery while the OS permits; true 24/7 execution requires an external cloud scheduler (GitHub Actions / Cloudflare / Supabase).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
            }
        }

        if (liveExternalProviders == 0) {
            item {
                ProviderStatusBanner(noticeText = stringResource(R.string.provider_hub_notice))
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("ACTIVE AGENTS", "$activeAgents / ${agents.size}", ElectricCyan, Modifier.weight(1f))
                    MetricTile("RUNNING", "$runningTasks", SovereignViolet, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("COMPLETED", "$completedTasks", EmeraldVerified, Modifier.weight(1f))
                    MetricTile("FAILED", "$failedTasks", if (failedTasks > 0) CrimsonAlert else TextSecondary, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("EARNINGS", "$${"%.2f".format(verifiedEarnings)}", EmeraldVerified, Modifier.weight(1f))
                    MetricTile("PAYOUTS", "$${"%.2f".format(pendingPayments)}", AmberWarning, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("OPPORTUNITIES", "${platforms.size} tracked", ElectricCyan, Modifier.weight(1f))
                    MetricTile("APPROVALS", "$pendingApprovals pending", if (pendingApprovals > 0) AmberWarning else EmeraldVerified, Modifier.weight(1f))
                }
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = SovereignViolet)
                    Spacer(Modifier.width(8.dp))
                    Text("CEO Strategy & 15-Step Operating Cycle", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Launch multi-department consultation or execute the full 15-step verified autonomous business operating cycle.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = objectiveInput,
                    onValueChange = { objectiveInput = it },
                    label = { Text("Business Objective") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ceo_objective_input"),
                    minLines = 2
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onRunConsultation(objectiveInput) },
                        enabled = !transient.isBusy && objectiveInput.isNotBlank() && !emergencyStopActive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("run_ceo_consultation_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBlack)
                    ) {
                        if (transient.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Bolt, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Consult")
                        }
                    }
                    OutlinedButton(
                        onClick = { onRun15StepCycle(objectiveInput) },
                        enabled = !transient.isBusy && objectiveInput.isNotBlank() && !emergencyStopActive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("run_15_step_cycle_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("15-Step Cycle")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onRunTenStageCycle(objectiveInput) },
                    enabled = !transient.isBusy && objectiveInput.isNotBlank() && !emergencyStopActive,
                    modifier = Modifier.fillMaxWidth().testTag("run_10_stage_cycle_button")
                ) {
                    Icon(Icons.Filled.Psychology, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Run 10-Stage Epistemic Decision Cycle (${language.name})")
                }
            }
        }

        if (ceoDecisions.isNotEmpty()) {
            item {
                AetherPanelCard(borderColor = SovereignViolet) {
                    Text(
                        text = "CEO 10-Stage Epistemic Decisions (${ceoDecisions.take(10).size} recent)",
                        style = MaterialTheme.typography.titleMedium,
                        color = SovereignViolet
                    )
                    Spacer(Modifier.height(6.dp))
                    ceoDecisions.take(5).forEach { dec ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${dec.stage} • ${dec.outcome}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Text(dec.reasoning, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
                                if (dec.lessonLearned.isNotBlank()) {
                                    Text("Lesson: ${dec.lessonLearned}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                                }
                            }
                            StatusPill(dec.epistemicTag, statusColor(dec.epistemicTag))
                        }
                    }
                }
            }
        }

        item {
            val unresolved = healingIncidents.count { it.status == "ESCALATED_FAILED" || it.status == "DETECTED" }
            val recovered = healingIncidents.count { it.status == "VERIFIED_RECOVERED" }
            AetherPanelCard(borderColor = if (unresolved > 0) AmberWarning else EmeraldVerified) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Self-Healing, Upgrades & GitHub CI/CD", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text(
                            text = "Healing: $recovered verified recovered, $unresolved unresolved • Signed SHA-1 lock verified in Security & Upgrades",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(onClick = { onNavigate(AetherDestination.SECURITY_CENTER) }) {
                        Text("Inspect")
                    }
                }
            }
        }

        item {
            val comp = paperclipOverview.company
            val spentUsd = comp.spentMonthlyCents / 100.0
            val capUsd = comp.budgetMonthlyCents / 100.0
            AetherPanelCard(borderColor = ElectricCyan) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Paperclip Orchestration Engine", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text(
                            text = "${comp.name} (${comp.issuePrefix}) • Org Agents: ${paperclipOverview.agents.size} • Goals: ${paperclipOverview.goals.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        text = if (paperclipOverview.cloudConnected) "CLOUD SYNCED" else "LOCAL MIRROR",
                        color = if (paperclipOverview.cloudConnected) EmeraldVerified else AmberWarning
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Hard Monthly Budget: $${"%.2f".format(spentUsd)} / $${"%.2f".format(capUsd)} (${comp.spentMonthlyCents}/${comp.budgetMonthlyCents}c) • Issues: ${paperclipOverview.issues.size} • Heartbeats: ${paperclipOverview.heartbeats.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (comp.spentMonthlyCents >= comp.budgetMonthlyCents) CrimsonAlert else TextSecondary
                )
                Text(
                    text = paperclipStatus.summaryMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                if (paperclipOverview.heartbeats.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    paperclipOverview.heartbeats.take(3).forEach { hb ->
                        Text(
                            text = "• [${hb.status}] ${hb.agentId} (${hb.costCents}c): ${hb.summary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVerified
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onRunPaperclipIssue(
                                "Verify Pakistan-Eligible Earning Opportunities",
                                objectiveInput.ifBlank { "Research Upwork, GitHub Sponsors, and Gumroad payout fees and Terms of Service." },
                                "RESEARCH",
                                PaperclipWorkflowType.EARNING_RESEARCH,
                                false
                            )
                        },
                        enabled = !transient.isBusy && !emergencyStopActive,
                        modifier = Modifier.weight(1f).testTag("run_paperclip_issue_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) {
                        Text("Run Issue Heartbeat")
                    }
                    OutlinedButton(
                        onClick = onSyncPaperclip,
                        enabled = !transient.isBusy,
                        modifier = Modifier.testTag("sync_paperclip_button")
                    ) {
                        Text("Sync")
                    }
                }
            }
        }

        if (cycleRuns.isNotEmpty()) {
            item {
                AetherPanelCard(borderColor = ElectricCyan) {
                    Text("15-Step Autonomous Operating Cycle (${cycleRuns.count { it.status == "COMPLETED" }}/15 completed)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(Modifier.height(8.dp))
                    cycleRuns.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${step.stepNumber}. ${step.stepName}", style = MaterialTheme.typography.labelMedium)
                                Text(step.evidence, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            StatusPill(step.status, statusColor(step.status))
                        }
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = EmeraldVerified) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldVerified)
                        Spacer(Modifier.width(8.dp))
                        Text("14-Test Final Autonomy Acceptance Suite", style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        onClick = onRunAcceptanceSuite,
                        enabled = !transient.isBusy,
                        modifier = Modifier.testTag("run_acceptance_suite_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) {
                        Text("Run 14 Tests")
                    }
                }
                Spacer(Modifier.height(6.dp))
                val report = transient.acceptanceReport
                if (report == null) {
                    Text(
                        text = "Runs real verification checks across research, A2A delegation, sandbox bug detection, prompt firewall, encrypted backup/restore, cloud worker reachability, and emergency stop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    Text(
                        text = "Result: ${report.passedCount} PASS • ${report.failedCount} FAIL • ${report.notConfiguredCount} NOT CONFIGURED",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (report.failedCount == 0) EmeraldVerified else AmberWarning
                    )
                    Spacer(Modifier.height(8.dp))
                    report.results.forEach { tc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tc.name, style = MaterialTheme.typography.labelMedium)
                                Text(tc.evidence, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                if (tc.limitationOrRequiredConfig != "None") {
                                    Text("Note: ${tc.limitationOrRequiredConfig}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                                }
                            }
                            StatusPill(
                                tc.status.name,
                                when (tc.status) {
                                    AcceptanceStatus.PASS -> EmeraldVerified
                                    AcceptanceStatus.FAIL -> CrimsonAlert
                                    AcceptanceStatus.NOT_CONFIGURED -> AmberWarning
                                }
                            )
                        }
                    }
                }
            }
        }

        transient.lastConsultation?.let { session ->
            item {
                AetherPanelCard(borderColor = ElectricCyan) {
                    Text("Latest Consultation Report", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    MarkdownUrduText(text = session.ceoDecision, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    session.opinions.forEach { op ->
                        Text(
                            text = "${op.agentName} [${op.department}] • Conf ${(op.confidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = SovereignViolet
                        )
                        Text(op.summary.take(240), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(op.evidence, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        item {
            AetherPanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("System Health & Recent Activity", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        text = if (liveExternalProviders > 0) "$liveExternalProviders AI READY" else "CONFIG AI",
                        color = if (liveExternalProviders > 0) EmeraldVerified else AmberWarning
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (auditLogs.isEmpty()) {
                    Text(
                        text = "No agent activity recorded yet. Start a CEO consultation or run Research.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    auditLogs.take(5).forEach { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${log.actor} • ${log.action}", style = MaterialTheme.typography.labelMedium)
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            StatusPill(log.policyResult, statusColor(log.policyResult))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiChatScreen(
    messages: List<com.example.data.local.ChatMessageEntity>,
    isBusy: Boolean,
    hasLiveExternalProvider: Boolean,
    onSendMessage: (String) -> Unit,
    language: com.example.data.preferences.CeoLanguage = com.example.data.preferences.CeoLanguage.URDU
) {
    var input by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasLiveExternalProvider) {
            ProviderStatusBanner(
                noticeText = stringResource(R.string.provider_hub_notice),
                modifier = Modifier.padding(12.dp)
            )
        }
        AetherPanelCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            borderColor = ElectricCyan
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AETHER AI • Universal Assistant", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                StatusPill(if (hasLiveExternalProvider) "AI Connected" else "Local / setup", if (hasLiveExternalProvider) EmeraldVerified else AmberWarning)
            }
            Text(
                "Chat, research, agents aur task execution ek jagah. Roman Urdu, Urdu ya English mein command dein.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onSendMessage("GitHub aur Hugging Face par latest free AI agents aur open-source tools research karo.") },
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy
                ) { Text("Research", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(
                    onClick = { onSendMessage("Mere pending AETHER tasks ka status check karo aur safe tasks plan karo.") },
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy
                ) { Text("Tasks", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(
                    onClick = { onSendMessage("Pakistan ke liye verified free earning opportunities research karo.") },
                    modifier = Modifier.weight(1f),
                    enabled = !isBusy
                ) { Text("Opportunities", style = MaterialTheme.typography.labelSmall) }
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    AetherPanelCard(borderColor = ElectricCyan) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Direct CEO & Workforce Link", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            StatusPill(language.displayName, ElectricCyan)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "CEO defaults to natural Urdu (اردو) and automatically switches to Roman Urdu if you write in Roman Urdu. All responses enforce epistemic honesty.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.sender == "USER"
                AetherPanelCard(
                    borderColor = when {
                        msg.isNotice -> AmberWarning
                        isUser -> SovereignViolet
                        else -> ElectricCyan
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = msg.agentName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUser) SovereignViolet else ElectricCyan
                        )
                        Text(msg.modelUsed, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Spacer(Modifier.height(6.dp))
                    MarkdownUrduText(
                        text = msg.content,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = {
                    Text(
                        when (language) {
                            com.example.data.preferences.CeoLanguage.URDU -> "CEO کو حکم دیں (اردو / Roman Urdu)..."
                            com.example.data.preferences.CeoLanguage.ROMAN_URDU -> "AETHER CEO ko command dein..."
                            com.example.data.preferences.CeoLanguage.ENGLISH -> "Command AETHER CEO..."
                        }
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_prompt_input"),
                maxLines = 3
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        onSendMessage(input)
                        input = ""
                    }
                },
                enabled = !isBusy && input.isNotBlank(),
                modifier = Modifier.testTag("chat_send_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = ElectricCyan)
                }
            }
        }
    }
}
