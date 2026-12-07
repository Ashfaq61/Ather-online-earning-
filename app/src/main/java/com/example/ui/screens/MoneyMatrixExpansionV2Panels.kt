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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.moneymatrix.data.AgentMarketplaceListingEntity
import com.example.moneymatrix.data.ComputeGpuNodeEntity
import com.example.moneymatrix.data.GameTestingProjectEntity
import com.example.moneymatrix.data.GrantAndCreditEntity
import com.example.moneymatrix.data.OpenSourceBountyEntity
import com.example.moneymatrix.data.PhysicalAiCollectionEntity
import com.example.moneymatrix.data.SecurityBountyProgramEntity
import com.example.moneymatrix.data.SocialMonetizationProgramEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class ExpansionV2Tab(val label: String, val testTag: String) {
    PHYSICAL_AI("Physical AI Data", "mm_v2_tab_physical_ai"),
    CYBERSECURITY("Ethical Security", "mm_v2_tab_cybersecurity"),
    AI_MARKETPLACE("AI Agent Market", "mm_v2_tab_ai_marketplace"),
    COMPUTE_GPU("GPU & Compute", "mm_v2_tab_compute_gpu"),
    GAME_TESTING("Game Testing", "mm_v2_tab_game_testing"),
    OSS_BOUNTIES("OSS Bounties", "mm_v2_tab_oss_bounties"),
    GRANTS_CREDITS("Grants & Credits", "mm_v2_tab_grants_credits"),
    SOCIAL_INTEL("Social Media Intel", "mm_v2_tab_social_intel")
}

@Composable
fun PhysicalAiCollectionTabContent(
    contracts: List<PhysicalAiCollectionEntity>,
    onRecordProgress: (String, Boolean, Boolean, Double, Double, String, Double) -> Unit
) {
    var editingContract by remember { mutableStateOf<PhysicalAiCollectionEntity?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Physical AI Data & Robotics Collection", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "First-person robotics, household/retail/workshop/agriculture tasks, and Urdu/Punjabi speech. Explicit consent & PII redaction mandatory.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(contracts, key = { it.id }) { c ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(c.providerName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(c.verificationStatus)
                    }
                    Text("${c.domainTrack} — ${c.taskTitle}", color = TextPrimary, fontSize = 11.sp)
                    Text("Rate: $${c.ratePerHourUsd}/hr | Accepted: ${c.acceptedFootageHours}h | Quality: ${(c.qualityApprovalRate * 100).toInt()}% | Settled: $${String.format("%.2f", c.actualSettledUsd)}", color = TextSecondary, fontSize = 10.sp)
                    Text("Rails: ${c.paymentRailsCsv} | Consent=${c.consentSigned} | PII Clean=${c.piiRedacted}", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { editingContract = c },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) { Text("Log Consent & Footage Submission", fontSize = 10.sp) }
                }
            }
        }
    }

    editingContract?.let { target ->
        var consent by remember { mutableStateOf(true) }
        var piiRedacted by remember { mutableStateOf(true) }
        var hoursText by remember { mutableStateOf("2.0") }
        var extRef by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { editingContract = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Submit Physical AI Footage (${target.providerName})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = consent, onCheckedChange = { consent = it })
                        Text("Explicit participant consent signed", color = TextPrimary, fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = piiRedacted, onCheckedChange = { piiRedacted = it })
                        Text("Faces / Plates / PII redacted", color = TextPrimary, fontSize = 11.sp)
                    }
                    OutlinedTextField(value = hoursText, onValueChange = { hoursText = it }, label = { Text("Submitted Hours") })
                    OutlinedTextField(value = extRef, onValueChange = { extRef = it }, label = { Text("Provider Ref (optional)") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingContract = null }) { Text("Cancel") }
                        Button(onClick = {
                            onRecordProgress(target.id, consent, piiRedacted, hoursText.toDoubleOrNull() ?: 0.0, 0.0, extRef, 0.0)
                            editingContract = null
                        }) { Text("Queue Submission") }
                    }
                }
            }
        }
    }
}

@Composable
fun CybersecurityResearchTabContent(
    programs: List<SecurityBountyProgramEntity>,
    onPrepareReport: (String, String, String, String, String) -> Unit
) {
    var reportingProgram by remember { mutableStateOf<SecurityBountyProgramEntity?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Ethical Security Research Center", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "HackerOne, Bugcrowd, Immunefi, Authorized VDPs & Audits. Strict in-scope authorization mandatory; zero unauthorized access or data extraction.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(programs, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.platformName} (${p.programType})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(p.stage)
                    }
                    Text(p.programName, color = TextPrimary, fontSize = 11.sp)
                    Text("Authorized Scope: ${p.authorizedScopeDomainsCsv}", color = AmberWarning, fontSize = 10.sp)
                    Text("Restrictions: ${p.outOfScopeRestrictions}", color = CrimsonAlert, fontSize = 10.sp)
                    Text("Bounty Range: $${p.minBountyUsd.toInt()}–$${p.verifiedRewardCapUsd.toInt()} | Actual Paid: $${String.format("%.2f", p.actualRewardUsd)}", color = EmeraldVerified, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { reportingProgram = p },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) { Text("Prepare Authorized In-Scope Report", fontSize = 10.sp) }
                }
            }
        }
    }

    reportingProgram?.let { prog ->
        var domain by remember { mutableStateOf("") }
        var authRef by remember { mutableStateOf("") }
        var severity by remember { mutableStateOf("MEDIUM") }
        var title by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { reportingProgram = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Draft In-Scope Disclosure (${prog.platformName})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Verified In-Scope Domain") })
                    OutlinedTextField(value = authRef, onValueChange = { authRef = it }, label = { Text("Program Brief / Authorization Ref") })
                    OutlinedTextField(value = severity, onValueChange = { severity = it }, label = { Text("Severity (LOW/MEDIUM/HIGH)") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Vulnerability Summary") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { reportingProgram = null }) { Text("Cancel") }
                        Button(onClick = {
                            onPrepareReport(prog.id, domain, authRef, severity, title)
                            reportingProgram = null
                        }) { Text("Queue CEO Approval") }
                    }
                }
            }
        }
    }
}

@Composable
fun AiAgentMarketplaceTabContent(
    listings: List<AgentMarketplaceListingEntity>,
    onCreateListing: (String, String, String, String, Double) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("AI Agent Services Marketplace", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Offer verified research, document processing, software dev, data analysis, automation, support & API services with human publish approval.", color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { showCreate = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                        modifier = Modifier.testTag("mm_v2_create_listing_btn")
                    ) { Text("+ Publish Approved Service Listing") }
                }
            }
        }
        items(listings, key = { it.id }) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.listingTitle, color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ConfidenceBadge(item.listingStatus)
                    }
                    Text("${item.marketplaceName} • ${item.serviceCategory} • $${item.priceUsd} (Fee ${item.marketplaceFeePct}%)", color = TextPrimary, fontSize = 11.sp)
                    Text("Agent: ${item.assignedAgentRoleId} | Mode: ${item.apiConnectionMode} | Clients: ${item.activeClientsCount} | Settled: $${String.format("%.2f", item.actualSettledUsd)}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }

    if (showCreate) {
        var market by remember { mutableStateOf("Upwork Catalog") }
        var cat by remember { mutableStateOf("BUSINESS_AUTOMATION") }
        var title by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("150") }
        Dialog(onDismissRequest = { showCreate = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("New AI Agent Service Listing", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = market, onValueChange = { market = it }, label = { Text("Marketplace") })
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Service Category") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Listing Title") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (USD)") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showCreate = false }) { Text("Cancel") }
                        Button(onClick = {
                            if (title.isNotBlank()) {
                                onCreateListing(market, cat, title, "mm_agent_freelance", price.toDoubleOrNull() ?: 99.0)
                                showCreate = false
                            }
                        }) { Text("Queue Approval") }
                    }
                }
            }
        }
    }
}

@Composable
fun ComputeGpuRentalTabContent(
    nodes: List<ComputeGpuNodeEntity>,
    onEvaluateNode: (String, String, String, String, Int, Int, Double, Double, Boolean) -> Unit
) {
    var showEvalDialog by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Compute & GPU Rental Economics (Vast.ai / Salad)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Evaluates VRAM, power draw, kWh electricity rates, fees & eligibility. Standard Android phones are strictly blocked from GPU rental recommendations.", color = AmberWarning, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { showEvalDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                    ) { Text("+ Evaluate Workstation / Rig") }
                }
            }
        }
        items(nodes, key = { it.id }) { n ->
            val verdictColor = when (n.recommendationVerdict) {
                "RECOMMENDED_PROFITABLE" -> EmeraldVerified
                "BLOCKED_UNSUITABLE_HARDWARE" -> CrimsonAlert
                else -> AmberWarning
            }
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${n.nodeLabel} (${n.marketplaceName})", color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(n.recommendationVerdict, color = verdictColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${n.deviceClass} • ${n.gpuModel} (${n.vramGb}GB VRAM) • ${n.powerDrawWatts}W @ $${n.electricityRatePerKwhUsd}/kWh", color = TextPrimary, fontSize = 11.sp)
                    Text("Projected Net Monthly: $${String.format("%.2f", n.estimatedNetMonthlyUsd)} | ${n.diagnosticReason}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }

    if (showEvalDialog) {
        var label by remember { mutableStateOf("Custom CUDA Workstation") }
        var devClass by remember { mutableStateOf("DEDICATED_GPU_RIG") }
        var gpu by remember { mutableStateOf("NVIDIA RTX 4080 16GB") }
        var vram by remember { mutableStateOf("16") }
        var watts by remember { mutableStateOf("320") }
        var kwh by remember { mutableStateOf("0.14") }
        var rate by remember { mutableStateOf("0.22") }
        Dialog(onDismissRequest = { showEvalDialog = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Evaluate Hardware Node", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Node Label") })
                    OutlinedTextField(value = devClass, onValueChange = { devClass = it }, label = { Text("Device Class (ANDROID_PHONE/DEDICATED_GPU_RIG)") })
                    OutlinedTextField(value = gpu, onValueChange = { gpu = it }, label = { Text("GPU Model") })
                    OutlinedTextField(value = vram, onValueChange = { vram = it }, label = { Text("VRAM GB") })
                    OutlinedTextField(value = watts, onValueChange = { watts = it }, label = { Text("Power Watts") })
                    OutlinedTextField(value = kwh, onValueChange = { kwh = it }, label = { Text("Electricity $/kWh") })
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Market Rate $/hr") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showEvalDialog = false }) { Text("Cancel") }
                        Button(onClick = {
                            onEvaluateNode("Vast.ai", label, devClass, gpu, vram.toIntOrNull() ?: 0, watts.toIntOrNull() ?: 300, kwh.toDoubleOrNull() ?: 0.15, rate.toDoubleOrNull() ?: 0.0, true)
                            showEvalDialog = false
                        }) { Text("Run Net Check") }
                    }
                }
            }
        }
    }
}

@Composable
fun GameTestingCenterTabContent(projects: List<GameTestingProjectEntity>) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Game Testing Center (PlaytestCloud / GameTester)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Tracks genuine Android & PC playtest invitations, NDA compliance, country restrictions, feedback status & payouts.", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }
        items(projects, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.platformName} (${p.targetDevice})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(p.invitationStatus)
                    }
                    Text(p.projectTitle, color = TextPrimary, fontSize = 11.sp)
                    Text("Est. Payout: $${p.payoutPerTestUsd}/test (${p.estimatedDurationMinutes}m) | PK Eligible: ${p.countryEligiblePk} | Rail: ${p.paymentMethod}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun OpenSourceBountiesTabContent(
    bounties: List<OpenSourceBountyEntity>,
    onDiscoverGitHub: () -> Unit,
    onAdvanceBounty: (String, String, Boolean, Boolean, String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Open-Source Bounties (GitHub / Algora / BountyHub / make.fun)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Verifies open issue state, real escrow funding, unit test pass & originality before human PR approval.", color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onDiscoverGitHub,
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                        modifier = Modifier.testTag("mm_v2_discover_bounties_btn")
                    ) { Text("Discover Live GitHub Bounties") }
                }
            }
        }
        items(bounties, key = { it.id }) { b ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${b.sourcePlatform} — ${b.repositoryOrOrg}", color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ConfidenceBadge(b.stage)
                    }
                    Text(b.title, color = TextPrimary, fontSize = 11.sp)
                    Text("Open=${b.isIssueStillOpen} | Funded=${b.fundingVerified} | Reward=$${b.rewardAmountUsd} | Agent=${b.assignedAgentRoleId}", color = TextSecondary, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { onAdvanceBounty(b.id, "PR_SUBMITTED", true, true, b.issueUrl) }) {
                        Text("Submit Tested Original PR (Approval Gate)", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun GrantsAndCreditsTabContent(
    grants: List<GrantAndCreditEntity>,
    onRegisterGrant: (String, String, String, String, Double, String) -> Unit
) {
    val cashReceived = grants.filter { it.fundingCategory == "CASH_GRANT" && it.countsAsWithdrawableCash }.sumOf { it.actualCashReceivedUsd }
    val cloudCredits = grants.filter { it.fundingCategory == "CLOUD_CREDITS" }.sumOf { it.awardValueUsd }
    val nonCashOrEquity = grants.filter { it.fundingCategory in setOf("NON_CASH_SUPPORT", "EQUITY_BASED_FUNDING") }.sumOf { it.awardValueUsd }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Grants & Startup Credits (Strict Cash Separation)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Verified Cash Grants", color = TextMuted, fontSize = 10.sp)
                            Text("$${String.format("%.2f", cashReceived)}", color = EmeraldVerified, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Cloud Credits (Non-Cash)", color = TextMuted, fontSize = 10.sp)
                            Text("$${String.format("%.0f", cloudCredits)}", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Non-Cash / Equity", color = TextMuted, fontSize = 10.sp)
                            Text("$${String.format("%.0f", nonCashOrEquity)}", color = AmberWarning, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Cloud credits offset hosting/AI infra costs ONLY and never count as withdrawable cash.", color = AmberWarning, fontSize = 10.sp)
                }
            }
        }
        items(grants, key = { it.id }) { g ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(g.providerName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        ConfidenceBadge(g.fundingCategory)
                    }
                    Text(g.programTitle, color = TextPrimary, fontSize = 11.sp)
                    Text("Value: $${g.awardValueUsd} | Counts As Cash: ${g.countsAsWithdrawableCash} | Status: ${g.applicationStatus}", color = TextSecondary, fontSize = 10.sp)
                    Text("Criteria: ${g.eligibilityCriteria}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun SocialRevenueIntelTabContent(
    programs: List<SocialMonetizationProgramEntity>,
    onEvaluateSocial: (String, Int, Int, Boolean, Int, Boolean) -> Unit
) {
    var diagTarget by remember { mutableStateOf<SocialMonetizationProgramEntity?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Social Media Country Revenue Intelligence", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Official country eligibility & account diagnostics across YouTube, Facebook Stars, Snapchat, TikTok, and Instagram. Zero VPNs or policy evasion.", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }
        items(programs, key = { it.id }) { s ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.platformName} (${s.monitoredCountryCode})", color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ConfidenceBadge(s.accountComplianceStatus)
                    }
                    Text("Official Country Eligible: ${s.officiallyEligibleInCountry} | Payout Rail: ${s.payoutRailForCountry}", color = if (s.officiallyEligibleInCountry) EmeraldVerified else CrimsonAlert, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(s.eligibilitySummary, color = TextPrimary, fontSize = 11.sp)
                    Text("Progress: ${s.currentAccountFollowers}/${s.requiredFollowersOrSubs} followers | ${s.currentAccountWatchOrViews}/${s.requiredWatchOrViews} views/hrs", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { diagTarget = s }) { Text("Run Account Diagnostic", fontSize = 10.sp) }
                }
            }
        }
    }

    diagTarget?.let { prog ->
        var followers by remember { mutableStateOf(prog.currentAccountFollowers.toString()) }
        var views by remember { mutableStateOf(prog.currentAccountWatchOrViews.toString()) }
        Dialog(onDismissRequest = { diagTarget = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Account Diagnostic (${prog.platformName})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = followers, onValueChange = { followers = it }, label = { Text("Real Followers / Subs") })
                    OutlinedTextField(value = views, onValueChange = { views = it }, label = { Text("Real Watch Hours / Views") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { diagTarget = null }) { Text("Cancel") }
                        Button(onClick = {
                            onEvaluateSocial(prog.id, followers.toIntOrNull() ?: 0, views.toIntOrNull() ?: 0, true, 0, false)
                            diagTarget = null
                        }) { Text("Verify Status") }
                    }
                }
            }
        }
    }
}
