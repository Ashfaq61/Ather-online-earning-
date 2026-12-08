package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AiProviderType
import com.example.data.local.AgentEntity
import com.example.data.local.AgentMessageEntity
import com.example.data.local.PlatformEntity
import com.example.data.local.ResearchCitationEntity
import com.example.data.local.TaskEntity
import com.example.data.network.CloudTaskDto
import com.example.paperclip.PaperclipAdapterType
import com.example.paperclip.PaperclipOverview
import com.example.protocol.McpToolDescriptor
import com.example.ui.components.AetherPanelCard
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
import java.util.UUID

@androidx.compose.foundation.layout.ExperimentalLayoutApi
@Composable
fun AiWorkforceScreen(
    agents: List<AgentEntity>,
    mcpTools: List<McpToolDescriptor>,
    agentMessages: List<AgentMessageEntity>,
    paperclipOverview: PaperclipOverview,
    onAssignAgentModel: (AgentEntity, String, String) -> Unit,
    onAssignPaperclipAdapter: (String, PaperclipAdapterType) -> Unit,
    onTriggerHeartbeat: (String) -> Unit,
    onSendA2aExchange: (AgentEntity, AgentEntity, String, String) -> Unit
) {
    var editingAgent by remember { mutableStateOf<AgentEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("AI Workforce, MCP Tools & A2A Supervision", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Each specialist operates with least-privilege permissions, credential isolation, and CEO-supervised A2A/MCP protocol logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (agents.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onSendA2aExchange(
                                agents.first(),
                                agents[1],
                                "ASSIST_REQUEST",
                                "Validate Pakistan payment fees and license compliance for top opportunity."
                            )
                        },
                        modifier = Modifier.testTag("send_a2a_supervision_button")
                    ) {
                        Text("Trigger Supervised A2A Exchange")
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("Authorized MCP Tool Registry (${mcpTools.size} endpoints)", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                Spacer(Modifier.height(6.dp))
                mcpTools.forEach { tool ->
                    Text("• ${tool.name} [${tool.requiredPermission}] — ${tool.description}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        items(agents, key = { it.id }) { agent ->
            val paperNode = paperclipOverview.agents.firstOrNull { it.id == agent.id }
            AetherPanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(agent.name, style = MaterialTheme.typography.titleMedium)
                        Text("${agent.department} • ${agent.roleTitle}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(paperNode?.status ?: agent.status, statusColor(paperNode?.status ?: agent.status))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Model: ${agent.modelProvider} / ${agent.modelId}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                if (paperNode != null) {
                    val reportsToLabel = if (paperNode.reportsToId == null) "Root CEO (Board Gated)" else "Reports to: AETHER CEO"
                    Text(
                        text = "Paperclip Adapter: ${paperNode.adapterType} • $reportsToLabel • Budget: ${paperNode.spentMonthlyCents}/${paperNode.budgetMonthlyCents}c",
                        style = MaterialTheme.typography.labelSmall,
                        color = SovereignViolet
                    )
                }
                Text(
                    text = "Permissions: ${agent.permissionsCsv.ifBlank { "NONE" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Done: ${agent.tasksCompleted} • Fail: ${agent.tasksFailed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onTriggerHeartbeat(agent.id) },
                            modifier = Modifier.testTag("heartbeat_${agent.id}")
                        ) {
                            Text("Heartbeat")
                        }
                        OutlinedButton(
                            onClick = { editingAgent = agent },
                            modifier = Modifier.testTag("assign_model_${agent.id}")
                        ) {
                            Text("Assign")
                        }
                    }
                }
            }
        }

        item {
            Text("CEO A2A / MCP Communication Log (${agentMessages.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }
        if (agentMessages.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No A2A or MCP traffic recorded yet. Run a consultation or trigger an A2A exchange.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
        items(agentMessages.take(25), key = { it.id }) { msg ->
            AetherPanelCard(borderColor = if (msg.allowed) ElectricCyan else CrimsonAlert) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${msg.fromAgent} -> ${msg.toAgent}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    StatusPill("${msg.protocol}:${if (msg.allowed) "OK" else "DENIED"}", if (msg.allowed) EmeraldVerified else CrimsonAlert)
                }
                Spacer(Modifier.height(4.dp))
                Text("[${msg.messageType}] ${msg.payload}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }

    editingAgent?.let { agent ->
        val existingNode = paperclipOverview.agents.firstOrNull { it.id == agent.id }
        var selectedProvider by remember(agent) { mutableStateOf(agent.modelProvider) }
        var modelId by remember(agent) { mutableStateOf(agent.modelId) }
        var selectedAdapter by remember(agent) {
            mutableStateOf(
                existingNode?.let { runCatching { PaperclipAdapterType.valueOf(it.adapterType) }.getOrNull() }
                    ?: PaperclipAdapterType.OPENROUTER_WORKER
            )
        }
        AlertDialog(
            onDismissRequest = { editingAgent = null },
            title = { Text("Assign Model & Paperclip Runtime • ${agent.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Provider", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    @Suppress("DEPRECATION")
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AiProviderType.entries.forEach { provider ->
                            FilterChip(
                                selected = selectedProvider == provider.name,
                                onClick = {
                                    selectedProvider = provider.name
                                    modelId = provider.defaultModel
                                },
                                label = { Text(provider.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = modelId,
                        onValueChange = { modelId = it },
                        label = { Text("Model ID") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Paperclip Adapter Runtime", style = MaterialTheme.typography.labelSmall, color = SovereignViolet)
                    listOf(
                        PaperclipAdapterType.OPENROUTER_WORKER,
                        PaperclipAdapterType.GROQ_WORKER,
                        PaperclipAdapterType.HF_WORKER,
                        PaperclipAdapterType.OLLAMA_LOCAL,
                        PaperclipAdapterType.PLAYWRIGHT_BROWSER,
                        PaperclipAdapterType.CLAUDE_CODE_CLI
                    ).forEach { adapter ->
                        FilterChip(
                            selected = selectedAdapter == adapter,
                            onClick = { selectedAdapter = adapter },
                            label = { Text(adapter.displayName) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAssignAgentModel(agent, selectedProvider, modelId)
                    onAssignPaperclipAdapter(agent.id, selectedAdapter)
                    editingAgent = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingAgent = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun EarningPlatformsScreen(
    platforms: List<PlatformEntity>,
    citations: List<ResearchCitationEntity>,
    pakistanFocus: Boolean,
    onSavePlatform: (PlatformEntity) -> Unit,
    onVerifyPlatformUrl: (PlatformEntity) -> Unit = {},
    marketOpportunities: List<com.example.data.local.MarketOpportunityEntity> = emptyList(),
    onRunMarketResearchSweep: () -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var filterPakistanOnly by remember(pakistanFocus) { mutableStateOf(pakistanFocus) }

    val displayed = if (filterPakistanOnly) platforms.filter { it.acceptsPakistan } else platforms

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_platform_fab"),
                containerColor = ElectricCyan,
                contentColor = ObsidianBlack
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add platform")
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
                AetherPanelCard(borderColor = ElectricCyan) {
                    Text("Multi-Platform Earning & Citation Engine", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tracks eligibility, payment corridors, fees, ToS, verified facts vs assumptions, and source citations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = filterPakistanOnly,
                            onClick = { filterPakistanOnly = !filterPakistanOnly },
                            label = { Text("Pakistan-Eligible Only") }
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill("${displayed.size} platforms", ElectricCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onRunMarketResearchSweep,
                        modifier = Modifier.fillMaxWidth().testTag("run_market_research_sweep_btn")
                    ) {
                        Text("Run Multi-Domain Market Research (${marketOpportunities.size} opportunities)")
                    }
                }
            }
            items(displayed, key = { it.id }) { plat ->
                AetherPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plat.name, style = MaterialTheme.typography.titleMedium)
                            Text("${plat.category} • ${plat.officialUrl}", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                        }
                        StatusPill(plat.verificationStatus, statusColor(plat.verificationStatus))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Pakistan Eligible: ${if (plat.acceptsPakistan) "Yes" else "No / Restricted"} • Competition: ${plat.competitionLevel}", style = MaterialTheme.typography.labelSmall, color = if (plat.acceptsPakistan) EmeraldVerified else AmberWarning)
                    Spacer(Modifier.height(4.dp))
                    Text("Payouts: ${plat.paymentMethods}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Fees: ${plat.feesDescription}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Potential: ${plat.earningPotentialNote}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Text("Automation Policy: ${plat.automationPolicy}", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onVerifyPlatformUrl(plat) }) { Text("Probe URL") }
                        OutlinedButton(onClick = {
                            onSavePlatform(plat.copy(verificationStatus = "VERIFIED_ELIGIBLE"))
                        }) { Text("Mark Verified") }
                        OutlinedButton(onClick = {
                            onSavePlatform(plat.copy(verificationStatus = "RESTRICTED"))
                        }) { Text("Restricted") }
                    }
                }
            }

            item {
                Text("Verified Knowledge & Citations (${citations.size})", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
            }
            if (citations.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No live research citations logged yet. Run GitHub/HF search in AI Tool Factory.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            items(citations.take(20), key = { it.id }) { cit ->
                AetherPanelCard(borderColor = SovereignViolet) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cit.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        StatusPill(if (cit.isVerifiedFact) "VERIFIED FACT" else "ASSUMPTION", if (cit.isVerifiedFact) EmeraldVerified else AmberWarning)
                    }
                    Text("${cit.sourceUrl} • License: ${cit.licenseName}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(cit.evidenceNote, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (cit.outdatedDepsNote.isNotBlank()) {
                        Text("Freshness: ${cit.outdatedDepsNote}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            if (marketOpportunities.isNotEmpty()) {
                item {
                    Text("15-Domain Market Research Opportunities (${marketOpportunities.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                }
                items(marketOpportunities.take(20), key = { it.id }) { opp ->
                    AetherPanelCard(borderColor = statusColor(opp.epistemicTag)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${opp.domain} • ${opp.platformName}", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                                Text(opp.officialUrl, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusPill(opp.epistemicTag, statusColor(opp.epistemicTag))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Demand: ${opp.demandSignal}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("Customers: ${opp.targetCustomers} | Competitors: ${opp.competitors}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Pricing/Fees: ${opp.pricingAndFees}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("Pakistan & Payouts: ${opp.pakistanEligibility} • ${opp.payoutRails}", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                        Text("Skills: ${opp.requiredSkillsTools} | Est Cost: ${opp.estimatedDevCostUsd}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Risks/Scam Check: ${opp.risksAndScamWarnings}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                        Text("Next Action: ${opp.nextAction}", style = MaterialTheme.typography.bodySmall, color = SovereignViolet)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        var category by remember { mutableStateOf("Freelancing Marketplace") }
        var payouts by remember { mutableStateOf("Payoneer / Bank Wire") }
        var fees by remember { mutableStateOf("Verify platform fee") }
        var acceptsPk by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Earning Platform") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Platform Name") })
                    OutlinedTextField(url, { url = it }, label = { Text("Official URL") })
                    OutlinedTextField(category, { category = it }, label = { Text("Category") })
                    OutlinedTextField(payouts, { payouts = it }, label = { Text("Payment Methods") })
                    OutlinedTextField(fees, { fees = it }, label = { Text("Fee Schedule") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = acceptsPk, onCheckedChange = { acceptsPk = it })
                        Text("Accepts Pakistan users")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSavePlatform(
                            PlatformEntity(
                                id = "plat_${UUID.randomUUID().toString().take(8)}",
                                name = name.trim(),
                                officialUrl = url.trim(),
                                category = category.trim(),
                                acceptsPakistan = acceptsPk,
                                registrationRequirements = "Verify KYC & tax requirements",
                                paymentMethods = payouts.trim(),
                                feesDescription = fees.trim(),
                                taskAvailability = "User-added — verify live availability",
                                earningPotentialNote = "Unverified — no fabricated estimate",
                                competitionLevel = "Unknown",
                                automationPolicy = "Respect ToS & rate limits",
                                termsSummary = "Pending compliance review",
                                verificationStatus = "UNVERIFIED"
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save Platform") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AutonomousTasksScreen(
    tasks: List<TaskEntity>,
    isBusy: Boolean,
    cloudTasks: List<CloudTaskDto>,
    cloudTasksLoading: Boolean,
    cloudTasksError: String?,
    onRefreshCloudTasks: () -> Unit,
    onExecuteTask: (TaskEntity) -> Unit,
    onRecoverTask: (TaskEntity) -> Unit,
    onCreateTask: (String, String, String, Boolean) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshCloudTasks() }

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_task_fab"),
                containerColor = SovereignViolet
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Queue task")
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
                AetherPanelCard(borderColor = SovereignViolet) {
                    Text("Autonomous Task Queue & Recovery", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tasks never complete without verification evidence. Gated actions halt until human approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            item {
                AetherPanelCard(borderColor = ElectricCyan) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Railway Cloud Tasks", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        OutlinedButton(onClick = onRefreshCloudTasks, enabled = !cloudTasksLoading, modifier = Modifier.testTag("refresh_cloud_tasks")) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (cloudTasksLoading) "Loading…" else "Refresh")
                        }
                    }
                    Text("Tasks submitted to the Railway backend and their live server status.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (cloudTasksError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("Cloud task error: $cloudTasksError", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                    }
                    if (cloudTasks.isEmpty() && !cloudTasksLoading && cloudTasksError == null) {
                        Spacer(Modifier.height(6.dp))
                        Text("No cloud tasks returned. Configure the backend URL and Cloud Admin Token, then refresh.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    cloudTasks.forEach { cloudTask ->
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cloudTask.title, style = MaterialTheme.typography.titleSmall)
                                Text("${cloudTask.department} • P${cloudTask.priority}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusPill(cloudTask.status, statusColor(cloudTask.status))
                        }
                        Text(cloudTask.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        if (cloudTask.verificationEvidence.isNotBlank()) Text("Result: ${cloudTask.verificationEvidence}", style = MaterialTheme.typography.bodySmall, color = EmeraldVerified)
                        if (cloudTask.errorMessage.isNotBlank()) Text("Diagnostic: ${cloudTask.errorMessage}", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                        Text("ID: ${cloudTask.id}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
            if (tasks.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("Queue is empty", style = MaterialTheme.typography.titleMedium)
                        Text("Run a CEO Consultation or tap + to assign a verifiable task.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            items(tasks, key = { it.id }) { task ->
                AetherPanelCard(borderColor = statusColor(task.status)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.titleMedium)
                            Text("Dept: ${task.department} • Priority P${task.priority}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        StatusPill(task.status, statusColor(task.status))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(task.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (task.verificationEvidence.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Evidence: ${task.verificationEvidence}", style = MaterialTheme.typography.bodySmall, color = EmeraldVerified)
                    }
                    if (task.errorMessage.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Diagnostic: ${task.errorMessage}", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (task.status in setOf("QUEUED", "RECOVERING", "PAUSED")) {
                            Button(
                                onClick = { onExecuteTask(task) },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("run_task_${task.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Run & Verify")
                            }
                        }
                        if (task.status == "FAILED") {
                            OutlinedButton(
                                onClick = { onRecoverTask(task) },
                                modifier = Modifier.testTag("recover_task_${task.id}")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Queue Recovery")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var dept by remember { mutableStateOf("RESEARCH") }
        var gated by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Autonomous Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Task Title") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Instructions") }, minLines = 2)
                    OutlinedTextField(
                        value = dept,
                        onValueChange = { dept = it.uppercase() },
                        label = { Text("Dept (RESEARCH/EARNING_RESEARCH/ENGINEERING/AI_DEVELOPMENT/WEB_AUTOMATION/DIGITAL_PRODUCTS/QA/SECURITY/FINANCE/MARKETING)") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = gated, onCheckedChange = { gated = it })
                        Text("Require Human Approval Gate")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateTask(title, desc, dept, gated)
                    showCreate = false
                }) { Text("Queue Task") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
