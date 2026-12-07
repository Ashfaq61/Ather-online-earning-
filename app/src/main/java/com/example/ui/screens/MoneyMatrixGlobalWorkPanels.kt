package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.moneymatrix.data.AiSoftwareVentureEntity
import com.example.moneymatrix.data.ContentPipelineEntity
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import com.example.moneymatrix.data.ExecutionJobEntity
import com.example.moneymatrix.data.MoneyMatrixAccountEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CategoryWorkExecutionTabContent(
    tabTitle: String,
    categoryGroups: Set<String>,
    opportunities: List<DiscoveredOpportunityEntity>,
    jobs: List<ExecutionJobEntity>,
    onStageJob: (DiscoveredOpportunityEntity, String, Double, Double, String) -> Unit,
    onAdvanceJob: (String, String, String, String, Double?) -> Unit
) {
    val relevantOpps = remember(opportunities, categoryGroups) {
        opportunities.filter { it.categoryGroup in categoryGroups }
    }
    val relevantJobs = remember(jobs, categoryGroups) {
        jobs.filter { it.categoryGroup in categoryGroups }
    }
    var recordPaymentJob by remember { mutableStateOf<ExecutionJobEntity?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text(tabTitle, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "12-step execution pipeline. External submissions and contract acceptances enforce human CEO approval where required by platform ToS.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        items(relevantOpps, key = { "c_opp_${it.id}" }) { opp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(opp.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(opp.confidenceLevel)
                    }
                    Text("${opp.title} (${opp.subcategory})", color = TextPrimary, fontSize = 11.sp)
                    Text("Mode: ${opp.workMode} | Lead Agent: ${opp.assignedAgentRoleId}", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onStageJob(opp, "${opp.platformName}: ${opp.subcategory.substringBefore(",")}", opp.estimatedHours, opp.apiCostUsd, "Prepared via $tabTitle")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) {
                        Text("Create Execution Job", fontSize = 10.sp)
                    }
                }
            }
        }

        if (relevantJobs.isNotEmpty()) {
            item { Text("Active Work Pipeline (${relevantJobs.size})", color = EmeraldVerified, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            items(relevantJobs, key = { it.id }) { job ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(job.jobTitle, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            ConfidenceBadge(job.stage)
                        }
                        Text("${job.platformName} • Agent: ${job.matchedAgentRoleId} • Est. Net: $${String.format("%.2f", job.expectedNetUsd)}", color = TextSecondary, fontSize = 10.sp)
                        if (job.actualNetUsd > 0.0) {
                            Text("Verified Recorded Net: $${String.format("%.2f", job.actualNetUsd)} (Ref: ${job.externalReference})", color = EmeraldVerified, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (job.stage == "DELIVERABLE_PREPARED") {
                                OutlinedButton(onClick = { onAdvanceJob(job.id, "QA_PASSED", "Verified quality & originality", "", null) }) {
                                    Text("Pass QA", fontSize = 10.sp)
                                }
                            }
                            if (job.stage == "QA_PASSED") {
                                Button(
                                    onClick = { onAdvanceJob(job.id, "SUBMITTED", "", "", null) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                                ) { Text("Submit (Checks Approval)", color = ObsidianBlack, fontSize = 10.sp) }
                            }
                            if (job.stage == "AWAITING_HUMAN_APPROVAL" || job.stage == "SUBMITTED") {
                                Button(
                                    onClick = { recordPaymentJob = job },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                                ) { Text("Record Actual Earning", color = ObsidianBlack, fontSize = 10.sp) }
                            }
                        }
                    }
                }
            }
        }
    }

    recordPaymentJob?.let { j ->
        var extRef by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { recordPaymentJob = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record Real Verified Earning", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = extRef, onValueChange = { extRef = it }, label = { Text("Order / TX Reference") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Verified Net USD") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { recordPaymentJob = null }) { Text("Cancel") }
                        Button(
                            onClick = {
                                onAdvanceJob(j.id, "EARNING_RECORDED", "Client paid", extRef, amt.toDoubleOrNull())
                                recordPaymentJob = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) { Text("Save to Ledger", color = ObsidianBlack) }
                    }
                }
            }
        }
    }
}

@Composable
fun AiSoftwareFactoryTabContent(
    ventures: List<AiSoftwareVentureEntity>,
    onCreateVenture: (String, String, String, String, String, Double) -> Unit,
    onAdvanceVenture: (String, String, String, String, String, Double?) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var recordSaleVenture by remember { mutableStateOf<AiSoftwareVentureEntity?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AI Software Business Factory", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                            modifier = Modifier.testTag("create_ai_venture_btn")
                        ) { Text("+ New Micro-SaaS", fontSize = 11.sp) }
                    }
                    Text("Market need -> Competitor research -> Build & QA -> Docs -> Human approval to publish -> Real sales/subscriptions.", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }

        items(ventures, key = { it.id }) { v ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(v.productName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(v.buildStatus)
                    }
                    Text("Model: ${v.revenueModel} ($${v.priceUsd}) | Verified Sales: $${String.format("%.2f", v.verifiedRevenueUsd)} (${v.activeCustomersCount} users)", color = EmeraldVerified, fontSize = 11.sp)
                    Text("Need: ${v.marketNeedSummary}", color = TextPrimary, fontSize = 10.sp)
                    Text("Competitors: ${v.competitorAnalysis}", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (v.buildStatus == "IDEATION" || v.buildStatus == "BUILDING") {
                            OutlinedButton(onClick = { onAdvanceVenture(v.id, "QA_PASSED", "Unit & integration checks passed", "API/Setup README ready", "Clear benefit pitch prepared", null) }) {
                                Text("Pass QA & Docs", fontSize = 10.sp)
                            }
                        }
                        if (v.buildStatus == "QA_PASSED") {
                            Button(
                                onClick = { onAdvanceVenture(v.id, "PUBLISHED", "", "", "", null) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                            ) { Text("Publish (Requires Approval)", color = ObsidianBlack, fontSize = 10.sp) }
                        }
                        OutlinedButton(onClick = { recordSaleVenture = v }) {
                            Text("+ Record Verified Sale", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var model by remember { mutableStateOf("MONTHLY_SUBSCRIPTION") }
        var need by remember { mutableStateOf("") }
        var comp by remember { mutableStateOf("") }
        var spec by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("19.00") }
        Dialog(onDismissRequest = { showCreateDialog = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Launch AI Software Venture", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product / SaaS Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Revenue Model") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = need, onValueChange = { need = it }, label = { Text("Market Need") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = comp, onValueChange = { comp = it }, label = { Text("Competitor Research") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = spec, onValueChange = { spec = it }, label = { Text("Architecture Spec") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (USD)") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    onCreateVenture(name, model, need, comp, spec, price.toDoubleOrNull() ?: 19.0)
                                    showCreateDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) { Text("Create", color = ObsidianBlack) }
                    }
                }
            }
        }
    }

    recordSaleVenture?.let { v ->
        var amount by remember { mutableStateOf(v.priceUsd.toString()) }
        Dialog(onDismissRequest = { recordSaleVenture = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record Verified Sale (${v.productName})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Verified Sale USD") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { recordSaleVenture = null }) { Text("Cancel") }
                        Button(onClick = {
                            onAdvanceVenture(v.id, v.buildStatus, "", "", "", amount.toDoubleOrNull())
                            recordSaleVenture = null
                        }) { Text("Save Sale") }
                    }
                }
            }
        }
    }
}

@Composable
fun ContentBusinessTabContent(
    items: List<ContentPipelineEntity>,
    onCreateContent: (String, String, String, String, String) -> Unit,
    onAdvanceContent: (String, String, String?, String?, Double?) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("YouTube & Content Business", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { showAdd = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                            modifier = Modifier.testTag("create_content_item_btn")
                        ) { Text("+ New Script", fontSize = 11.sp) }
                    }
                    Text("Original scripts, SEO metadata, copyright & YouTube policy gates. Zero fake views, subscribers, or watch-time manipulation.", color = AmberWarning, fontSize = 10.sp)
                }
            }
        }

        items(items, key = { it.id }) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.originalTopic, color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ConfidenceBadge(item.productionStage)
                    }
                    Text("${item.channelPlatform} • Niche: ${item.niche} | Verified Rev: $${String.format("%.2f", item.verifiedRevenueUsd)}", color = TextSecondary, fontSize = 11.sp)
                    Text("Copyright: ${item.copyrightCheckStatus} | Policy: ${item.youtubePolicyStatus}", color = EmeraldVerified, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.copyrightCheckStatus != "PASSED_ORIGINAL" || item.youtubePolicyStatus != "COMPLIANT") {
                            OutlinedButton(onClick = { onAdvanceContent(item.id, "COPYRIGHT_POLICY_CHECKED", "PASSED_ORIGINAL", "COMPLIANT", null) }) {
                                Text("Pass Copyright & Policy", fontSize = 10.sp)
                            }
                        } else if (item.productionStage != "SCHEDULED_PUBLISH") {
                            Button(
                                onClick = { onAdvanceContent(item.id, "SCHEDULED_PUBLISH", "PASSED_ORIGINAL", "COMPLIANT", null) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                            ) { Text("Schedule Publish", color = ObsidianBlack, fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var plat by remember { mutableStateOf("YOUTUBE_LONG") }
        var niche by remember { mutableStateOf("Tech & AI Tutorials") }
        var topic by remember { mutableStateOf("") }
        var outline by remember { mutableStateOf("") }
        var seo by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Create Original Content Plan", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = plat, onValueChange = { plat = it }, label = { Text("Format (YOUTUBE_LONG / SHORTS)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = niche, onValueChange = { niche = it }, label = { Text("Niche") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Original Topic") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = outline, onValueChange = { outline = it }, label = { Text("Script Outline") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = seo, onValueChange = { seo = it }, label = { Text("SEO Title & Tags") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            if (topic.isNotBlank()) {
                                onCreateContent(plat, niche, topic, outline, seo)
                                showAdd = false
                            }
                        }) { Text("Save Draft") }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountManagerEmpireTabContent(
    accounts: List<MoneyMatrixAccountEntity>,
    onPrepareOnboarding: (String, String, String, String, String) -> Unit,
    onRequestKyc: (String, String, String) -> Unit
) {
    var showPrep by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Account Manager (Zero Spoofing)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { showPrep = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                            modifier = Modifier.testTag("prepare_onboarding_btn")
                        ) { Text("Prepare Onboarding", fontSize = 11.sp) }
                    }
                    Text("Prepares profile bios & document checklists using true residence/country. Human CEO approval required for account creation, KYC, & financial terms.", color = AmberWarning, fontSize = 10.sp)
                }
            }
        }
        items(accounts, key = { it.id }) { acc ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(acc.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(acc.verificationLevel)
                    }
                    Text("Email: ${acc.accountEmail} | User: ${acc.maskedUsername} | Country: ${acc.genuineCountry}", color = TextSecondary, fontSize = 11.sp)
                    Text("Status: ${acc.registrationStatus} | ${acc.accountRestrictionsNote}", color = TextMuted, fontSize = 10.sp)
                    if (acc.verificationLevel != "KYC_VERIFIED") {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onRequestKyc(acc.id, "CNIC / Passport", "Verify account for withdrawals") }) {
                            Text("Request Human KYC Approval", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    if (showPrep) {
        var plat by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("Pakistan") }
        var legal by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var skills by remember { mutableStateOf("Android, AI Automation, QA") }
        Dialog(onDismissRequest = { showPrep = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Prepare Honest Onboarding Package", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = plat, onValueChange = { plat = it }, label = { Text("Platform Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Genuine Country of Residence") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = legal, onValueChange = { legal = it }, label = { Text("Legal Name (Matches CNIC/Bank)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Desired Username") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills for Bio") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showPrep = false }) { Text("Cancel") }
                        Button(onClick = {
                            if (plat.isNotBlank() && legal.isNotBlank()) {
                                onPrepareOnboarding(plat, country, legal, user, skills)
                                showPrep = false
                            }
                        }) { Text("Generate Package") }
                    }
                }
            }
        }
    }
}
