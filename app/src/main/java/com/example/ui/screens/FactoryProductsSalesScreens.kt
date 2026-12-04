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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AiProviderType
import com.example.data.local.ClientLeadEntity
import com.example.data.local.DigitalProductEntity
import com.example.data.local.SandboxProjectEntity
import com.example.data.local.SupportTicketEntity
import com.example.data.local.ToolRegistryEntity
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
    onSearchOpenSource: (String, Boolean, Boolean) -> Unit,
    onRegisterTool: (DiscoveredRepository) -> Unit,
    onCreateAgent: (String, String, String, String, String, List<String>) -> Unit,
    onCreateSandboxModule: (String, String, Boolean) -> Unit,
    onRollbackSandbox: (SandboxProjectEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("browser use agent") }
    var searchGh by remember { mutableStateOf(true) }
    var searchHf by remember { mutableStateOf(true) }
    var showAgentBuilder by remember { mutableStateOf(false) }
    var showSandboxDialog by remember { mutableStateOf(false) }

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
                    OutlinedButton(onClick = { onRegisterTool(repo) }) {
                        Text("Register in Tool Registry")
                    }
                }
            }
        }

        item {
            Text("Registered AI Tools (${tools.size})", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
        }
        if (tools.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No tools registered yet. Run live GitHub/Hugging Face search above to evaluate & register tools.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }
        items(tools, key = { it.id }) { tool ->
            AetherPanelCard(borderColor = SovereignViolet) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tool.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    StatusPill(tool.licenseName, SovereignViolet)
                }
                Text(tool.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("${tool.compatibilityNote} • ${tool.sourceUrl}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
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
    onCreateTicket: (String, String, String, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var showTicketDialog by remember { mutableStateOf(false) }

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
                    Text("Clients, Sales CRM & Customer Support", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    Text("Tracks prospects, proposals, onboarding, support tickets, and human-gated refunds.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
            items(leads, key = { it.id }) { lead ->
                AetherPanelCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lead.projectTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${lead.clientName} • ${lead.platformName} • ${lead.budgetNote}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        StatusPill(lead.stage, statusColor(lead.stage))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(lead.proposalDraft, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
