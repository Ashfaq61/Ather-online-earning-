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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.moneymatrix.data.V3AgencyProjectEntity
import com.example.moneymatrix.data.V3AgentMarketplaceJobEntity
import com.example.moneymatrix.data.V3ApiCustomerKeyEntity
import com.example.moneymatrix.data.V3ApiProductEntity
import com.example.moneymatrix.data.V3CrmDealEntity
import com.example.moneymatrix.data.V3CryptoLedgerEntity
import com.example.moneymatrix.data.V3FinancialLegalRecordEntity
import com.example.moneymatrix.data.V3MediaLicensingAssetEntity
import com.example.moneymatrix.data.V3OpportunityHuntEntity
import com.example.moneymatrix.data.V3SoftwareProductEntity
import com.example.moneymatrix.data.V3SupportDeskAccountEntity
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

enum class BusinessV3Tab(val label: String, val testTag: String) {
    AGENT_MARKETPLACES("Agent Markets", "mm_v3_tab_agent_markets"),
    CRYPTO_LEDGER("Crypto Ledger", "mm_v3_tab_crypto_ledger"),
    API_FACTORY("API Factory", "mm_v3_tab_api_factory"),
    SOFTWARE_FACTORY("Software Factory", "mm_v3_tab_software_factory"),
    LOCAL_AGENCY("Local Agency", "mm_v3_tab_local_agency"),
    MEDIA_LICENSING("Media Licensing", "mm_v3_tab_media_licensing"),
    SUPPORT_DESK("Support Desk", "mm_v3_tab_support_desk"),
    SALES_CRM("Sales & CRM", "mm_v3_tab_sales_crm"),
    FINANCE_LEGAL("Finance & Tax", "mm_v3_tab_finance_legal"),
    OPPORTUNITY_HUNTER("Opportunity Hunter", "mm_v3_tab_opportunity_hunter")
}

@Composable
fun V3AgentMarketplacesTabContent(
    jobs: List<V3AgentMarketplaceJobEntity>,
    onSubmitJob: (String, String, String, String, String, Double, Double, String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("AI Agent Work Marketplaces", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Atto Marketplace, Execution Market, TaskMarket, Algora & Superteam Earn. Authorized submissions require CEO approval; crypto stays isolated from PKR income.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { showCreate = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                        modifier = Modifier.testTag("v3_new_marketplace_job_btn")
                    ) {
                        Text("Queue Authorized Job", fontSize = 12.sp)
                    }
                }
            }
        }
        items(jobs, key = { it.id }) { j ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = SolidColor(BorderGlow))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${j.marketplaceName} • ${j.settlementAsset}", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(j.deliverableStatus, color = if (j.isCryptoSettlement) AmberWarning else EmeraldVerified, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(j.jobTitle, color = TextPrimary, fontSize = 12.sp)
                    Text("Budget: $${String.format("%.2f", j.budgetAmount)} | Est Fee: $${String.format("%.2f", j.estimatedFeeUsd)} | Risk: ${j.riskControlStatus}", color = TextSecondary, fontSize = 10.sp)
                    Text("Counts as Settled PKR Cash: ${j.countsAsSettledPkrIncome} | Agent: ${j.assignedAgentRoleId}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
    if (showCreate) {
        var market by remember { mutableStateOf("Algora") }
        var url by remember { mutableStateOf("https://algora.io/bounties") }
        var title by remember { mutableStateOf("") }
        var asset by remember { mutableStateOf("USD_FIAT") }
        var budget by remember { mutableStateOf("100") }
        var wallet by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showCreate = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stage Agent Marketplace Work", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = market, onValueChange = { market = it }, label = { Text("Marketplace") })
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Official URL") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Deliverable Title") })
                    OutlinedTextField(value = asset, onValueChange = { asset = it }, label = { Text("Asset (USD_FIAT / USDC_CRYPTO)") })
                    OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Budget USD") })
                    OutlinedTextField(value = wallet, onValueChange = { wallet = it }, label = { Text("Segregated Wallet Ref (if Crypto)") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showCreate = false }) { Text("Cancel") }
                        Button(onClick = {
                            onSubmitJob(market, url, title, "AGENT_WORK", asset, budget.toDoubleOrNull() ?: 0.0, 5.0, wallet)
                            showCreate = false
                        }) { Text("Queue Approval") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3CryptoLedgerTabContent(
    entries: List<V3CryptoLedgerEntity>,
    onRecordCrypto: (String, String, String, String, String, Double, Double, Double, String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    val unconvertedUsd = entries.filter { !it.countsAsSettledCashIncome }.sumOf { it.estimatedUsdAtReceipt }
    val settledPkr = entries.filter { it.countsAsSettledCashIncome }.sumOf { it.convertedSettledPkr }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Segregated Crypto Wallet & Risk Ledger", color = AmberWarning, fontWeight = FontWeight.Bold)
                    Text("Unconverted Crypto Hold: $${String.format("%.2f", unconvertedUsd)} (Excluded from PKR Cash)", color = AmberWarning, fontSize = 11.sp)
                    Text("Converted & Bank Settled: Rs. ${String.format("%.0f", settledPkr)}", color = EmeraldVerified, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { showAdd = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                        modifier = Modifier.testTag("v3_record_crypto_btn")
                    ) {
                        Text("Log Crypto Receipt / Bank Conversion", fontSize = 12.sp)
                    }
                }
            }
        }
        items(entries, key = { it.id }) { c ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Text("${c.tokenAmount} ${c.assetSymbol} on ${c.networkChain} (${c.walletLabel})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Risk: ${c.riskFlag} | Counts as Cash: ${c.countsAsSettledCashIncome}", color = if (c.countsAsSettledCashIncome) EmeraldVerified else AmberWarning, fontSize = 11.sp)
                    Text("Tx: ${c.txHash} | Bank Ref: ${c.bankSettlementRef.ifBlank { "Pending conversion" }}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
    if (showAdd) {
        var wallet by remember { mutableStateOf("Treasury-USDC-Vault") }
        var chain by remember { mutableStateOf("SOLANA") }
        var symbol by remember { mutableStateOf("USDC") }
        var txHash by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("50") }
        var convertUsd by remember { mutableStateOf("0") }
        var bankRef by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record Crypto Transaction", color = AmberWarning, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = wallet, onValueChange = { wallet = it }, label = { Text("Segregated Wallet Label") })
                    OutlinedTextField(value = chain, onValueChange = { chain = it }, label = { Text("Chain (SOLANA/BASE/ETH)") })
                    OutlinedTextField(value = symbol, onValueChange = { symbol = it }, label = { Text("Asset Symbol") })
                    OutlinedTextField(value = txHash, onValueChange = { txHash = it }, label = { Text("On-Chain Tx Hash") })
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Token Amount & USD Value") })
                    OutlinedTextField(value = convertUsd, onValueChange = { convertUsd = it }, label = { Text("Converted Fiat USD (0 if held)") })
                    OutlinedTextField(value = bankRef, onValueChange = { bankRef = it }, label = { Text("Bank Settlement Ref (Required for Cash)") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            val amt = amount.toDoubleOrNull() ?: 0.0
                            onRecordCrypto(wallet, chain, symbol, "v3_mkt_superteam", txHash, amt, amt, convertUsd.toDoubleOrNull() ?: 0.0, bankRef)
                            showAdd = false
                        }) { Text("Save Ledger") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3ApiBusinessFactoryTabContent(
    products: List<V3ApiProductEntity>,
    keys: List<V3ApiCustomerKeyEntity>,
    onIssueKeyAndMeter: (String, String, String, Int, Int, String) -> Unit,
    onRequestGoLive: (String) -> Unit
) {
    var selectedProduct by remember { mutableStateOf<V3ApiProductEntity?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("API Business Factory (8 Commercial Endpoints)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Urdu translation, STT, TTS, Image processing, Document extraction, AI research, Business automation & Dev productivity APIs with RPM limits, metering & masked keys.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(products, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(p.apiName, color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(p.apiStatus, color = EmeraldVerified, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${p.endpointSlug} | $${p.monthlySubscriptionUsd}/mo + $${p.perCallCostUsd}/call | ${p.rateLimitPerMinute} RPM", color = TextSecondary, fontSize = 10.sp)
                    Text("Calls Metered: ${p.callsMeteredThisCycle}/${p.monthlyQuotaCalls} | Keys: ${p.issuedKeysCount} | Billed: $${String.format("%.2f", p.billedRevenueUsd)}", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { selectedProduct = p }) { Text("Issue Metered Key", fontSize = 11.sp) }
                        OutlinedButton(onClick = { onRequestGoLive(p.id) }) { Text("Go-Live Approval", fontSize = 11.sp) }
                    }
                }
            }
        }
        if (keys.isNotEmpty()) {
            item {
                Text("Issued Customer API Keys (${keys.size})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            items(keys, key = { it.id }) { k ->
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                    Column(Modifier.padding(10.dp)) {
                        Text("${k.customerName} — ${k.keyPreviewMasked}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("Plan: ${k.subscriptionPlan} | Limit: ${k.rateLimitRpm} RPM | Calls: ${k.callsUsed} | Invoice: ${k.invoiceStatus} ($${String.format("%.2f", k.invoiceAmountUsd)})", color = TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
    selectedProduct?.let { prod ->
        var customer by remember { mutableStateOf("") }
        var rpm by remember { mutableStateOf(prod.rateLimitPerMinute.toString()) }
        var calls by remember { mutableStateOf("25") }
        var bankRef by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { selectedProduct = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Issue Key & Meter Usage: ${prod.endpointSlug}", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Verified Customer Name") })
                    OutlinedTextField(value = rpm, onValueChange = { rpm = it }, label = { Text("Rate Limit (RPM)") })
                    OutlinedTextField(value = calls, onValueChange = { calls = it }, label = { Text("API Calls Metered") })
                    OutlinedTextField(value = bankRef, onValueChange = { bankRef = it }, label = { Text("Bank Settlement Ref (blank = OPEN invoice)") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { selectedProduct = null }) { Text("Cancel") }
                        Button(onClick = {
                            onIssueKeyAndMeter(prod.id, customer, "SUBSCRIPTION", rpm.toIntOrNull() ?: 60, calls.toIntOrNull() ?: 0, bankRef)
                            selectedProduct = null
                        }) { Text("Issue Key") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3SoftwareFactoryTabContent(
    products: List<V3SoftwareProductEntity>,
    onAdvanceRelease: (String, String, String, Boolean, String, Boolean) -> Unit
) {
    var editing by remember { mutableStateOf<V3SoftwareProductEntity?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Software Product Factory", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Chrome extensions, Android utilities, WordPress plugins & SaaS. Automated tests + docs must pass before CEO release approval.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(products, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.productName} v${p.versionSemver}", color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(p.releaseStage, color = EmeraldVerified, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${p.productFormFactor} | Tests Passed=${p.automatedTestsPassed} | Docs=${p.documentationReady}", color = TextSecondary, fontSize = 10.sp)
                    Text("Summary: ${p.testsPassSummary} | Licenses=${p.activeLicensesCount} | Sales=$${String.format("%.2f", p.verifiedSalesUsd)}", color = TextMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { editing = p }) { Text("Run Release Gate / SemVer", fontSize = 11.sp) }
                }
            }
        }
    }
    editing?.let { sw ->
        var semver by remember { mutableStateOf(sw.versionSemver) }
        var testsOk by remember { mutableStateOf(sw.automatedTestsPassed) }
        var docsOk by remember { mutableStateOf(sw.documentationReady) }
        var summary by remember { mutableStateOf(sw.testsPassSummary) }
        Dialog(onDismissRequest = { editing = null }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Release Quality Gate", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = semver, onValueChange = { semver = it }, label = { Text("SemVer (e.g. 1.0.1)") })
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Test Suite Output") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = testsOk, onCheckedChange = { testsOk = it })
                        Text("Automated tests passed", color = TextPrimary, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = docsOk, onCheckedChange = { docsOk = it })
                        Text("Documentation & license ready", color = TextPrimary, fontSize = 12.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editing = null }) { Text("Cancel") }
                        Button(onClick = {
                            onAdvanceRelease(sw.id, "PUBLISHED", semver, testsOk, summary, docsOk)
                            editing = null
                        }) { Text("Queue Release") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3LocalBusinessAgencyTabContent(
    projects: List<V3AgencyProjectEntity>,
    onCreateProject: (String, String, String, Double, Double, Boolean) -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Pakistan & International Business Agency", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Websites, E-Commerce, WhatsApp Business, Appointment & Inventory systems, CRM, AI Support & Digital Marketing.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showNew = true }, modifier = Modifier.testTag("v3_new_agency_quote_btn")) {
                        Text("Create Client Quote / Contract", fontSize = 12.sp)
                    }
                }
            }
        }
        items(projects, key = { it.id }) { a ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${a.quotationNumber} (${a.marketRegion})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(a.projectStage, color = EmeraldVerified, fontSize = 11.sp)
                    }
                    Text(a.clientName, color = TextPrimary, fontSize = 12.sp)
                    Text("Offering: ${a.serviceOffering} | Quote: $${a.quotedAmountUsd} | Maintenance: $${a.maintenancePlanMonthlyUsd}/mo", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
    if (showNew) {
        var client by remember { mutableStateOf("") }
        var region by remember { mutableStateOf("PK") }
        var offering by remember { mutableStateOf("WHATSAPP_BUSINESS") }
        var quote by remember { mutableStateOf("280") }
        var monthly by remember { mutableStateOf("40") }
        Dialog(onDismissRequest = { showNew = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New Agency Quotation", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Verified Client Business") })
                    OutlinedTextField(value = region, onValueChange = { region = it }, label = { Text("Market (PK / INTL)") })
                    OutlinedTextField(value = offering, onValueChange = { offering = it }, label = { Text("Service Offering") })
                    OutlinedTextField(value = quote, onValueChange = { quote = it }, label = { Text("Quotation USD") })
                    OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("Monthly Retainer USD") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showNew = false }) { Text("Cancel") }
                        Button(onClick = {
                            onCreateProject(client, region, offering, quote.toDoubleOrNull() ?: 0.0, monthly.toDoubleOrNull() ?: 0.0, true)
                            showNew = false
                        }) { Text("Queue Contract") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3MediaLicensingTabContent(
    assets: List<V3MediaLicensingAssetEntity>,
    onQueueAsset: (String, String, String, String, Boolean, Boolean, Boolean, Double) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Data & Media Licensing Vault", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Original Urdu audio, licensed photos/video, educational datasets & templates with SHA-256 provenance. Blocks PII and unauthorized copyright.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showAdd = true }, modifier = Modifier.testTag("v3_new_media_asset_btn")) {
                        Text("Submit Original Asset for Provenance Check", fontSize = 12.sp)
                    }
                }
            }
        }
        items(assets, key = { it.id }) { m ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Text("${m.assetTitle} (${m.mediaType})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Origin: ${m.creatorOriginNote}", color = TextPrimary, fontSize = 11.sp)
                    Text("Provenance: ${m.provenanceRecordHash.take(16)}... | PII Safe=${m.containsNoUnauthorizedPii} | Clear=${m.copyrightClearVerified}", color = TextSecondary, fontSize = 10.sp)
                    Text("Status: ${m.catalogStatus} | License: $${m.pricePerLicenseUsd} | Sold: ${m.licensesSoldCount}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var mediaType by remember { mutableStateOf("URDU_AUDIO") }
        var origin by remember { mutableStateOf("Original studio recording with signed speaker release") }
        var price by remember { mutableStateOf("25") }
        var clear by remember { mutableStateOf(true) }
        var noPii by remember { mutableStateOf(true) }
        var consent by remember { mutableStateOf(true) }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Submit Licensed Media / Dataset", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Asset Title") })
                    OutlinedTextField(value = mediaType, onValueChange = { mediaType = it }, label = { Text("Type (URDU_AUDIO / EDUCATIONAL_DATASET / TEMPLATE)") })
                    OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Ownership & Origin Proof") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price per License USD") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clear && noPii && consent, onCheckedChange = { clear = it; noPii = it; consent = it })
                        Text("Copyright clear, zero PII & signed consent", color = TextPrimary, fontSize = 11.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            onQueueAsset(title, mediaType, origin, "ROYALTY_FREE_COMMERCIAL", clear, noPii, consent, price.toDoubleOrNull() ?: 15.0)
                            showAdd = false
                        }) { Text("Validate & Queue") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3MultilingualSupportTabContent(
    desks: List<V3SupportDeskAccountEntity>,
    onOnboardDesk: (String, String, Double, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Multilingual Customer Support Business", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Urdu, English & Roman Urdu support across Chat, Email, Order Tracking, FAQ Automation & Tickets with scoped customer privacy.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showAdd = true }, modifier = Modifier.testTag("v3_new_support_desk_btn")) {
                        Text("Onboard Client Support Desk", fontSize = 12.sp)
                    }
                }
            }
        }
        items(desks, key = { it.id }) { d ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Text(d.clientBusinessName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Languages: ${d.supportedLanguagesCsv} | Channels: ${d.channelsCsv}", color = TextPrimary, fontSize = 11.sp)
                    Text("Retainer: $${d.monthlyRetainerUsd}/mo | Privacy Consent=${d.privacyConsentVerified} | Status=${d.serviceStatus}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
    if (showAdd) {
        var client by remember { mutableStateOf("") }
        var langs by remember { mutableStateOf("Urdu,English,Roman Urdu") }
        var retainer by remember { mutableStateOf("200") }
        var consent by remember { mutableStateOf(true) }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Onboard Support Account", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Client Business Name") })
                    OutlinedTextField(value = langs, onValueChange = { langs = it }, label = { Text("Languages") })
                    OutlinedTextField(value = retainer, onValueChange = { retainer = it }, label = { Text("Monthly Retainer USD") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = consent, onCheckedChange = { consent = it })
                        Text("Approved data access & customer privacy scope", color = TextPrimary, fontSize = 11.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            onOnboardDesk(client, langs, retainer.toDoubleOrNull() ?: 0.0, consent)
                            showAdd = false
                        }) { Text("Submit") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3SalesCrmTabContent(
    deals: List<V3CrmDealEntity>,
    onAdvanceDeal: (String, String, String, String, Double, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Business Sales & CRM Pipeline", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Leads, quotes, contracts, invoices, follow-ups, subscriptions & disputes. Binding agreements strictly require human CEO approval.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showAdd = true }, modifier = Modifier.testTag("v3_new_crm_deal_btn")) {
                        Text("Log Lead / Contract Gate", fontSize = 12.sp)
                    }
                }
            }
        }
        items(deals, key = { it.id }) { d ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(d.clientName, color = ElectricCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(d.pipelineStage, color = if (d.contractApprovedByHuman) EmeraldVerified else AmberWarning, fontSize = 11.sp)
                    }
                    Text("${d.dealTitle} | Quote: $${d.quotationUsd} | Channel: ${d.contactChannel}", color = TextPrimary, fontSize = 11.sp)
                    Text("Contract Human Approved=${d.contractApprovedByHuman} | Notes: ${d.notes}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
    if (showAdd) {
        var client by remember { mutableStateOf("") }
        var channel by remember { mutableStateOf("Direct Email") }
        var title by remember { mutableStateOf("") }
        var stage by remember { mutableStateOf("CONTRACT_PENDING_APPROVAL") }
        var quote by remember { mutableStateOf("350") }
        var approved by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CRM Pipeline Entry", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text("Client Name") })
                    OutlinedTextField(value = channel, onValueChange = { channel = it }, label = { Text("Channel") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Deal Title") })
                    OutlinedTextField(value = stage, onValueChange = { stage = it }, label = { Text("Stage") })
                    OutlinedTextField(value = quote, onValueChange = { quote = it }, label = { Text("Quotation USD") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = approved, onCheckedChange = { approved = it })
                        Text("Human CEO binding contract approval", color = TextPrimary, fontSize = 11.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            onAdvanceDeal(client, channel, title, stage, quote.toDoubleOrNull() ?: 0.0, approved)
                            showAdd = false
                        }) { Text("Save Deal") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3FinanceLegalTabContent(
    records: List<V3FinancialLegalRecordEntity>,
    onRecordEntry: (String, String, String, String, String, Double) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    val settledPkr = records.filter { it.countsAsSettledPkrIncome }.sumOf { it.settledPkrAmount }
    val blockedNonCash = records.filter { !it.countsAsSettledPkrIncome && it.originalAmount > 0.0 }.sumOf { it.originalAmount }
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Financial, Tax, P&L & Legal Compliance", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Settled PKR Income: Rs. ${String.format("%.0f", settledPkr)} | Excluded Grants/Credits/Crypto: $${String.format("%.2f", blockedNonCash)}", color = EmeraldVerified, fontSize = 11.sp)
                    Text("Never counts grants, promo credits, or unconverted crypto as settled PKR income.", color = AmberWarning, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { showAdd = true }, modifier = Modifier.testTag("v3_new_finance_record_btn")) {
                        Text("Record Tax / Expense / Settlement", fontSize = 12.sp)
                    }
                }
            }
        }
        items(records, key = { it.id }) { f ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${f.recordCategory} (${f.countryCode})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(f.status, color = if (f.countsAsSettledPkrIncome) EmeraldVerified else AmberWarning, fontSize = 11.sp)
                    }
                    Text(f.title, color = TextPrimary, fontSize = 11.sp)
                    Text("Asset: ${f.sourceAssetType} | $${f.originalAmount} | Settled PKR: Rs. ${String.format("%.0f", f.settledPkrAmount)} | Tax Due: $${String.format("%.2f", f.taxDueUsd)}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
    if (showAdd) {
        var category by remember { mutableStateOf("BUSINESS_EXPENSE") }
        var title by remember { mutableStateOf("") }
        var ref by remember { mutableStateOf("") }
        var assetType by remember { mutableStateOf("FIAT_BANK_SETTLED") }
        var amount by remember { mutableStateOf("25") }
        Dialog(onDismissRequest = { showAdd = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ObsidianBlack)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record Finance / Tax Entry", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (BUSINESS_EXPENSE / INVOICE_RECORD)") })
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") })
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Bank / PRC Reference") })
                    OutlinedTextField(value = assetType, onValueChange = { assetType = it }, label = { Text("Asset (FIAT_BANK_SETTLED / PROMO_CREDIT / CRYPTO_UNCONVERTED)") })
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount USD") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAdd = false }) { Text("Cancel") }
                        Button(onClick = {
                            onRecordEntry(category, "PK", title, ref, assetType, amount.toDoubleOrNull() ?: 0.0)
                            showAdd = false
                        }) { Text("Save Entry") }
                    }
                }
            }
        }
    }
}

@Composable
fun V3OpportunityHunterTabContent(
    hunts: List<V3OpportunityHuntEntity>,
    onRunHunterSweep: () -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Permanent Opportunity Hunter & Autonomous CEO Review", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Continuously searches official sites, GitHub, Hugging Face, marketplaces & local contracts. Evaluates P&L margins and prioritizes winning tracks.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onRunHunterSweep,
                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                        modifier = Modifier.testTag("v3_run_opportunity_hunter_btn")
                    ) {
                        Text("Run Hunter Sweep & CEO P&L Audit", fontSize = 12.sp)
                    }
                }
            }
        }
        items(hunts, key = { it.id }) { h ->
            Card(colors = CardDefaults.cardColors(containerColor = DeepSlate)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${h.platformOrSource} (${h.hunterChannel})", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(h.integrationStatus, color = if (h.verifiedAuthentic) EmeraldVerified else AmberWarning, fontSize = 11.sp)
                    }
                    Text(h.title, color = TextPrimary, fontSize = 12.sp)
                    Text("Eligibility: ${h.countryEligibility} | Margin Est: $${h.estimatedMarginUsd}", color = TextSecondary, fontSize = 10.sp)
                    Text("Evidence: ${h.paymentEvidence}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
}
