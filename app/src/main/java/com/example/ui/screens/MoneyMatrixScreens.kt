package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.moneymatrix.data.MoneyMatrixAccountEntity
import com.example.moneymatrix.data.MoneyMatrixAdTaskEntity
import com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity
import com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity
import com.example.moneymatrix.data.MoneyMatrixReportEntity
import com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity
import com.example.moneymatrix.engine.GlobalCountryEngine
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator.MoneyMatrixAgentSpec
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanMuted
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

enum class MoneyMatrixSection(val label: String, val testTag: String) {
    OVERVIEW("Overview & KPI", "mm_section_overview"),
    DRAMA("Drama Watching", "mm_section_drama"),
    ADS("Ads & Offers", "mm_section_ads"),
    REVIEWS("Reviews & Testing", "mm_section_reviews"),
    SURVEYS("Surveys & Tasks", "mm_section_surveys"),
    TESTING("App Usability", "mm_section_testing"),
    PLATFORMS("Global Platforms (16)", "mm_section_platforms"),
    WORKFORCE("AI Workforce (15)", "mm_section_workforce"),
    ACCOUNTS("Account Vault", "mm_section_accounts"),
    PAYMENTS("Payments & Raast", "mm_section_payments"),
    PROFIT("Profit Analytics", "mm_section_profit"),
    INTEGRITY("Scam Defense", "mm_section_integrity"),
    AUTOMATION("Automation Cycles", "mm_section_automation"),
    CEO_CENTER("CEO Briefings", "mm_section_ceo")
}

@Composable
fun MoneyMatrixScreen(
    dramaTasks: List<MoneyMatrixDramaTaskEntity>,
    adTasks: List<MoneyMatrixAdTaskEntity>,
    reviewOpportunities: List<MoneyMatrixReviewOpportunityEntity>,
    globalPlatforms: List<MoneyMatrixGlobalPlatformEntity>,
    accounts: List<MoneyMatrixAccountEntity>,
    reports: List<MoneyMatrixReportEntity>,
    specialists: List<MoneyMatrixAgentSpec>,
    onRecordDramaProgress: (String, Int) -> Unit,
    onConfirmDramaCredit: (String) -> Unit,
    onCompleteAdTask: (String) -> Unit,
    onUpdateAdPlatformStatus: (String, String, String) -> Unit,
    onDraftReviewOutline: (String, String) -> Unit,
    onUpdateReviewStatus: (String, String) -> Unit,
    onRegisterPlatform: (MoneyMatrixGlobalPlatformEntity) -> Unit,
    onRegisterAccount: (String, String, String, String, String, String) -> Unit,
    onRequestKycApproval: (String, String, String) -> Unit,
    onRequestWithdrawalApproval: (String, Double, String, String) -> Unit,
    onGenerateReport: (String) -> Unit,
    modifier: Modifier = Modifier,
    paymentAccounts: List<com.example.data.local.PaymentAccountEntity> = emptyList(),
    earningRecords: List<com.example.data.local.EarningRecordEntity> = emptyList(),
    withdrawalRequests: List<com.example.data.local.WithdrawalRequestEntity> = emptyList(),
    paymentReceipts: List<com.example.data.local.PaymentReceiptEntity> = emptyList(),
    reconciliationRecords: List<com.example.data.local.ReconciliationRecordEntity> = emptyList(),
    providerConfigs: List<com.example.data.local.PaymentProviderConfigEntity> = emptyList(),
    financialAlerts: List<com.example.data.local.FinancialAlertEntity> = emptyList(),
    doubleEntryLedger: List<com.example.data.local.DoubleEntryLedgerEntity> = emptyList(),
    auditReport: com.example.finance.FinancialAuditReport? = null,
    lastProviderDiagnostic: com.example.finance.ProviderDiagnosticResult? = null,
    csvExportPreview: String? = null,
    pdfExportPath: String? = null,
    onAddPaymentAccount: (String, String, String, String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onEditPaymentAccount: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onVerifyPaymentAccount: (String, Boolean, String) -> Unit = { _, _, _ -> },
    onDeletePaymentAccount: (String) -> Unit = {},
    onSetDefaultPaymentAccount: (String) -> Unit = {},
    onRecordRealEarning: (String, String, String, String, Double, Double, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateEarningStatus: (String, String, String) -> Unit = { _, _, _ -> },
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onStageWithdrawal: (String, com.example.data.local.PaymentAccountEntity, Double) -> Unit = { _, _, _ -> },
    onUpdateWithdrawalStatus: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onExecuteWithdrawalViaProvider: (String) -> Unit = {},
    onRunAudit: () -> Unit = {},
    onRunAutonomousSweep: () -> Unit = {},
    onSaveProviderConfig: (String, String, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onRunProviderDiagnostics: (String) -> Unit = {},
    onExportCsv: () -> Unit = {},
    onExportPdf: (String) -> Unit = {},
    onMarkAlertRead: (String) -> Unit = {},
    onMarkAllAlertsRead: () -> Unit = {},
    onAskFinanceAgent: () -> Unit = {},
    globalCategories: List<com.example.moneymatrix.data.GlobalCategoryEntity> = emptyList(),
    discoveredOpportunities: List<com.example.moneymatrix.data.DiscoveredOpportunityEntity> = emptyList(),
    platformVerifications: List<com.example.moneymatrix.data.PlatformVerificationProfileEntity> = emptyList(),
    executionJobs: List<com.example.moneymatrix.data.ExecutionJobEntity> = emptyList(),
    aiSoftwareVentures: List<com.example.moneymatrix.data.AiSoftwareVentureEntity> = emptyList(),
    contentPipelineItems: List<com.example.moneymatrix.data.ContentPipelineEntity> = emptyList(),
    dailyOperations: List<com.example.moneymatrix.data.DailyOperationRunEntity> = emptyList(),
    onRunGlobalDiscoverySweep: (String, String, String) -> Unit = { _, _, _ -> },
    onVerifyOfficialPlatform: (String, String, String, Boolean, String, String, String, Double, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onStageExecutionJob: (com.example.moneymatrix.data.DiscoveredOpportunityEntity, String, Double, Double, String) -> Unit = { _, _, _, _, _ -> },
    onAdvanceExecutionJob: (String, String, String, String, Double?) -> Unit = { _, _, _, _, _ -> },
    onToggleGlobalCategory: (String, Boolean) -> Unit = { _, _ -> },
    onRecalculateGlobalRankings: (String) -> Unit = {},
    onCreateAiSoftwareVenture: (String, String, String, String, String, Double) -> Unit = { _, _, _, _, _, _ -> },
    onAdvanceSoftwareVenture: (String, String, String, String, String, Double?) -> Unit = { _, _, _, _, _, _ -> },
    onCreateContentPipelineItem: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onAdvanceContentPipelineItem: (String, String, String?, String?, Double?) -> Unit = { _, _, _, _, _ -> },
    onPrepareAccountOnboarding: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRunDailyOperationsNow: () -> Unit = {},
    physicalAiContracts: List<com.example.moneymatrix.data.PhysicalAiCollectionEntity> = emptyList(),
    securityPrograms: List<com.example.moneymatrix.data.SecurityBountyProgramEntity> = emptyList(),
    agentMarketListings: List<com.example.moneymatrix.data.AgentMarketplaceListingEntity> = emptyList(),
    computeGpuNodes: List<com.example.moneymatrix.data.ComputeGpuNodeEntity> = emptyList(),
    gameTestingProjects: List<com.example.moneymatrix.data.GameTestingProjectEntity> = emptyList(),
    openSourceBounties: List<com.example.moneymatrix.data.OpenSourceBountyEntity> = emptyList(),
    grantsAndCredits: List<com.example.moneymatrix.data.GrantAndCreditEntity> = emptyList(),
    socialMonetizationPrograms: List<com.example.moneymatrix.data.SocialMonetizationProgramEntity> = emptyList(),
    onRecordPhysicalAiProgress: (String, Boolean, Boolean, Double, Double, String, Double) -> Unit = { _, _, _, _, _, _, _ -> },
    onPrepareSecurityReport: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onCreateAgentListing: (String, String, String, String, Double) -> Unit = { _, _, _, _, _ -> },
    onEvaluateComputeNode: (String, String, String, String, Int, Int, Double, Double, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onDiscoverGitHubBounties: () -> Unit = {},
    onAdvanceOssBounty: (String, String, Boolean, Boolean, String) -> Unit = { _, _, _, _, _ -> },
    onRegisterGrantOrCredit: (String, String, String, String, Double, String) -> Unit = { _, _, _, _, _, _ -> },
    onEvaluateSocialCompliance: (String, Int, Int, Boolean, Int, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    v3AgentMarketJobs: List<com.example.moneymatrix.data.V3AgentMarketplaceJobEntity> = emptyList(),
    v3CryptoLedger: List<com.example.moneymatrix.data.V3CryptoLedgerEntity> = emptyList(),
    v3ApiProducts: List<com.example.moneymatrix.data.V3ApiProductEntity> = emptyList(),
    v3ApiCustomerKeys: List<com.example.moneymatrix.data.V3ApiCustomerKeyEntity> = emptyList(),
    v3SoftwareProducts: List<com.example.moneymatrix.data.V3SoftwareProductEntity> = emptyList(),
    v3AgencyProjects: List<com.example.moneymatrix.data.V3AgencyProjectEntity> = emptyList(),
    v3MediaLicensing: List<com.example.moneymatrix.data.V3MediaLicensingAssetEntity> = emptyList(),
    v3SupportDesks: List<com.example.moneymatrix.data.V3SupportDeskAccountEntity> = emptyList(),
    v3CrmDeals: List<com.example.moneymatrix.data.V3CrmDealEntity> = emptyList(),
    v3FinancialLegal: List<com.example.moneymatrix.data.V3FinancialLegalRecordEntity> = emptyList(),
    v3OpportunityHunts: List<com.example.moneymatrix.data.V3OpportunityHuntEntity> = emptyList(),
    onSubmitV3MarketplaceJob: (String, String, String, String, String, Double, Double, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onRecordV3CryptoLedger: (String, String, String, String, String, Double, Double, Double, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onIssueV3ApiKeyAndMeter: (String, String, String, Int, Int, String) -> Unit = { _, _, _, _, _, _ -> },
    onRequestV3ApiGoLive: (String) -> Unit = {},
    onAdvanceV3SoftwareRelease: (String, String, String, Boolean, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onCreateV3AgencyProject: (String, String, String, Double, Double, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onQueueV3MediaAsset: (String, String, String, String, Boolean, Boolean, Boolean, Double) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onOnboardV3SupportDesk: (String, String, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onAdvanceV3CrmDeal: (String, String, String, String, Double, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onRecordV3FinancialLegal: (String, String, String, String, String, Double) -> Unit = { _, _, _, _, _, _ -> },
    onRunV3OpportunityHunterAndCeoReview: () -> Unit = {}
) {
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Empire 2026 (15), 1 = Expansion V2 (8), 2 = Core & Treasury (14), 3 = Business V3 (10)
    var selectedSectionIndex by remember { mutableIntStateOf(0) }
    var selectedEmpireTabIndex by remember { mutableIntStateOf(0) }
    var selectedV2TabIndex by remember { mutableIntStateOf(0) }
    var selectedV3TabIndex by remember { mutableIntStateOf(0) }
    val currentSection = MoneyMatrixSection.entries[selectedSectionIndex]
    val currentEmpireTab = GlobalEmpireTab.entries[selectedEmpireTabIndex]
    val currentV2Tab = ExpansionV2Tab.entries[selectedV2TabIndex]
    val currentV3Tab = BusinessV3Tab.entries[selectedV3TabIndex]
    val countryEngine = remember { GlobalCountryEngine() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("money_matrix_screen_root")
    ) {
        // --- Top Header ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightNavy)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "MONEY MATRIX EMPIRE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
                Text(
                    text = "خودکار عالمی کمائی | 15 Specialist AI Agents & 16 Categories",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = { onGenerateReport("DAILY") },
                modifier = Modifier.testTag("mm_generate_report_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh & Audit", tint = ElectricCyan)
            }
        }

        // --- Mode Switcher: Global Empire 2026 (15) vs Expansion V2 (8) vs Core & Payments (14) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MidnightNavy)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                label = { Text("Global Empire 2026 (15)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SovereignViolet),
                modifier = Modifier.testTag("mm_mode_empire_2026")
            )
            FilterChip(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                label = { Text("Expansion V2 (8)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SovereignViolet),
                modifier = Modifier.testTag("mm_mode_expansion_v2")
            )
            FilterChip(
                selected = selectedMode == 2,
                onClick = { selectedMode = 2 },
                label = { Text("Core & Treasury (14)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SovereignViolet),
                modifier = Modifier.testTag("mm_mode_core_14")
            )
            FilterChip(
                selected = selectedMode == 3,
                onClick = { selectedMode = 3 },
                label = { Text("Business V3 (10)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SovereignViolet),
                modifier = Modifier.testTag("mm_mode_business_v3")
            )
        }

        // --- Navigation Tab Row ---
        ScrollableTabRow(
            selectedTabIndex = when (selectedMode) {
                0 -> selectedEmpireTabIndex
                1 -> selectedV2TabIndex
                3 -> selectedV3TabIndex
                else -> selectedSectionIndex
            },
            containerColor = DeepSlate,
            contentColor = ElectricCyan,
            edgePadding = 12.dp
        ) {
            when (selectedMode) {
                0 -> GlobalEmpireTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedEmpireTabIndex == index,
                        onClick = { selectedEmpireTabIndex = index },
                        modifier = Modifier.testTag(tab.testTag),
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selectedEmpireTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedEmpireTabIndex == index) ElectricCyan else TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
                1 -> ExpansionV2Tab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedV2TabIndex == index,
                        onClick = { selectedV2TabIndex = index },
                        modifier = Modifier.testTag(tab.testTag),
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selectedV2TabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedV2TabIndex == index) ElectricCyan else TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
                3 -> BusinessV3Tab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedV3TabIndex == index,
                        onClick = { selectedV3TabIndex = index },
                        modifier = Modifier.testTag(tab.testTag),
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selectedV3TabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedV3TabIndex == index) ElectricCyan else TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
                else -> MoneyMatrixSection.entries.forEachIndexed { index, section ->
                    Tab(
                        selected = selectedSectionIndex == index,
                        onClick = { selectedSectionIndex = index },
                        modifier = Modifier.testTag(section.testTag),
                        text = {
                            Text(
                                text = section.label,
                                fontWeight = if (selectedSectionIndex == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedSectionIndex == index) ElectricCyan else TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
        }

        // --- Body Content of Selected Section ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            if (selectedMode == 0) {
                when (currentEmpireTab) {
                    GlobalEmpireTab.GLOBAL_OPPORTUNITIES -> EmpireOpportunitiesTabContent(
                        title = "Global Opportunities (All Supported Countries)",
                        opportunities = discoveredOpportunities,
                        verifications = platformVerifications,
                        categories = globalCategories,
                        pakistanOnly = false,
                        internationalOnly = false,
                        onRunDiscoverySweep = onRunGlobalDiscoverySweep,
                        onStageJob = onStageExecutionJob,
                        onVerifyPlatform = onVerifyOfficialPlatform
                    )
                    GlobalEmpireTab.PAKISTAN_HUB -> EmpireOpportunitiesTabContent(
                        title = "Pakistan Earning Hub (JazzCash / Easypaisa / Raast / Payoneer)",
                        opportunities = discoveredOpportunities,
                        verifications = platformVerifications,
                        categories = globalCategories,
                        pakistanOnly = true,
                        internationalOnly = false,
                        onRunDiscoverySweep = onRunGlobalDiscoverySweep,
                        onStageJob = onStageExecutionJob,
                        onVerifyPlatform = onVerifyOfficialPlatform
                    )
                    GlobalEmpireTab.INTERNATIONAL_HUB -> EmpireOpportunitiesTabContent(
                        title = "International Earning Hub (US / UK / CA / AU / EU / ME)",
                        opportunities = discoveredOpportunities,
                        verifications = platformVerifications,
                        categories = globalCategories,
                        pakistanOnly = false,
                        internationalOnly = true,
                        onRunDiscoverySweep = onRunGlobalDiscoverySweep,
                        onStageJob = onStageExecutionJob,
                        onVerifyPlatform = onVerifyOfficialPlatform
                    )
                    GlobalEmpireTab.AI_WORK_CENTER -> CategoryWorkExecutionTabContent(
                        tabTitle = "AI Work Center (Urdu/English RLHF, STEM, Eval)",
                        categoryGroups = setOf("A_AI_ANNOTATION", "AI_SERVICES"),
                        opportunities = discoveredOpportunities,
                        jobs = executionJobs,
                        onStageJob = onStageExecutionJob,
                        onAdvanceJob = onAdvanceExecutionJob
                    )
                    GlobalEmpireTab.FREELANCE_CENTER -> CategoryWorkExecutionTabContent(
                        tabTitle = "Freelance & E-Commerce Hub (Fiverr / Upwork / Daraz / Edu)",
                        categoryGroups = setOf("B_FREELANCING", "I_ECOMMERCE", "J_EDUCATION", "K_ADDITIONAL", "FREELANCING"),
                        opportunities = discoveredOpportunities,
                        jobs = executionJobs,
                        onStageJob = onStageExecutionJob,
                        onAdvanceJob = onAdvanceExecutionJob
                    )
                    GlobalEmpireTab.AFFILIATE_BUSINESS -> CategoryWorkExecutionTabContent(
                        tabTitle = "Affiliate Business (PartnerStack / Impact / CJ / Awin)",
                        categoryGroups = setOf("E_AFFILIATE", "AFFILIATE_MARKETING"),
                        opportunities = discoveredOpportunities,
                        jobs = executionJobs,
                        onStageJob = onStageExecutionJob,
                        onAdvanceJob = onAdvanceExecutionJob
                    )
                    GlobalEmpireTab.DIGITAL_PRODUCT_FACTORY -> CategoryWorkExecutionTabContent(
                        tabTitle = "Digital Product Factory (Gumroad / Etsy / Payhip)",
                        categoryGroups = setOf("F_DIGITAL_PRODUCTS", "DIGITAL_PRODUCTS"),
                        opportunities = discoveredOpportunities,
                        jobs = executionJobs,
                        onStageJob = onStageExecutionJob,
                        onAdvanceJob = onAdvanceExecutionJob
                    )
                    GlobalEmpireTab.AI_SOFTWARE_FACTORY -> AiSoftwareFactoryTabContent(
                        ventures = aiSoftwareVentures,
                        onCreateVenture = onCreateAiSoftwareVenture,
                        onAdvanceVenture = onAdvanceSoftwareVenture
                    )
                    GlobalEmpireTab.CONTENT_BUSINESS -> ContentBusinessTabContent(
                        items = contentPipelineItems,
                        onCreateContent = onCreateContentPipelineItem,
                        onAdvanceContent = onAdvanceContentPipelineItem
                    )
                    GlobalEmpireTab.APP_TESTING_CENTER -> CategoryWorkExecutionTabContent(
                        tabTitle = "App, Website & Microtask Center (uTest / DarePK)",
                        categoryGroups = setOf("C_APP_TESTING", "D_MICROTASKS", "APP_TESTING", "WEBSITE_TESTING"),
                        opportunities = discoveredOpportunities,
                        jobs = executionJobs,
                        onStageJob = onStageExecutionJob,
                        onAdvanceJob = onAdvanceExecutionJob
                    )
                    GlobalEmpireTab.ACCOUNT_MANAGER -> AccountManagerEmpireTabContent(
                        accounts = accounts,
                        onPrepareOnboarding = onPrepareAccountOnboarding,
                        onRequestKyc = onRequestKycApproval
                    )
                    GlobalEmpireTab.MARKET_INTELLIGENCE -> MarketAndProfitRankingTabContent(
                        categories = globalCategories,
                        opportunities = discoveredOpportunities,
                        verifications = platformVerifications,
                        isProfitRankingTab = false,
                        onToggleCategory = onToggleGlobalCategory,
                        onRecalculateRanking = onRecalculateGlobalRankings
                    )
                    GlobalEmpireTab.PROFITABILITY_RANKING -> MarketAndProfitRankingTabContent(
                        categories = globalCategories,
                        opportunities = discoveredOpportunities,
                        verifications = platformVerifications,
                        isProfitRankingTab = true,
                        onToggleCategory = onToggleGlobalCategory,
                        onRecalculateRanking = onRecalculateGlobalRankings
                    )
                    GlobalEmpireTab.AUTONOMOUS_OPS -> AutonomousOpsAndReportsTabContent(
                        isReportsTab = false,
                        dailyOps = dailyOperations,
                        jobs = executionJobs,
                        earnings = earningRecords,
                        reports = reports,
                        onRunDailyOpsNow = onRunDailyOperationsNow,
                        onGenerateReport = onGenerateReport
                    )
                    GlobalEmpireTab.EARNING_REPORTS -> AutonomousOpsAndReportsTabContent(
                        isReportsTab = true,
                        dailyOps = dailyOperations,
                        jobs = executionJobs,
                        earnings = earningRecords,
                        reports = reports,
                        onRunDailyOpsNow = onRunDailyOperationsNow,
                        onGenerateReport = onGenerateReport
                    )
                }
            } else if (selectedMode == 1) {
                when (currentV2Tab) {
                    ExpansionV2Tab.PHYSICAL_AI -> PhysicalAiCollectionTabContent(
                        contracts = physicalAiContracts,
                        onRecordProgress = onRecordPhysicalAiProgress
                    )
                    ExpansionV2Tab.CYBERSECURITY -> CybersecurityResearchTabContent(
                        programs = securityPrograms,
                        onPrepareReport = onPrepareSecurityReport
                    )
                    ExpansionV2Tab.AI_MARKETPLACE -> AiAgentMarketplaceTabContent(
                        listings = agentMarketListings,
                        onCreateListing = onCreateAgentListing
                    )
                    ExpansionV2Tab.COMPUTE_GPU -> ComputeGpuRentalTabContent(
                        nodes = computeGpuNodes,
                        onEvaluateNode = onEvaluateComputeNode
                    )
                    ExpansionV2Tab.GAME_TESTING -> GameTestingCenterTabContent(
                        projects = gameTestingProjects
                    )
                    ExpansionV2Tab.OSS_BOUNTIES -> OpenSourceBountiesTabContent(
                        bounties = openSourceBounties,
                        onDiscoverGitHub = onDiscoverGitHubBounties,
                        onAdvanceBounty = onAdvanceOssBounty
                    )
                    ExpansionV2Tab.GRANTS_CREDITS -> GrantsAndCreditsTabContent(
                        grants = grantsAndCredits,
                        onRegisterGrant = onRegisterGrantOrCredit
                    )
                    ExpansionV2Tab.SOCIAL_INTEL -> SocialRevenueIntelTabContent(
                        programs = socialMonetizationPrograms,
                        onEvaluateSocial = onEvaluateSocialCompliance
                    )
                }
            } else if (selectedMode == 3) {
                when (currentV3Tab) {
                    BusinessV3Tab.AGENT_MARKETPLACES -> V3AgentMarketplacesTabContent(
                        jobs = v3AgentMarketJobs,
                        onSubmitJob = onSubmitV3MarketplaceJob
                    )
                    BusinessV3Tab.CRYPTO_LEDGER -> V3CryptoLedgerTabContent(
                        entries = v3CryptoLedger,
                        onRecordCrypto = onRecordV3CryptoLedger
                    )
                    BusinessV3Tab.API_FACTORY -> V3ApiBusinessFactoryTabContent(
                        products = v3ApiProducts,
                        keys = v3ApiCustomerKeys,
                        onIssueKeyAndMeter = onIssueV3ApiKeyAndMeter,
                        onRequestGoLive = onRequestV3ApiGoLive
                    )
                    BusinessV3Tab.SOFTWARE_FACTORY -> V3SoftwareFactoryTabContent(
                        products = v3SoftwareProducts,
                        onAdvanceRelease = onAdvanceV3SoftwareRelease
                    )
                    BusinessV3Tab.LOCAL_AGENCY -> V3LocalBusinessAgencyTabContent(
                        projects = v3AgencyProjects,
                        onCreateProject = onCreateV3AgencyProject
                    )
                    BusinessV3Tab.MEDIA_LICENSING -> V3MediaLicensingTabContent(
                        assets = v3MediaLicensing,
                        onQueueAsset = onQueueV3MediaAsset
                    )
                    BusinessV3Tab.SUPPORT_DESK -> V3MultilingualSupportTabContent(
                        desks = v3SupportDesks,
                        onOnboardDesk = onOnboardV3SupportDesk
                    )
                    BusinessV3Tab.SALES_CRM -> V3SalesCrmTabContent(
                        deals = v3CrmDeals,
                        onAdvanceDeal = onAdvanceV3CrmDeal
                    )
                    BusinessV3Tab.FINANCE_LEGAL -> V3FinanceLegalTabContent(
                        records = v3FinancialLegal,
                        onRecordEntry = onRecordV3FinancialLegal
                    )
                    BusinessV3Tab.OPPORTUNITY_HUNTER -> V3OpportunityHunterTabContent(
                        hunts = v3OpportunityHunts,
                        onRunHunterSweep = onRunV3OpportunityHunterAndCeoReview
                    )
                }
            } else when (currentSection) {
                MoneyMatrixSection.OVERVIEW -> MoneyMatrixOverviewSection(
                    dramaTasks = dramaTasks,
                    adTasks = adTasks,
                    reviewOpps = reviewOpportunities,
                    platforms = globalPlatforms,
                    accounts = accounts,
                    reports = reports,
                    countryEngine = countryEngine
                )
                MoneyMatrixSection.DRAMA -> DramaWatchingSection(
                    tasks = dramaTasks,
                    onRecordProgress = onRecordDramaProgress,
                    onConfirmCredit = onConfirmDramaCredit
                )
                MoneyMatrixSection.ADS -> AdsWatchingSection(
                    tasks = adTasks,
                    onCompleteAd = onCompleteAdTask,
                    onUpdateStatus = onUpdateAdPlatformStatus
                )
                MoneyMatrixSection.REVIEWS -> ReviewsDepartmentSection(
                    opportunities = reviewOpportunities,
                    onDraftOutline = onDraftReviewOutline,
                    onUpdateStatus = onUpdateReviewStatus
                )
                MoneyMatrixSection.SURVEYS -> SurveysAndMicrotasksSection(
                    platforms = globalPlatforms.filter { it.category in listOf("PAID_SURVEYS", "MICROTASKS", "AI_SERVICES") }
                )
                MoneyMatrixSection.TESTING -> AppUsabilitySection(
                    opportunities = reviewOpportunities.filter { it.category in listOf("USABILITY_TESTING", "APP_TESTING", "WEBSITE_TESTING") },
                    onDraftOutline = onDraftReviewOutline
                )
                MoneyMatrixSection.PLATFORMS -> GlobalPlatformsSection(
                    platforms = globalPlatforms,
                    onRegisterPlatform = onRegisterPlatform
                )
                MoneyMatrixSection.WORKFORCE -> SpecialistWorkforceSection(
                    specialists = specialists
                )
                MoneyMatrixSection.ACCOUNTS -> AccountVaultSection(
                    accounts = accounts,
                    onRegisterAccount = onRegisterAccount,
                    onRequestKyc = onRequestKycApproval
                )
                MoneyMatrixSection.PAYMENTS -> MoneyMatrixPaymentEmpirePanel(
                    paymentAccounts = paymentAccounts,
                    earningRecords = earningRecords,
                    withdrawalRequests = withdrawalRequests,
                    paymentReceipts = paymentReceipts,
                    reconciliationRecords = reconciliationRecords,
                    providerConfigs = providerConfigs,
                    financialAlerts = financialAlerts,
                    doubleEntryLedger = doubleEntryLedger,
                    specialists = specialists,
                    auditReport = auditReport,
                    lastProviderDiagnostic = lastProviderDiagnostic,
                    csvExportPreview = csvExportPreview,
                    pdfExportPath = pdfExportPath,
                    onAddPaymentAccount = onAddPaymentAccount,
                    onEditPaymentAccount = onEditPaymentAccount,
                    onVerifyPaymentAccount = onVerifyPaymentAccount,
                    onDeletePaymentAccount = onDeletePaymentAccount,
                    onSetDefaultPaymentAccount = onSetDefaultPaymentAccount,
                    onRecordEarning = onRecordRealEarning,
                    onUpdateEarningStatus = onUpdateEarningStatus,
                    onUploadReceipt = onUploadReceipt,
                    onStageWithdrawal = onStageWithdrawal,
                    onUpdateWithdrawalStatus = onUpdateWithdrawalStatus,
                    onExecuteWithdrawalViaProvider = onExecuteWithdrawalViaProvider,
                    onRunAudit = onRunAudit,
                    onRunAutonomousSweep = onRunAutonomousSweep,
                    onSaveProviderConfig = onSaveProviderConfig,
                    onRunProviderDiagnostics = onRunProviderDiagnostics,
                    onExportCsv = onExportCsv,
                    onExportPdf = onExportPdf,
                    onMarkAlertRead = onMarkAlertRead,
                    onMarkAllAlertsRead = onMarkAllAlertsRead,
                    onAskFinanceAgent = onAskFinanceAgent
                )
                MoneyMatrixSection.PROFIT -> ProfitAnalyticsSection(
                    reports = reports,
                    platforms = globalPlatforms,
                    countryEngine = countryEngine
                )
                MoneyMatrixSection.INTEGRITY -> ScamDefenseSection(
                    platforms = globalPlatforms.filter { it.legitimacyStatus == "SCAM_ALERT" }
                )
                MoneyMatrixSection.AUTOMATION -> AutomationHistorySection(
                    reports = reports
                )
                MoneyMatrixSection.CEO_CENTER -> CeoBriefingsSection(
                    reports = reports,
                    onGenerateReport = onGenerateReport
                )
            }
        }
    }
}

// ==========================================
// 1. OVERVIEW & KPI SECTION
// ==========================================
@Composable
private fun MoneyMatrixOverviewSection(
    dramaTasks: List<MoneyMatrixDramaTaskEntity>,
    adTasks: List<MoneyMatrixAdTaskEntity>,
    reviewOpps: List<MoneyMatrixReviewOpportunityEntity>,
    platforms: List<MoneyMatrixGlobalPlatformEntity>,
    accounts: List<MoneyMatrixAccountEntity>,
    reports: List<MoneyMatrixReportEntity>,
    countryEngine: GlobalCountryEngine
) {
    val latestReport = reports.firstOrNull()
    val totalGrossUsd = latestReport?.totalGrossUsd ?: 0.0
    val totalNetUsd = latestReport?.totalNetUsd ?: 0.0
    val totalNetPkr = countryEngine.convertToPkr(totalNetUsd, "USD")
    val totalHours = latestReport?.hoursSpent ?: 0.0
    val hourlyUsd = latestReport?.hourlyAverageUsd ?: if (totalHours > 0.0) totalNetUsd / totalHours else 0.0
    val hourlyPkr = countryEngine.convertToPkr(hourlyUsd, "USD")

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_overview_column"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Executive Profit Summary (خلاصۂ منافع)", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total Net Earnings", color = TextSecondary, fontSize = 12.sp)
                            Text("$${String.format("%.2f", totalNetUsd)}", color = EmeraldVerified, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            Text("Rs. ${String.format("%.0f", totalNetPkr)}", color = EmeraldVerified, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Return on Effort (ROE)", color = TextSecondary, fontSize = 12.sp)
                            Text("$${String.format("%.2f", hourlyUsd)}/hr", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Rs. ${String.format("%.0f", hourlyPkr)}/hr", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = BorderGlow)
                    Text(
                        text = latestReport?.executiveSummary ?: "No verified earning records yet. Earnings and payout totals will appear only after real platform work is completed and verified.",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        item {
            Text("Active Operational Pipelines", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricKpiCard(
                    title = "Drama Tasks",
                    value = "${dramaTasks.size}",
                    sub = "${dramaTasks.count { it.status == "CREDITED" }} credited",
                    color = SovereignViolet,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Ad Tasks",
                    value = "${adTasks.size}",
                    sub = "${adTasks.sumOf { it.dailyCompletedCount }} today",
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Review Opps",
                    value = "${reviewOpps.size}",
                    sub = "$${String.format("%.0f", reviewOpps.sumOf { it.compensationUsd })} pool",
                    color = EmeraldVerified,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricKpiCard(
                    title = "Evaluated Platforms",
                    value = "${platforms.size}",
                    sub = "${platforms.count { it.acceptsPakistan }} for Pakistan",
                    color = CyanMuted,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Managed Accounts",
                    value = "${accounts.size}",
                    sub = "Encrypted in Keystore",
                    color = EmeraldVerified,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Quarantined Scams",
                    value = "${platforms.count { it.legitimacyStatus == "SCAM_ALERT" }}",
                    sub = "Blocked & Blacklisted",
                    color = CrimsonAlert,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricKpiCard(
    title: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, color = TextSecondary, fontSize = 11.sp)
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(sub, color = TextMuted, fontSize = 10.sp)
        }
    }
}

// ==========================================
// 2. DRAMA WATCHING DEPARTMENT
// ==========================================
@Composable
private fun DramaWatchingSection(
    tasks: List<MoneyMatrixDramaTaskEntity>,
    onRecordProgress: (String, Int) -> Unit,
    onConfirmCredit: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_drama_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Genuine Entertainment Earning Department", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Strict Anti-Fraud: Zero simulated views or headless browser spoofing. Users watch verified Pakistani (Tamasha, SnackVideo) & Global media to earn real JazzCash/Easypaisa/Points.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        items(tasks, key = { it.id }) { task ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth().testTag("drama_task_${task.id}")
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.platformName, color = ElectricCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        StatusTag(status = task.status)
                    }
                    Text(task.dramaTitle, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(task.episodeTitle, color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))

                    val targetSeconds = task.durationMinutes * 60
                    val progressRatio = if (targetSeconds > 0) task.watchedSeconds.toFloat() / targetSeconds else 0f
                    LinearProgressIndicator(
                        progress = { progressRatio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = ElectricCyan,
                        trackColor = MidnightNavy
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${task.watchedSeconds / 60}m / ${task.durationMinutes}m watched", color = TextMuted, fontSize = 11.sp)
                        Text(
                            text = "${task.rewardAmount} ${task.rewardCurrency} (${task.rewardPoints} coins)",
                            color = EmeraldVerified,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (task.status == "AVAILABLE" || task.status == "IN_PROGRESS") {
                            Button(
                                onClick = { onRecordProgress(task.id, 300) }, // +5 minutes legitimate watch
                                colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                                modifier = Modifier.testTag("record_watch_${task.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Log 5m Watch", fontSize = 12.sp)
                            }
                        } else if (task.status == "WATCHED_AWAITING_CREDIT") {
                            Button(
                                onClick = { onConfirmCredit(task.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified),
                                modifier = Modifier.testTag("confirm_credit_${task.id}")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Confirm Credit", fontSize = 12.sp, color = ObsidianBlack)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. ADS WATCHING DEPARTMENT
// ==========================================
@Composable
private fun AdsWatchingSection(
    tasks: List<MoneyMatrixAdTaskEntity>,
    onCompleteAd: (String) -> Unit,
    onUpdateStatus: (String, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_ads_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(tasks, key = { it.id }) { task ->
            val isScam = task.platformPayingStatus == "STOPPED_PAYING_SCAM"
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isScam) MidnightNavy else DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(if (isScam) CrimsonAlert else BorderGlow)
                ),
                modifier = Modifier.fillMaxWidth().testTag("ad_task_${task.id}")
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.platformName, color = if (isScam) CrimsonAlert else ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(task.adFormat, color = TextMuted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Reward: +$${task.rewardAmountUsd}", color = EmeraldVerified, fontWeight = FontWeight.Bold)
                        Text("Yield: $${String.format("%.3f", task.earningsPerMinuteUsd)}/min", color = TextSecondary, fontSize = 12.sp)
                    }
                    Text(
                        "Daily Limit: ${task.dailyCompletedCount} / ${task.dailyLimitCount} completed",
                        color = if (task.dailyCompletedCount >= task.dailyLimitCount) AmberWarning else TextMuted,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusTag(task.platformPayingStatus)
                        if (!isScam && task.dailyCompletedCount < task.dailyLimitCount) {
                            Button(
                                onClick = { onCompleteAd(task.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                                modifier = Modifier.testTag("complete_ad_${task.id}")
                            ) {
                                Text("Complete ${task.viewingTimeSeconds}s Ad", color = ObsidianBlack, fontSize = 12.sp)
                            }
                        } else if (isScam) {
                            Text("QUARANTINED", color = CrimsonAlert, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        } else {
                            Text("DAILY CAP REACHED", color = AmberWarning, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 4. REVIEWS & TESTING DEPARTMENT
// ==========================================
@Composable
private fun ReviewsDepartmentSection(
    opportunities: List<MoneyMatrixReviewOpportunityEntity>,
    onDraftOutline: (String, String) -> Unit,
    onUpdateStatus: (String, String) -> Unit
) {
    var draftingOppId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_reviews_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(opportunities, key = { it.id }) { opp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth().testTag("review_opp_${opp.id}")
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(opp.platformName, color = ElectricCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        StatusTag(opp.submissionStatus)
                    }
                    Text(opp.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Category: ${opp.category}", color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Compensation: $${String.format("%.2f", opp.compensationUsd)} (${opp.estimatedMinutes}m)", color = EmeraldVerified, fontWeight = FontWeight.Bold)
                        Text("Rate: $${String.format("%.1f", opp.hourlyEquivalentUsd)}/hr", color = ElectricCyan, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Eligibility: ${opp.eligibilityCriteria}", color = TextMuted, fontSize = 11.sp)
                    if (opp.reviewOutline.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = MidnightNavy)) {
                            Text(opp.reviewOutline, modifier = Modifier.padding(8.dp), color = TextPrimary, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        if (opp.submissionStatus == "DISCOVERED") {
                            Button(
                                onClick = { draftingOppId = opp.id },
                                colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                                modifier = Modifier.testTag("draft_outline_${opp.id}")
                            ) {
                                Text("Draft Compliant Outline", fontSize = 12.sp)
                            }
                        } else if (opp.submissionStatus == "OUTLINE_DRAFTED") {
                            Button(
                                onClick = { onUpdateStatus(opp.id, "SUBMITTED") },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                                modifier = Modifier.testTag("submit_review_${opp.id}")
                            ) {
                                Text("Submit for Payment", color = ObsidianBlack, fontSize = 12.sp)
                            }
                        } else if (opp.submissionStatus == "SUBMITTED") {
                            Button(
                                onClick = { onUpdateStatus(opp.id, "APPROVED") },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                            ) {
                                Text("Mark Approved", color = ObsidianBlack, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (draftingOppId != null) {
        val targetId = draftingOppId!!
        val opp = opportunities.firstOrNull { it.id == targetId }
        var prosText by remember { mutableStateOf("Responsive navigation, fast loading") }
        var consText by remember { mutableStateOf("Minor latency during live data refresh") }
        var verdictText by remember { mutableStateOf("Strong functional utility with clean workflow.") }

        Dialog(onDismissRequest = { draftingOppId = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Draft Honest Review Outline", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Incentive disclosure will be appended automatically.", color = TextMuted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prosText,
                        onValueChange = { prosText = it },
                        label = { Text("Strengths / Pros") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = consText,
                        onValueChange = { consText = it },
                        label = { Text("Friction Points / Cons") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = verdictText,
                        onValueChange = { verdictText = it },
                        label = { Text("Honest Verdict") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { draftingOppId = null }) {
                            Text("Cancel", color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                val generated = buildString {
                                    appendLine("### [AUTHENTIC REVIEW OUTLINE]")
                                    appendLine("Strengths: $prosText")
                                    appendLine("Friction Points: $consText")
                                    appendLine("Verdict: $verdictText")
                                    appendLine("MANDATORY DISCLOSURE: Provided as part of paid testing program; reflects honest personal experience.")
                                }
                                onDraftOutline(targetId, generated)
                                draftingOppId = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.testTag("save_draft_outline_btn")
                        ) {
                            Text("Save Outline", color = ObsidianBlack)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. SURVEYS & MICROTASKS SECTION
// ==========================================
@Composable
private fun SurveysAndMicrotasksSection(platforms: List<MoneyMatrixGlobalPlatformEntity>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_surveys_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Surveys, Microtasks & AI RLHF Work", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "High-yield data labeling, RLHF prompt evaluation (Outlier AI), and verified survey panels. Requires honest demographic responses.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(platforms, key = { it.id }) { p ->
            PlatformCardSimple(platform = p)
        }
    }
}

// ==========================================
// 6. APP USABILITY & TESTING SECTION
// ==========================================
@Composable
private fun AppUsabilitySection(
    opportunities: List<MoneyMatrixReviewOpportunityEntity>,
    onDraftOutline: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_testing_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("App Usability & Quality Assurance Sessions", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(
                        "Participate in live user research sessions, exploratory test runs, and test flights. Pays up to $60-$75 per approved session.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
        items(opportunities, key = { it.id }) { opp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(opp.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text(opp.title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("Payout: $${opp.compensationUsd} | Estimated: ${opp.estimatedMinutes} mins", color = EmeraldVerified, fontSize = 12.sp)
                    Text("Criteria: ${opp.eligibilityCriteria}", color = TextMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

// ==========================================
// 7. GLOBAL PLATFORMS DIRECTORY (16 CATEGORIES)
// ==========================================
@Composable
private fun GlobalPlatformsSection(
    platforms: List<MoneyMatrixGlobalPlatformEntity>,
    onRegisterPlatform: (MoneyMatrixGlobalPlatformEntity) -> Unit
) {
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    val categories = listOf("ALL") + platforms.map { it.category }.distinct()
    val filtered = if (selectedCategoryFilter == "ALL") platforms else platforms.filter { it.category == selectedCategoryFilter }

    Column(Modifier.fillMaxSize().testTag("mm_platforms_root")) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryFilter == cat,
                    onClick = { selectedCategoryFilter = cat },
                    label = { Text(cat, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = ObsidianBlack
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlate),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                    modifier = Modifier.fillMaxWidth().testTag("global_plat_${p.id}")
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.name, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            StatusTag(p.legitimacyStatus)
                        }
                        Text("Category: ${p.category} | Countries: ${p.countryAvailabilityCsv}", color = TextSecondary, fontSize = 11.sp)
                        Text("Pakistan Accessible: ${if (p.acceptsPakistan) "YES (پاکستان کے لیے فعال)" else "NO (Global/US Only)"}", color = if (p.acceptsPakistan) EmeraldVerified else AmberWarning, fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Earning Method: ${p.earningMethod}", color = TextPrimary, fontSize = 12.sp)
                        Text("Min Withdrawal: $${p.minWithdrawalUsd} | Payouts: ${p.paymentMethodsCsv}", color = EmeraldVerified, fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Payout Evidence: ${p.actualPayoutEvidence}", color = TextMuted, fontSize = 10.sp)
                        Text("Reviews & Complaints: ${p.userReviewsAndComplaints}", color = TextMuted, fontSize = 10.sp)
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Trust Score: ${p.riskAndScamScore.toInt()}%", color = if (p.riskAndScamScore >= 80) EmeraldVerified else AmberWarning, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("API: ${p.apiAvailability}", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 8. SPECIALIST WORKFORCE (15 AGENTS)
// ==========================================
@Composable
private fun SpecialistWorkforceSection(specialists: List<MoneyMatrixAgentSpec>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_workforce_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(specialists, key = { it.roleId }) { agent ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth().testTag("agent_${agent.roleId}")
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SovereignViolet),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(agent.displayName.take(2).uppercase(), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(agent.displayName, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(agent.department, color = TextSecondary, fontSize = 11.sp)
                        Text(agent.primaryMandate, color = TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
                    }
                    StatusTag("AUTONOMOUS")
                }
            }
        }
    }
}

// ==========================================
// 9. ACCOUNT VAULT SECTION
// ==========================================
@Composable
private fun AccountVaultSection(
    accounts: List<MoneyMatrixAccountEntity>,
    onRegisterAccount: (String, String, String, String, String, String) -> Unit,
    onRequestKyc: (String, String, String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().testTag("mm_accounts_root")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Encrypted Credential Vault", color = ElectricCyan, fontWeight = FontWeight.Bold)
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                modifier = Modifier.testTag("add_account_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Account", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(accounts, key = { it.id }) { acc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlate),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                    modifier = Modifier.fillMaxWidth().testTag("account_item_${acc.id}")
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(acc.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold)
                            StatusTag(acc.verificationLevel)
                        }
                        Text("Email: ${acc.accountEmail} | User: ${acc.maskedUsername}", color = TextSecondary, fontSize = 12.sp)
                        Text("Country: ${acc.genuineCountry} | Status: ${acc.registrationStatus}", color = TextMuted, fontSize = 11.sp)
                        Text("Keystore Alias: ${acc.credentialSecretAlias}", color = TextMuted, fontSize = 10.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (acc.verificationLevel == "UNVERIFIED" || acc.verificationLevel == "EMAIL_VERIFIED") {
                                OutlinedButton(
                                    onClick = { onRequestKyc(acc.id, "CNIC / Passport", "Platform requested identity check to unlock withdrawal") },
                                    modifier = Modifier.testTag("request_kyc_${acc.id}")
                                ) {
                                    Text("Enqueue KYC Approval", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var platName by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var secret by remember { mutableStateOf("") }

        Dialog(onDismissRequest = { showAddDialog = false }) {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Register Platform Account", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Password/API token is encrypted into Android Keystore.", color = TextMuted, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = platName, onValueChange = { platName = it }, label = { Text("Platform Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Account Email") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text("Password or API Token") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) }
                        Button(
                            onClick = {
                                if (platName.isNotBlank() && email.isNotBlank()) {
                                    onRegisterAccount("gp_manual_${platName.lowercase().replace(" ", "_")}", platName, email, username, secret, "Pakistan")
                                    showAddDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) {
                            Text("Save in Keystore", color = ObsidianBlack)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 11. PROFIT ANALYTICS SECTION
// ==========================================
@Composable
private fun ProfitAnalyticsSection(
    reports: List<MoneyMatrixReportEntity>,
    platforms: List<MoneyMatrixGlobalPlatformEntity>,
    countryEngine: GlobalCountryEngine
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_profit_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Return on Effort (ROE) Ranking", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Ranks platforms by verified hourly yield net of platform cuts and conversion fees.", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }

        items(platforms.filter { it.legitimacyStatus != "SCAM_ALERT" }) { p ->
            val estHourlyUsd = when (p.category) {
                "AI_SERVICES" -> 22.0
                "WEBSITE_TESTING" -> 25.0
                "PRODUCT_TESTING" -> 18.0
                "FREELANCING" -> 15.0
                "PAID_REVIEWS" -> 12.0
                "DRAMA_WATCHING" -> 0.45
                "ADS_WATCHING" -> 0.85
                else -> 3.0
            }
            val estHourlyPkr = countryEngine.convertToPkr(estHourlyUsd, "USD")
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(p.category, color = TextSecondary, fontSize = 11.sp)
                        Text("Score: ${p.riskAndScamScore.toInt()}%", color = EmeraldVerified, fontSize = 10.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$${String.format("%.2f", estHourlyUsd)}/hr", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text("Rs. ${String.format("%.0f", estHourlyPkr)}/hr", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ==========================================
// 12. SCAM DEFENSE SECTION
// ==========================================
@Composable
private fun ScamDefenseSection(platforms: List<MoneyMatrixGlobalPlatformEntity>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_scam_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CrimsonAlert))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonAlert)
                        Spacer(Modifier.width(8.dp))
                        Text("Scam & Fraud Quarantine Firewall", color = CrimsonAlert, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Zero VPN Spoofing Rule: Platforms terminate accounts that spoof locations via VPN. AETHER AI protects your account by guaranteeing honest regional eligibility.",
                        color = TextPrimary,
                        fontSize = 11.sp
                    )
                    Text(
                        "انتباہ: کسی بھی وی پی این یا جعلی لوکیشن کا استعمال ممنوع ہے تاکہ اکاؤنٹ بند نہ ہو۔",
                        color = AmberWarning,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (platforms.isEmpty()) {
            item {
                Text("No platforms currently quarantined. Scam investigator active.", color = TextSecondary, fontSize = 12.sp)
            }
        } else {
            items(platforms) { scam ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlate),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CrimsonAlert)),
                    modifier = Modifier.fillMaxWidth().testTag("scam_platform_${scam.id}")
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(scam.name, color = CrimsonAlert, fontWeight = FontWeight.Bold)
                            Text("ALERT SCORE: ${scam.riskAndScamScore.toInt()}%", color = CrimsonAlert, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Reason: ${scam.userReviewsAndComplaints}", color = TextSecondary, fontSize = 11.sp)
                        Text("Terms Violation: ${scam.termsAndConditionsSummary}", color = TextMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

// ==========================================
// 13. AUTOMATION HISTORY SECTION
// ==========================================
@Composable
private fun AutomationHistorySection(reports: List<MoneyMatrixReportEntity>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_automation_column"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("WorkManager Autonomous Scheduler", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Periodic background tasks refresh platform evaluations, clean ad counters, and audit payouts every 6 hours.", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }
        items(reports, key = { it.id }) { r ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(r.title, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Tasks Handled: ${r.tasksCompletedCount} | Scams Blocked: ${r.scamsDetectedCount}", color = TextSecondary, fontSize = 11.sp)
                    Text("Duration: ${r.hoursSpent}h | Generated: ${r.reportType}", color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

// ==========================================
// 14. CEO CONTROL CENTER & BRIEFINGS
// ==========================================
@Composable
private fun CeoBriefingsSection(
    reports: List<MoneyMatrixReportEntity>,
    onGenerateReport: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_ceo_briefings_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Money Matrix AI CEO Command (سی ای او کمانڈ سینٹر)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("Autonomous strategic directives, earnings auditing, and department coordination.", color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onGenerateReport("DAILY") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.weight(1f).testTag("ceo_audit_daily_btn")
                        ) {
                            Text("Audit Daily Cycle", color = ObsidianBlack, fontSize = 11.sp)
                        }
                        Button(
                            onClick = { onGenerateReport("WEEKLY") },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                            modifier = Modifier.weight(1f).testTag("ceo_audit_weekly_btn")
                        ) {
                            Text("Audit Weekly Cycle", color = TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        items(reports, key = { it.id }) { r ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
                modifier = Modifier.fillMaxWidth().testTag("ceo_report_${r.id}")
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.title, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        StatusTag(r.reportType)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Net Yield: $${String.format("%.2f", r.totalNetUsd)} (Rs. ${String.format("%.0f", r.totalPkr)}) | Rate: $${String.format("%.2f", r.hourlyAverageUsd)}/hr",
                        color = EmeraldVerified,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(r.executiveSummary, color = TextPrimary, fontSize = 11.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Top Platforms: ${r.topPerformingPlatformsCsv}", color = TextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}

// --- Common UI Helpers ---
@Composable
private fun StatusTag(status: String) {
    val (bgColor, textColor) = when (status) {
        "GENUINE_VERIFIED", "CREDITED", "COMPLETED", "APPROVED", "PAYING", "ACTIVE_VERIFIED", "PHONE_VERIFIED", "KYC_VERIFIED" -> Pair(Color(0xFF003822), EmeraldVerified)
        "AVAILABLE", "DISCOVERED", "OUTLINE_DRAFTED", "REGISTRATION_ASSISTED" -> Pair(Color(0xFF003344), ElectricCyan)
        "IN_PROGRESS", "SUBMITTED", "UNDER_MONITORING", "AWAITING_VERIFICATION", "DELAYED" -> Pair(Color(0xFF3E2D00), AmberWarning)
        "SCAM_ALERT", "STOPPED_PAYING_SCAM", "RESTRICTED", "SUSPENDED", "REJECTED" -> Pair(Color(0xFF44000D), CrimsonAlert)
        else -> Pair(ElevatedSurface, TextSecondary)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(status, color = textColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PlatformCardSimple(platform: MoneyMatrixGlobalPlatformEntity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DeepSlate),
        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGlow)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(platform.name, color = ElectricCyan, fontWeight = FontWeight.Bold)
                StatusTag(platform.legitimacyStatus)
            }
            Text(platform.earningMethod, color = TextPrimary, fontSize = 11.sp)
            Text("Min Payout: $${platform.minWithdrawalUsd} via ${platform.paymentMethodsCsv}", color = EmeraldVerified, fontSize = 10.sp)
        }
    }
}
