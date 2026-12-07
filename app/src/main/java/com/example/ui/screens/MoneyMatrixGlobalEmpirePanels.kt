package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.EarningRecordEntity
import com.example.moneymatrix.data.DailyOperationRunEntity
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import com.example.moneymatrix.data.ExecutionJobEntity
import com.example.moneymatrix.data.GlobalCategoryEntity
import com.example.moneymatrix.data.MoneyMatrixReportEntity
import com.example.moneymatrix.data.PlatformVerificationProfileEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class GlobalEmpireTab(val label: String, val testTag: String) {
    GLOBAL_OPPORTUNITIES("Global Opportunities", "mm_tab_global_opportunities"),
    PAKISTAN_HUB("Pakistan Earning Hub", "mm_tab_pakistan_hub"),
    INTERNATIONAL_HUB("International Earning Hub", "mm_tab_international_hub"),
    AI_WORK_CENTER("AI Work Center", "mm_tab_ai_work_center"),
    FREELANCE_CENTER("Freelance Work Center", "mm_tab_freelance_center"),
    AFFILIATE_BUSINESS("Affiliate Business", "mm_tab_affiliate_business"),
    DIGITAL_PRODUCT_FACTORY("Digital Product Factory", "mm_tab_digital_product_factory"),
    AI_SOFTWARE_FACTORY("AI Software Factory", "mm_tab_ai_software_factory"),
    CONTENT_BUSINESS("Content Business", "mm_tab_content_business"),
    APP_TESTING_CENTER("App Testing Center", "mm_tab_app_testing_center"),
    ACCOUNT_MANAGER("Account Manager", "mm_tab_account_manager"),
    MARKET_INTELLIGENCE("Market Intelligence", "mm_tab_market_intelligence"),
    PROFITABILITY_RANKING("Profitability Ranking", "mm_tab_profitability_ranking"),
    AUTONOMOUS_OPS("Autonomous Operations", "mm_tab_autonomous_ops"),
    EARNING_REPORTS("Earning Reports", "mm_tab_earning_reports")
}

@Composable
fun EmpireOpportunitiesTabContent(
    title: String,
    opportunities: List<DiscoveredOpportunityEntity>,
    verifications: List<PlatformVerificationProfileEntity>,
    categories: List<GlobalCategoryEntity>,
    pakistanOnly: Boolean,
    internationalOnly: Boolean,
    onRunDiscoverySweep: (String, String, String) -> Unit,
    onStageJob: (DiscoveredOpportunityEntity, String, Double, Double, String) -> Unit,
    onVerifyPlatform: (String, String, String, Boolean, String, String, String, Double, String, String, String, Boolean) -> Unit
) {
    var selectedRegion by remember { mutableStateOf(if (pakistanOnly) "PK" else "ALL") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var stagingOpp by remember { mutableStateOf<DiscoveredOpportunityEntity?>(null) }

    val filtered = remember(opportunities, selectedRegion, selectedCategory, pakistanOnly, internationalOnly) {
        opportunities.filter { opp ->
            val regMatch = when {
                pakistanOnly -> opp.acceptsPakistan
                internationalOnly -> !opp.countryCodesCsv.equals("PK", ignoreCase = true)
                selectedRegion == "ALL" -> true
                else -> opp.regionBucket.equals(selectedRegion, true) || selectedRegion in opp.countryCodesCsv.split(",")
            }
            val catMatch = selectedCategory == "ALL" || opp.categoryGroup == selectedCategory
            regMatch && catMatch
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(title, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "Discovers real official platforms, GitHub & HuggingFace tools. Confidence ratings enforce 14-pt checks — estimates are never guaranteed income.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRunDiscoverySweep(selectedRegion, selectedCategory, if (pakistanOnly) "PK" else "US") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.weight(1f).testTag("empire_run_discovery_btn")
                        ) {
                            Text("Run Live Discovery", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showVerifyDialog = true },
                            modifier = Modifier.weight(1f).testTag("empire_verify_platform_btn")
                        ) {
                            Text("Verify Platform", color = ElectricCyan, fontSize = 11.sp)
                        }
                    }
                    if (!pakistanOnly && !internationalOnly) {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL", "PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF").forEach { r ->
                                FilterChip(
                                    selected = selectedRegion == r,
                                    onClick = { selectedRegion = r },
                                    label = { Text(r, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SovereignViolet)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedCategory == "ALL",
                            onClick = { selectedCategory = "ALL" },
                            label = { Text("ALL (${categories.size})", fontSize = 10.sp) }
                        )
                        categories.filter { !it.isLegacyCanonical }.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat.groupCode,
                                onClick = { selectedCategory = cat.groupCode },
                                label = { Text(cat.displayName.take(18), fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { opp ->
            val vProfile = verifications.firstOrNull { it.platformName.equals(opp.platformName, true) }
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth().testTag("opp_card_${opp.id}")
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(opp.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        ConfidenceBadge(opp.confidenceLevel)
                    }
                    Text(opp.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${opp.categoryGroup} • ${opp.subcategory}", color = TextSecondary, fontSize = 10.sp)
                    Text("Source (${opp.sourceChannel}): ${opp.sourceUrl}", color = TextMuted, fontSize = 10.sp)
                    Text("Eligibility: ${opp.eligibilityEvidence}", color = EmeraldVerified, fontSize = 10.sp)
                    if (vProfile != null) {
                        Text(
                            "PK Rails: ${vProfile.pakistanPaymentRailsCsv} | Global: ${vProfile.globalPaymentRailsCsv}",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                        Text(
                            "AI Policy: ${vProfile.permitsAiAssistedWork} | Auto: ${vProfile.permitsAutomation} | Min Payout: $${vProfile.minPayoutUsd}",
                            color = AmberWarning,
                            fontSize = 10.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(
                                "ESTIMATE Net: $${String.format("%.2f", opp.netProfitUsd)} | Actual: $${String.format("%.2f", opp.actualRevenueUsd)}",
                                color = if (opp.actualRevenueUsd > 0) EmeraldVerified else AmberWarning,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Rank Score: ${opp.rankScore.toInt()} | Agent: ${opp.assignedAgentRoleId}", color = TextMuted, fontSize = 10.sp)
                        }
                        Button(
                            onClick = { stagingOpp = opp },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                        ) {
                            Text("Stage Work", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    if (showVerifyDialog) {
        VerifyPlatformDialog(
            defaultCountry = if (pakistanOnly) "PK" else "US",
            onDismiss = { showVerifyDialog = false },
            onSubmit = { name, url, cc, accepts, work, skills, rails, minP, fees, sched, terms, scamFee ->
                onVerifyPlatform(name, url, cc, accepts, work, skills, rails, minP, fees, sched, terms, scamFee)
                showVerifyDialog = false
            }
        )
    }

    stagingOpp?.let { opp ->
        StageWorkDialog(
            opp = opp,
            onDismiss = { stagingOpp = null },
            onConfirm = { titleInput, hrs, apiCost, notes ->
                onStageJob(opp, titleInput, hrs, apiCost, notes)
                stagingOpp = null
            }
        )
    }
}

@Composable
fun MarketAndProfitRankingTabContent(
    categories: List<GlobalCategoryEntity>,
    opportunities: List<DiscoveredOpportunityEntity>,
    verifications: List<PlatformVerificationProfileEntity>,
    isProfitRankingTab: Boolean,
    onToggleCategory: (String, Boolean) -> Unit,
    onRecalculateRanking: (String) -> Unit
) {
    var countryCode by remember { mutableStateOf("PK") }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isProfitRankingTab) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("7-Factor Profitability Ranking ($countryCode)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(
                            "Ranked strictly by: 1) Country Eligibility, 2) Genuine Payment History, 3) Net Profitability, 4) Available Work, 5) Low Investment, 6) Payment Speed, 7) Risk. No guaranteed income.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PK", "US", "UK", "AE").forEach { c ->
                                FilterChip(
                                    selected = countryCode == c,
                                    onClick = {
                                        countryCode = c
                                        onRecalculateRanking(c)
                                    },
                                    label = { Text(c, fontSize = 10.sp) }
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = { onRecalculateRanking(countryCode) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                            ) {
                                Text("Re-Rank", color = ObsidianBlack, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            items(opportunities.sortedByDescending { it.rankScore }, key = { "rank_${it.id}" }) { opp ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(opp.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Rank #${opp.rankScore.toInt()}", color = EmeraldVerified, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Text(opp.title, color = TextPrimary, fontSize = 11.sp)
                        Text(
                            "Est. Net: $${String.format("%.2f", opp.netProfitUsd)} (${opp.estimatedHours}h) | Actual Paid: $${String.format("%.2f", opp.actualRevenueUsd)} | Delay: ${opp.paymentDelayDays}d | Risk: ${opp.riskLevel}",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                        Text(
                            "Fee: ${opp.platformFeePercent}% | API Cost: $${opp.apiCostUsd} | Historical Success: ${(opp.historicalSuccessRate * 100).toInt()}%",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Market Intelligence & Configurable Category Registry", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text("Preserves all 16 legacy categories + 11 Global 2026 earning families (A-K) and 14-point platform audits (${verifications.size}).", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            items(categories, key = { it.id }) { cat ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${cat.displayName} [${cat.groupCode}]", color = if (cat.isLegacyCanonical) EmeraldVerified else ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(cat.subcategoriesCsv, color = TextSecondary, fontSize = 10.sp)
                            Text("Lead Agent: ${cat.primaryAgentRoleId}", color = TextMuted, fontSize = 10.sp)
                        }
                        Switch(checked = cat.isEnabled, onCheckedChange = { onToggleCategory(cat.id, it) })
                    }
                }
            }
        }
    }
}

@Composable
fun AutonomousOpsAndReportsTabContent(
    isReportsTab: Boolean,
    dailyOps: List<DailyOperationRunEntity>,
    jobs: List<ExecutionJobEntity>,
    earnings: List<EarningRecordEntity>,
    reports: List<MoneyMatrixReportEntity>,
    onRunDailyOpsNow: () -> Unit,
    onGenerateReport: (String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isReportsTab) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Automated Daily Operations Engine", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text("Runs rate-limited daily opportunity discovery, platform verification, rejected work detection, ranking refresh, and reconciliation.", color = TextSecondary, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onRunDailyOpsNow,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.fillMaxWidth().testTag("run_daily_ops_now_btn")
                        ) {
                            Text("Execute Daily Operations Sweep Now", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
            items(dailyOps, key = { it.id }) { run ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Daily Sweep • ${run.runDateLabel}", color = ElectricCyan, fontWeight = FontWeight.Bold)
                            ConfidenceBadge(run.status)
                        }
                        Text("Opps: ${run.opportunitiesDiscovered} | Verified: ${run.platformsReverified} | Active Jobs: ${run.activeJobsMonitored} | Rejected: ${run.rejectedWorkDetected}", color = TextSecondary, fontSize = 11.sp)
                        Text("Next Actions: ${run.recommendedNextActions}", color = EmeraldVerified, fontSize = 10.sp)
                    }
                }
            }
        } else {
            val verifiedTotal = earnings.filter { it.verificationStatus == "VERIFIED" }.sumOf { it.amountUsd }
            val completedJobs = jobs.count { it.stage in setOf("CLIENT_APPROVED", "EARNING_RECORDED", "RECONCILED") }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Global Earning & Conversion Reports", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text("Real Verified Earnings: $${String.format("%.2f", verifiedTotal)} | Completed Pipeline Jobs: $completedJobs / ${jobs.size}", color = EmeraldVerified, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onGenerateReport("DAILY") }, colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)) {
                            Text("Generate New Audit Snapshot", fontSize = 11.sp)
                        }
                    }
                }
            }
            items(reports, key = { it.id }) { r ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${r.title} (${r.reportType})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Net: $${String.format("%.2f", r.totalNetUsd)} (Rs. ${String.format("%.0f", r.totalPkr)})", color = EmeraldVerified, fontSize = 11.sp)
                        Text(r.executiveSummary, color = TextPrimary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConfidenceBadge(label: String) {
    val (bg, fg) = when (label) {
        "VERIFIED_OFFICIAL", "PASSED_ORIGINAL", "COMPLIANT", "COMPLETED", "EARNING_RECORDED", "RECONCILED", "PUBLISHED" -> Pair(Color(0xFF003822), EmeraldVerified)
        "OFFICIAL_INFORMATION_AVAILABLE", "DELIVERABLE_PREPARED", "QA_PASSED", "SCRIPT_DRAFTED" -> Pair(Color(0xFF003344), ElectricCyan)
        "ELIGIBILITY_REQUIRES_CHECK", "AWAITING_HUMAN_APPROVAL", "AWAITING_APPROVAL", "PENDING" -> Pair(Color(0xFF3E2D00), AmberWarning)
        "SUSPICIOUS", "REJECTED", "FLAGGED" -> Pair(Color(0xFF44000D), CrimsonAlert)
        else -> Pair(MidnightNavy, TextSecondary)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(label, color = fg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VerifyPlatformDialog(
    defaultCountry: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Boolean, String, String, String, Double, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var country by remember { mutableStateOf(defaultCountry) }
    var work by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var rails by remember { mutableStateOf("PAYONEER,PAKISTAN_BANK_IBAN") }
    var terms by remember { mutableStateOf("") }
    var upfrontFee by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("14-Point Platform Verification", color = ElectricCyan, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Platform Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Official HTTPS URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country Code (PK/US/UK)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = work, onValueChange = { work = it }, label = { Text("Available Work") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Required Skills") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rails, onValueChange = { rails = it }, label = { Text("Verified Payment Methods CSV") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Terms & Automation Policy") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Demands upfront deposit/fee?", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Switch(checked = upfrontFee, onCheckedChange = { upfrontFee = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (name.isNotBlank() && url.isNotBlank()) {
                                onSubmit(name, url, country, true, work, skills, rails, 10.0, "Verify official schedule", "Net monthly/weekly", terms, upfrontFee)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                    ) { Text("Probe & Verify", color = ObsidianBlack) }
                }
            }
        }
    }
}

@Composable
private fun StageWorkDialog(
    opp: DiscoveredOpportunityEntity,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("Execute: ${opp.subcategory.substringBefore(",")}") }
    var hours by remember { mutableStateOf(opp.estimatedHours.toString()) }
    var apiCost by remember { mutableStateOf("0.00") }
    var deliverable by remember { mutableStateOf("Draft deliverable / proposal ready for human QA approval.") }

    Dialog(onDismissRequest = onDismiss) {
        Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stage Work on ${opp.platformName}", color = ElectricCyan, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Job / Deliverable Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Estimated Hours") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = apiCost, onValueChange = { apiCost = it }, label = { Text("Estimated API Cost (USD)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = deliverable, onValueChange = { deliverable = it }, label = { Text("Deliverable Notes") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            onConfirm(title, hours.toDoubleOrNull() ?: 1.0, apiCost.toDoubleOrNull() ?: 0.0, deliverable)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                    ) { Text("Stage Job", color = ObsidianBlack) }
                }
            }
        }
    }
}
