package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AiProviderType
import com.example.data.local.ClientLeadEntity
import com.example.data.local.DigitalProductEntity
import com.example.data.local.SandboxProjectEntity
import com.example.data.local.SupportTicketEntity
import com.example.data.local.ToolRegistryEntity
import com.example.data.local.ToolVersionHistoryEntity
import com.example.automation.browser.MarketplaceBrowserPolicy
import com.example.data.network.DiscoveredRepository
import com.example.ui.AetherUiTransientState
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
fun AiToolFactoryScreen(
    tools: List<ToolRegistryEntity>,
    sandboxProjects: List<SandboxProjectEntity>,
    transient: AetherUiTransientState,
    toolVersionHistory: List<ToolVersionHistoryEntity> = emptyList(),
    onSearchOpenSource: (String, Boolean, Boolean) -> Unit,
    onRegisterTool: (DiscoveredRepository) -> Unit,
    onCreateAgent: (String, String, String, String, String, List<String>) -> Unit,
    onCreateSandboxModule: (String, String, Boolean) -> Unit,
    onRollbackSandbox: (SandboxProjectEntity) -> Unit,
    onRegisterToolViaPr: (
        id: String?,
        name: String,
        category: String,
        version: String,
        sourceUrl: String,
        licenseName: String,
        permissions: List<String>,
        dependencies: List<String>,
        securityReviewNote: String,
        prUrlOrBranch: String,
        ciSandboxRunId: Long,
        testsPassedInCi: Boolean,
        description: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onRecordToolHealth: (String, Boolean, String) -> Unit = { _, _, _ -> },
    onDeleteTool: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("browser use agent") }
    var searchGh by remember { mutableStateOf(true) }
    var searchHf by remember { mutableStateOf(true) }
    var showAgentBuilder by remember { mutableStateOf(false) }
    var showSandboxDialog by remember { mutableStateOf(false) }
    var showPrToolDialog by remember { mutableStateOf(false) }
    var draftToolId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf("AUTOMATION") }
    var draftVersion by remember { mutableStateOf("1.0.0") }
    var draftSourceUrl by remember { mutableStateOf("") }
    var draftLicense by remember { mutableStateOf("MIT") }
    var draftPerms by remember { mutableStateOf("NETWORK_READ, PARSE_HTML") }
    var draftDeps by remember { mutableStateOf("") }
    var draftDesc by remember { mutableStateOf("") }
    var viewHistoryToolId by remember { mutableStateOf<String?>(null) }
    val dateFmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Text("AI Tool Factory & Isolated Dev Sandbox", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Live GitHub & Hugging Face research with license/compatibility checks, isolated sandbox branches, static/security scans, and rollback snapshots.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search GitHub & Hugging Face") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("research_query_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = searchGh, onClick = { searchGh = !searchGh }, label = { Text("GitHub") })
                    FilterChip(selected = searchHf, onClick = { searchHf = !searchHf }, label = { Text("Hugging Face") })
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onSearchOpenSource(searchQuery, searchGh, searchHf) },
                        enabled = !transient.isResearchLoading && searchQuery.isNotBlank(),
                        modifier = Modifier.testTag("search_opensource_button")
                    ) {
                        if (transient.isResearchLoading) {
                            CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Research")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { showAgentBuilder = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_agent_factory_button")
                    ) {
                        Text("Create Agent")
                    }
                    Button(
                        onClick = { showSandboxDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_sandbox_builder_button")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Sandbox Build")
                    }
                }
            }
        }

        if (sandboxProjects.isNotEmpty()) {
            item {
                Text("Isolated Sandbox Branches (${sandboxProjects.size})", style = MaterialTheme.typography.titleMedium, color = EmeraldVerified)
            }
            items(sandboxProjects, key = { it.id }) { proj ->
                AetherPanelCard(borderColor = statusColor(proj.status)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.name, style = MaterialTheme.typography.titleSmall)
                            Text("Branch: ${proj.branchName}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        StatusPill(proj.status, statusColor(proj.status))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Tests: ${proj.testResult}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Static: ${proj.staticCheckResult} • Sec: ${proj.vulnerabilityCheck}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Spacer(Modifier.height(8.dp))
                    if (proj.status != "ROLLED_BACK") {
                        OutlinedButton(onClick = { onRollbackSandbox(proj) }) {
                            Text("Rollback Snapshot")
                        }
                    }
                }
            }
        }

        transient.researchError?.let { err ->
            item {
                AetherPanelCard(borderColor = CrimsonAlert) {
                    Text("Research Error", style = MaterialTheme.typography.titleSmall, color = CrimsonAlert)
                    Text(err, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        if (transient.discoveredRepos.isNotEmpty()) {
            item {
                Text("Live Open-Source Results (${transient.discoveredRepos.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            }
            items(transient.discoveredRepos, key = { it.id }) { repo ->
                AetherPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.fullName, style = MaterialTheme.typography.titleSmall)
                            Text("${repo.source} • ${repo.languageOrTask} • Updated ${repo.updatedAt}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        StatusPill(repo.licenseName, ElectricCyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(repo.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text("Audit: ${repo.compatibilityAssessment}", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                draftToolId = "tool_${repo.id}"
                                draftName = repo.fullName
                                draftCategory = repo.source
                                draftVersion = repo.updatedAt.ifBlank { "1.0.0" }
                                draftSourceUrl = repo.url
                                draftLicense = repo.licenseName
                                draftPerms = "NETWORK_READ"
                                draftDeps = ""
                                draftDesc = repo.description
                                showPrToolDialog = true
                            },
                            modifier = Modifier.testTag("repo_register_pr_${repo.id}")
                        ) {
                            Text("Register via PR & CI")
                        }
                        OutlinedButton(
                            onClick = { onRegisterTool(repo) },
                            modifier = Modifier.testTag("repo_direct_blocked_${repo.id}")
                        ) {
                            Text("Verify Policy Block")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Registered AI Tools (${tools.size})", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                Button(
                    onClick = {
                        draftToolId = null
                        draftName = ""
                        draftCategory = "AUTOMATION"
                        draftVersion = "1.0.0"
                        draftSourceUrl = ""
                        draftLicense = "MIT"
                        draftPerms = "NETWORK_READ"
                        draftDeps = ""
                        draftDesc = ""
                        showPrToolDialog = true
                    },
                    modifier = Modifier.testTag("open_register_tool_pr_button")
                ) {
                    Text("Register via PR & CI")
                }
            }
        }
        if (tools.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No tools registered yet. Register new tools via PR & CI sandbox (tools never run on-device) with OSS license & security review verification.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
        items(tools, key = { it.id }) { tool ->
            val healthColor = when (tool.healthStatus) {
                "HEALTHY" -> EmeraldVerified
                "DEGRADED" -> AmberWarning
                else -> TextMuted
            }
            val lastCheckLabel = if (tool.lastCheckedAt > 0L) {
                dateFmt.format(java.util.Date(tool.lastCheckedAt))
            } else {
                "Never"
            }
            AetherPanelCard(borderColor = healthColor) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${tool.name} v${tool.version}", style = MaterialTheme.typography.titleSmall)
                        Text("${tool.category} • License: ${tool.licenseName}", style = MaterialTheme.typography.labelSmall, color = SovereignViolet)
                    }
                    StatusPill(tool.healthStatus, healthColor)
                }
                Spacer(Modifier.height(4.dp))
                Text(tool.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    "Permissions: ${tool.permissionsCsv.ifBlank { "None (read-only)" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    "Dependencies: ${tool.dependenciesCsv.ifBlank { "None" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    "Last Check: $lastCheckLabel • Execution: CI Sandbox Only (never on phone)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    "PR/Branch: ${tool.prUrlOrBranch} • CI Run #${tool.ciSandboxRunId} (Tests Passed: ${tool.testPassed})",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                if (tool.securityReviewNote.isNotBlank()) {
                    Text("Security Review: ${tool.securityReviewNote}", style = MaterialTheme.typography.labelSmall, color = EmeraldVerified)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onRecordToolHealth(tool.id, true, "Verified healthy by operator") }) {
                        Text("Healthy")
                    }
                    OutlinedButton(onClick = { onRecordToolHealth(tool.id, false, "Marked degraded by operator") }) {
                        Text("Degraded")
                    }
                    OutlinedButton(
                        onClick = {
                            draftToolId = tool.id
                            draftName = tool.name
                            draftCategory = tool.category
                            draftVersion = tool.version
                            draftSourceUrl = tool.sourceUrl
                            draftLicense = tool.licenseName
                            draftPerms = tool.permissionsCsv
                            draftDeps = tool.dependenciesCsv
                            draftDesc = tool.description
                            showPrToolDialog = true
                        },
                        modifier = Modifier.testTag("upgrade_tool_${tool.id}")
                    ) {
                        Text("Upgrade")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val histCount = toolVersionHistory.count { it.toolId == tool.id }
                    OutlinedButton(
                        onClick = { viewHistoryToolId = tool.id },
                        modifier = Modifier.testTag("tool_history_${tool.id}")
                    ) {
                        Text("Version History ($histCount)")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { onDeleteTool(tool.id) },
                        modifier = Modifier.testTag("delete_tool_${tool.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete tool", tint = CrimsonAlert)
                    }
                }
            }
        }
    }

    if (showSandboxDialog) {
        var modName by remember { mutableStateOf("InvoiceMarginHelper") }
        var modSpec by remember { mutableStateOf("Compute net payout after marketplace fees cleanly without hardcoded secrets.") }
        var injectBug by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showSandboxDialog = false },
            title = { Text("Isolated Dev Sandbox") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(modName, { modName = it }, label = { Text("Module Name") })
                    OutlinedTextField(modSpec, { modSpec = it }, label = { Text("Specification") }, minLines = 2)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = injectBug, onCheckedChange = { injectBug = it })
                        Text("Inject Intentional Bug & Secret Leak (QA Test)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateSandboxModule(modName, modSpec, injectBug)
                    showSandboxDialog = false
                }) { Text("Run Isolated Build & Test") }
            },
            dismissButton = { TextButton(onClick = { showSandboxDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAgentBuilder) {
        var name by remember { mutableStateOf("") }
        var dept by remember { mutableStateOf("RESEARCH") }
        var role by remember { mutableStateOf("") }
        var provider by remember { mutableStateOf(AiProviderType.OPENROUTER) }
        var modelId by remember { mutableStateOf(AiProviderType.OPENROUTER.defaultModel) }
        var permSearch by remember { mutableStateOf(true) }
        var permDraft by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAgentBuilder = false },
            title = { Text("Agent Factory (Sandboxed)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Agent Name") })
                    OutlinedTextField(dept, { dept = it.uppercase() }, label = { Text("Department") })
                    OutlinedTextField(role, { role = it }, label = { Text("Specialist Role") })
                    OutlinedTextField(modelId, { modelId = it }, label = { Text("Model ID (${provider.displayName})") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = permSearch, onCheckedChange = { permSearch = it })
                        Text("SEARCH_GITHUB_HF + READ_PUBLIC_WEB")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = permDraft, onCheckedChange = { permDraft = it })
                        Text("DRAFT_PRODUCT_SPEC (isolated)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val perms = buildList {
                        if (permSearch) {
                            add("SEARCH_GITHUB_HF")
                            add("READ_PUBLIC_WEB")
                        }
                        if (permDraft) add("DRAFT_PRODUCT_SPEC")
                    }
                    onCreateAgent(name, dept, role, provider.name, modelId, perms)
                    showAgentBuilder = false
                }) { Text("Create & Test in Sandbox") }
            },
            dismissButton = { TextButton(onClick = { showAgentBuilder = false }) { Text("Cancel") } }
        )
    }

    if (showPrToolDialog) {
        var tName by remember(draftToolId, draftName) { mutableStateOf(draftName) }
        var tCategory by remember(draftToolId, draftCategory) { mutableStateOf(draftCategory) }
        var tVersion by remember(draftToolId, draftVersion) { mutableStateOf(draftVersion) }
        var tSource by remember(draftToolId, draftSourceUrl) { mutableStateOf(draftSourceUrl) }
        var tLicense by remember(draftToolId, draftLicense) { mutableStateOf(draftLicense) }
        var tPerms by remember(draftToolId, draftPerms) { mutableStateOf(draftPerms) }
        var tDeps by remember(draftToolId, draftDeps) { mutableStateOf(draftDeps) }
        var tReview by remember(draftToolId) { mutableStateOf("") }
        var tBranch by remember(draftToolId) { mutableStateOf("") }
        var tCiRunId by remember(draftToolId) { mutableStateOf("") }
        var tTestsPassed by remember(draftToolId) { mutableStateOf(false) }
        var tDesc by remember(draftToolId, draftDesc) { mutableStateOf(draftDesc) }

        AlertDialog(
            onDismissRequest = { showPrToolDialog = false },
            title = { Text(if (draftToolId == null) "Register Tool via PR & CI Sandbox" else "Upgrade Tool via PR & CI Sandbox") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Tools run exclusively in the CI sandbox job ('tool-sandbox-verify'), never on the phone. PR branch, passing CI tests, OSS license, and security review note are strictly required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(tName, { tName = it }, label = { Text("Tool Name") }, modifier = Modifier.testTag("tool_name_input"))
                    OutlinedTextField(tCategory, { tCategory = it }, label = { Text("Category") })
                    OutlinedTextField(tVersion, { tVersion = it }, label = { Text("Version") })
                    OutlinedTextField(tSource, { tSource = it }, label = { Text("Source URL") })
                    OutlinedTextField(tLicense, { tLicense = it }, label = { Text("License (MIT, Apache-2.0, BSD, ISC, MPL-2.0)") }, modifier = Modifier.testTag("tool_license_input"))
                    OutlinedTextField(tPerms, { tPerms = it }, label = { Text("Scoped Permissions (comma-separated)") })
                    OutlinedTextField(tDeps, { tDeps = it }, label = { Text("Dependencies (comma-separated)") })
                    OutlinedTextField(tBranch, { tBranch = it }, label = { Text("PR Branch (ceo/<task> or /pull/<id>)") }, modifier = Modifier.testTag("tool_branch_input"))
                    OutlinedTextField(tCiRunId, { tCiRunId = it }, label = { Text("CI Sandbox Run ID (> 0)") }, modifier = Modifier.testTag("tool_ci_run_input"))
                    OutlinedTextField(tReview, { tReview = it }, label = { Text("Security Review Note (min 8 chars)") }, minLines = 2, modifier = Modifier.testTag("tool_security_note_input"))
                    OutlinedTextField(tDesc, { tDesc = it }, label = { Text("Description") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = tTestsPassed, onCheckedChange = { tTestsPassed = it })
                        Text("Tests verified in CI sandbox job (never on phone)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val runId = tCiRunId.trim().toLongOrNull() ?: 0L
                        val permsList = tPerms.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        val depsList = tDeps.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onRegisterToolViaPr(
                            draftToolId,
                            tName,
                            tCategory,
                            tVersion,
                            tSource,
                            tLicense,
                            permsList,
                            depsList,
                            tReview,
                            tBranch,
                            runId,
                            tTestsPassed,
                            tDesc
                        )
                        showPrToolDialog = false
                    },
                    modifier = Modifier.testTag("confirm_register_tool_pr_button")
                ) { Text("Register Tool via PR") }
            },
            dismissButton = { TextButton(onClick = { showPrToolDialog = false }) { Text("Cancel") } }
        )
    }

    viewHistoryToolId?.let { targetToolId ->
        val historyList = toolVersionHistory.filter { it.toolId == targetToolId }
        AlertDialog(
            onDismissRequest = { viewHistoryToolId = null },
            title = { Text("Tool Version History") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (historyList.isEmpty()) {
                        Text("No version history entries recorded yet for this tool.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        historyList.forEach { v ->
                            AetherPanelCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("v${v.version}", style = MaterialTheme.typography.titleSmall)
                                    StatusPill(if (v.testsPassed) "CI PASSED" else "CI FAILED", if (v.testsPassed) EmeraldVerified else CrimsonAlert)
                                }
                                Text("License: ${v.licenseName} • Health: ${v.healthStatus}", style = MaterialTheme.typography.labelSmall, color = SovereignViolet)
                                Text("Branch: ${v.prBranch} • Recorded: ${dateFmt.format(java.util.Date(v.recordedAt))}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                Text("Perms: ${v.permissionsCsv.ifBlank { "None" }} • Deps: ${v.dependenciesCsv.ifBlank { "None" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                if (v.securityReviewNote.isNotBlank()) {
                                    Text("Security Review: ${v.securityReviewNote}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewHistoryToolId = null }) { Text("Close") } }
        )
    }
}

@Composable
fun DigitalProductsScreen(
    products: List<DigitalProductEntity>,
    onCreateProduct: (String, String, String, Double) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("add_product_fab"),
                containerColor = ElectricCyan,
                contentColor = ObsidianBlack
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create digital product")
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
                    Text("Digital Products & SaaS Factory", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text("Templates, Android apps, SaaS subscriptions, and automation packages. Publishing and pricing launches require approval.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile("Catalog Items", "${products.size}", ElectricCyan, Modifier.weight(1f))
                        MetricTile("QA Passed", "${products.count { it.testStatus == "PASSED" }}", EmeraldVerified, Modifier.weight(1f))
                    }
                }
            }
            item {
                AetherPanelCard(borderColor = SovereignViolet) {
                    Text("AETHER Services & Deliverables", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Services AETHER can prepare when the required tools and project access are available. This is a capability catalogue, not proof of completed client work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    val serviceGroups = listOf(
                        "Websites & landing pages" to "Responsive website source, page copy, basic SEO and deployment guide.",
                        "Android apps & QA" to "Kotlin app features, prototypes, test plans, bug analysis and regression tests.",
                        "AI automation prototypes" to "Workflow maps, prompts, bounded integrations, code and test reports.",
                        "Open-source & model research" to "GitHub/Hugging Face discovery, license notes and setup comparisons.",
                        "WhatsApp Business catalog kits" to "Product sheets, descriptions, FAQ replies and order trackers.",
                        "Urdu & English content packs" to "Content calendars, captions, post concepts and image briefs.",
                        "Digital products & templates" to "PDF guides, DOCX forms, XLSX trackers and prompt packs.",
                        "Freelance profile & proposal drafts" to "Truthful profile copy, job-fit analysis, proposal drafts and project scopes.",
                        "Brand starter kits" to "Brand briefs, color/type direction and social profile content.",
                        "Business documents" to "Invoices, quotations, expense trackers and client handover forms."
                    )
                    serviceGroups.forEach { (name, detail) ->
                        Text(name, style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        "Limits: marketplace browser execution is not enabled; proposal submission, messaging, publishing, contracts, delivery and withdrawals require your approval. Never claim unverified results.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarning
                    )
                }
            }
            if (products.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No digital products created yet.", style = MaterialTheme.typography.titleMedium)
                        Text("Tap + to design a product or run a CEO consultation to generate a product spec.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            items(products, key = { it.id }) { p ->
                AetherPanelCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.title, style = MaterialTheme.typography.titleMedium)
                            Text("${p.category} • v${p.version} • $${"%.2f".format(p.priceUsd)}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        StatusPill(p.listingStatus, statusColor(p.listingStatus))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(p.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("QA Test Status: ${p.testStatus}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("SAAS_SUBSCRIPTION") }
        var desc by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("19.0") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Digital / SaaS Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Product Title") })
                    OutlinedTextField(category, { category = it }, label = { Text("Category") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Spec & Documentation Summary") }, minLines = 2)
                    OutlinedTextField(price, { price = it }, label = { Text("Target Price (USD)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateProduct(title, category, desc, price.toDoubleOrNull() ?: 0.0)
                    showAdd = false
                }) { Text("Save & Request Publish Gate") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ClientsAndSalesScreen(
    leads: List<ClientLeadEntity>,
    supportTickets: List<SupportTicketEntity>,
    onAddLead: (String, String, String, String, String) -> Unit,
    onCreateTicket: (String, String, String, Boolean) -> Unit,
    onUpdateLeadStage: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var showTicketDialog by remember { mutableStateOf(false) }
    var selectedLeadFilter by remember { mutableStateOf("All") }
    val sentStages = setOf("SENT", "SUBMITTED", "PENDING_RESPONSE")
    val pendingStages = setOf("PENDING", "AWAITING_APPROVAL", "PENDING_REVIEW", "PROPOSAL_PENDING")
    val draftLeads = leads.filter { !it.proposalDraft.isNullOrBlank() && it.stage !in sentStages }
    val pendingLeads = leads.filter { it.stage in pendingStages }
    val sentLeads = leads.filter { it.stage in sentStages }
    val visibleLeads = when (selectedLeadFilter) {
        "Drafts" -> draftLeads
        "Pending" -> pendingLeads
        "Sent" -> sentLeads
        else -> leads
    }

    Scaffold(
        containerColor = ObsidianBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("add_client_lead_fab"),
                containerColor = SovereignViolet
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add client lead")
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
                    Text("Freelance Hub — Drafts & Proposals", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text("Fiverr • Upwork • Freelancer. Review saved leads, proposal drafts, pending approvals and manually mark proposals sent.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        listOf(
                            "All" to leads.size,
                            "Drafts" to draftLeads.size,
                            "Pending" to pendingLeads.size,
                            "Sent" to sentLeads.size
                        ).forEach { (filter, count) ->
                            FilterChip(
                                selected = selectedLeadFilter == filter,
                                onClick = { selectedLeadFilter = filter },
                                label = { Text("$filter ($count)") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showTicketDialog = true }) {
                        Text("Log Customer Support / Refund Ticket")
                    }
                }
            }
            if (leads.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No client leads logged yet.", style = MaterialTheme.typography.titleMedium)
                        Text("Tap + to add a verified prospect or draft a freelance proposal.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            if (leads.isNotEmpty() && visibleLeads.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No " + selectedLeadFilter.lowercase() + " proposals yet.", style = MaterialTheme.typography.titleMedium)
                        Text("Saved leads and drafts stay on this device. Use All to view every lead.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
            items(visibleLeads, key = { it.id }) { lead ->
                val sourceUrl = lead.budgetNote.lineSequence().firstOrNull()
                    ?.takeIf { it.startsWith("Source URL: ") }
                    ?.removePrefix("Source URL: ")
                val visibleDetails = lead.budgetNote.substringAfter("\\n", "")
                    .removePrefix("Visible details: ").take(320)
                AetherPanelCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lead.projectTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${lead.clientName} • ${lead.platformName}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        StatusPill(lead.stage, statusColor(lead.stage))
                    }
                    if (visibleDetails.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(visibleDetails, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    } else if (lead.budgetNote.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(lead.budgetNote, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (!lead.proposalDraft.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(lead.proposalDraft, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        if (lead.stage in sentStages) {
                            OutlinedButton(onClick = { onUpdateLeadStage(lead.id, "PROPOSAL_DRAFTED") }) {
                                Text("Move back to Draft")
                            }
                        } else {
                            OutlinedButton(onClick = { onUpdateLeadStage(lead.id, "SENT") }) {
                                Text("Mark Sent (after sending)")
                            }
                        }
                    }
                    if (!sourceUrl.isNullOrBlank() && MarketplaceBrowserPolicy.isLikelyJobDetailUrl(lead.platformName, sourceUrl)) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl)))
                        }) { Text("Open original job") }
                    }
                }
            }

            item {
                Text("Customer Support & Refunds (${supportTickets.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            }
            items(supportTickets, key = { it.id }) { tkt ->
                AetherPanelCard(borderColor = statusColor(tkt.status)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${tkt.customerName} • ${tkt.subject}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        StatusPill(tkt.status, statusColor(tkt.status))
                    }
                    Text("Product: ${tkt.productOrProject}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text("Draft Reply: ${tkt.draftReply}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }

    if (showAdd) {
        var client by remember { mutableStateOf("") }
        var platform by remember { mutableStateOf("Upwork") }
        var project by remember { mutableStateOf("") }
        var draft by remember { mutableStateOf("") }
        var budget by remember { mutableStateOf("Hourly / Fixed TBD") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Client Lead & Proposal Draft") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(client, { client = it }, label = { Text("Client Name") })
                    OutlinedTextField(platform, { platform = it }, label = { Text("Platform") })
                    OutlinedTextField(project, { project = it }, label = { Text("Project Title") })
                    OutlinedTextField(budget, { budget = it }, label = { Text("Budget") })
                    OutlinedTextField(draft, { draft = it }, label = { Text("Proposal Draft") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddLead(client, platform, project, draft, budget)
                    showAdd = false
                }) { Text("Save (Approval Gated)") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    if (showTicketDialog) {
        var customer by remember { mutableStateOf("") }
        var product by remember { mutableStateOf("AI Workflow Kit") }
        var subject by remember { mutableStateOf("") }
        var isRefund by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showTicketDialog = false },
            title = { Text("Customer Support Ticket") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(customer, { customer = it }, label = { Text("Customer Name") })
                    OutlinedTextField(product, { product = it }, label = { Text("Product / Project") })
                    OutlinedTextField(subject, { subject = it }, label = { Text("Issue Summary") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRefund, onCheckedChange = { isRefund = it })
                        Text("Requires Refund (Approval Gated)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateTicket(customer, product, subject, isRefund)
                    showTicketDialog = false
                }) { Text("Log Ticket") }
            },
            dismissButton = { TextButton(onClick = { showTicketDialog = false }) { Text("Cancel") } }
        )
    }
}
