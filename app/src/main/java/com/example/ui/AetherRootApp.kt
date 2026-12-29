package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.AetherDestination
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiToolFactoryScreen
import com.example.ui.screens.AiWorkforceScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AndroidAutomationScreen
import com.example.ui.screens.AutonomousTasksScreen
import com.example.ui.screens.BrowserAutomationScreen
import com.example.ui.screens.CeoCommandCenterScreen
import com.example.ui.screens.ClientsAndSalesScreen
import com.example.ui.screens.CompanyMemoryScreen
import com.example.ui.screens.DigitalProductsScreen
import com.example.ui.screens.EarningPlatformsScreen
import com.example.ui.screens.FinanceAndEarningsScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SettingsApiCenterScreen
import com.example.ui.screens.TikTokAssistantScreen
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AetherRootApp(
    viewModel: AetherViewModel = viewModel()
) {
    var currentDestination by rememberSaveable { mutableStateOf(AetherDestination.CEO_COMMAND_CENTER) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val platforms by viewModel.platforms.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val leads by viewModel.leads.collectAsStateWithLifecycle()
    val financeEntries by viewModel.financeEntries.collectAsStateWithLifecycle()
    val paymentAccounts by viewModel.paymentAccounts.collectAsStateWithLifecycle()
    val earningRecords by viewModel.earningRecords.collectAsStateWithLifecycle()
    val withdrawalRequests by viewModel.withdrawalRequests.collectAsStateWithLifecycle()
    val paymentReceipts by viewModel.paymentReceipts.collectAsStateWithLifecycle()
    val reconciliationRecords by viewModel.reconciliationRecords.collectAsStateWithLifecycle()
    val paymentProviderConfigs by viewModel.paymentProviderConfigs.collectAsStateWithLifecycle()
    val financialAlerts by viewModel.financialAlerts.collectAsStateWithLifecycle()
    val doubleEntryLedger by viewModel.doubleEntryLedger.collectAsStateWithLifecycle()
    val memoryEntries by viewModel.memoryEntries.collectAsStateWithLifecycle()
    val approvals by viewModel.approvals.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val apiSlots by viewModel.apiSlots.collectAsStateWithLifecycle()
    val tools by viewModel.tools.collectAsStateWithLifecycle()
    val browserHistory by viewModel.browserHistory.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val agentMessages by viewModel.agentMessages.collectAsStateWithLifecycle()
    val traceSpans by viewModel.traceSpans.collectAsStateWithLifecycle()
    val citations by viewModel.citations.collectAsStateWithLifecycle()
    val sandboxProjects by viewModel.sandboxProjects.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val supportTickets by viewModel.supportTickets.collectAsStateWithLifecycle()
    val cycleRuns by viewModel.cycleRuns.collectAsStateWithLifecycle()
    val healingIncidents by viewModel.healingIncidents.collectAsStateWithLifecycle()
    val ceoDecisions by viewModel.ceoDecisions.collectAsStateWithLifecycle()
    val marketOpportunities by viewModel.marketOpportunities.collectAsStateWithLifecycle()
    val githubCiRuns by viewModel.githubCiRuns.collectAsStateWithLifecycle()
    val releaseHistory by viewModel.releaseHistory.collectAsStateWithLifecycle()
    val trustedSigningIdentity by viewModel.trustedSigningIdentity.collectAsStateWithLifecycle()
    val toolVersionHistory by viewModel.toolVersionHistory.collectAsStateWithLifecycle()
    val dramaTasks by viewModel.dramaTasks.collectAsStateWithLifecycle()
    val adTasks by viewModel.adTasks.collectAsStateWithLifecycle()
    val reviewOpps by viewModel.reviewOpportunities.collectAsStateWithLifecycle()
    val globalPlatforms by viewModel.globalPlatforms.collectAsStateWithLifecycle()
    val mmAccounts by viewModel.moneyMatrixAccounts.collectAsStateWithLifecycle()
    val mmReports by viewModel.moneyMatrixReports.collectAsStateWithLifecycle()
    val globalCategories by viewModel.globalCategories.collectAsStateWithLifecycle()
    val discoveredOpportunities by viewModel.discoveredOpportunities.collectAsStateWithLifecycle()
    val platformVerifications by viewModel.platformVerifications.collectAsStateWithLifecycle()
    val executionJobs by viewModel.executionJobs.collectAsStateWithLifecycle()
    val aiSoftwareVentures by viewModel.aiSoftwareVentures.collectAsStateWithLifecycle()
    val contentPipelineItems by viewModel.contentPipelineItems.collectAsStateWithLifecycle()
    val dailyOperations by viewModel.dailyOperations.collectAsStateWithLifecycle()
    val physicalAiContracts by viewModel.physicalAiContracts.collectAsStateWithLifecycle()
    val securityPrograms by viewModel.securityPrograms.collectAsStateWithLifecycle()
    val agentMarketListings by viewModel.agentMarketListings.collectAsStateWithLifecycle()
    val computeGpuNodes by viewModel.computeGpuNodes.collectAsStateWithLifecycle()
    val gameTestingProjects by viewModel.gameTestingProjects.collectAsStateWithLifecycle()
    val openSourceBounties by viewModel.openSourceBounties.collectAsStateWithLifecycle()
    val grantsAndCredits by viewModel.grantsAndCredits.collectAsStateWithLifecycle()
    val socialMonetizationPrograms by viewModel.socialMonetizationPrograms.collectAsStateWithLifecycle()
    val v3AgentMarketJobs by viewModel.v3AgentMarketJobs.collectAsStateWithLifecycle()
    val v3CryptoLedger by viewModel.v3CryptoLedger.collectAsStateWithLifecycle()
    val v3ApiProducts by viewModel.v3ApiProducts.collectAsStateWithLifecycle()
    val v3ApiCustomerKeys by viewModel.v3ApiCustomerKeys.collectAsStateWithLifecycle()
    val v3SoftwareProducts by viewModel.v3SoftwareProducts.collectAsStateWithLifecycle()
    val v3AgencyProjects by viewModel.v3AgencyProjects.collectAsStateWithLifecycle()
    val v3MediaLicensing by viewModel.v3MediaLicensing.collectAsStateWithLifecycle()
    val v3SupportDesks by viewModel.v3SupportDesks.collectAsStateWithLifecycle()
    val v3CrmDeals by viewModel.v3CrmDeals.collectAsStateWithLifecycle()
    val v3FinancialLegal by viewModel.v3FinancialLegal.collectAsStateWithLifecycle()
    val v3OpportunityHunts by viewModel.v3OpportunityHunts.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val androidAutoState by viewModel.androidAutomationState.collectAsStateWithLifecycle()
    val paperclipOverview by viewModel.paperclipOverview.collectAsStateWithLifecycle()
    val discoveredModelsBySlot by viewModel.discoveredModelsBySlot.collectAsStateWithLifecycle()
    val fallbackHistory by viewModel.fallbackHistory.collectAsStateWithLifecycle()
    val transient by viewModel.transient.collectAsStateWithLifecycle()
    val tiktokReplyState by viewModel.tiktokReplyState.collectAsStateWithLifecycle()
    val payoneerMode = remember(paymentAccounts) {
        com.example.finance.FinancialManager.resolvePayoneerConnectionMode(paymentAccounts)
    }

    LaunchedEffect(transient.bannerMessage, currentDestination) {
        val msg = transient.bannerMessage
        if (!msg.isNullOrBlank() && currentDestination != AetherDestination.CEO_COMMAND_CENTER) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (currentDestination != AetherDestination.CEO_COMMAND_CENTER) {
        BackHandler {
            currentDestination = AetherDestination.CEO_COMMAND_CENTER
        }
    }

    val hasLiveExternalProvider = apiSlots.any {
        it.isEnabled && it.lastTestStatus == "ONLINE"
    }

    val primaryBottomDestinations = listOf(
        AetherDestination.CEO_COMMAND_CENTER,
        AetherDestination.AI_CHAT,
        AetherDestination.AI_WORKFORCE,
        AetherDestination.AUTONOMOUS_TASKS,
        AetherDestination.SETTINGS
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 780.dp

        val drawerContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(280.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = "AETHER AI",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Text(
                    text = "Autonomous Intelligence Empire",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Spacer(Modifier.padding(6.dp))
                AetherDestination.entries.forEach { dest ->
                    NavigationDrawerItem(
                        label = { Text(dest.title) },
                        icon = { Icon(dest.icon, contentDescription = dest.title) },
                        selected = currentDestination == dest,
                        onClick = {
                            currentDestination = dest
                            scope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = DeepSlate,
                            selectedIconColor = ElectricCyan,
                            selectedTextColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("drawer_nav_${dest.route}")
                    )
                }
            }
        }

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                containerColor = ObsidianBlack,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                topBar = {
                    TopAppBar(
                        title = { Text(currentDestination.title, style = MaterialTheme.typography.titleLarge) },
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_modules_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open all 15 Aether AI modules", tint = ElectricCyan)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MidnightNavy,
                            titleContentColor = ElectricCyan
                        )
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(containerColor = MidnightNavy) {
                            primaryBottomDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.shortLabel, maxLines = 1) },
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded) {
                        NavigationRail(containerColor = MidnightNavy) {
                            primaryBottomDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.shortLabel) }
                                )
                            }
                        }
                    }

                    when (currentDestination) {
                        AetherDestination.CEO_COMMAND_CENTER -> CeoCommandCenterScreen(
                            agents = agents,
                            tasks = tasks,
                            financeEntries = financeEntries,
                            platforms = platforms,
                            approvals = approvals,
                            auditLogs = auditLogs,
                            apiSlots = apiSlots,
                            cycleRuns = cycleRuns,
                            emergencyStopActive = settings.emergencyStopActive,
                            cloudStatus = transient.cloudStatus,
                            paperclipOverview = paperclipOverview,
                            paperclipStatus = transient.paperclipStatus,
                            transient = transient,
                            initialDirective = settings.ceoDirective,
                            onRunConsultation = viewModel::launchCeoConsultation,
                            onRun15StepCycle = viewModel::run15StepOperatingCycle,
                            onRunAcceptanceSuite = viewModel::runAcceptanceSuite,
                            onSyncPaperclip = viewModel::syncPaperclipCompany,
                            onRunPaperclipIssue = viewModel::createAndRunPaperclipIssue,
                            onEmergencyStop = viewModel::triggerEmergencyStop,
                            onResumeEmergencyStop = viewModel::resumeFromEmergencyStop,
                            onDismissBanner = viewModel::clearBanner,
                            onNavigate = { currentDestination = it },
                            ceoDecisions = ceoDecisions,
                            healingIncidents = healingIncidents,
                            language = settings.languagePreference,
                            onRunTenStageCycle = viewModel::runTenStageCycle,
                            sandboxProjects = sandboxProjects,
                            autonomousModeEnabled = settings.autonomousModeEnabled,
                            lastSuccessfulRunAt = settings.lastSuccessfulRunAt,
                            monthlySpendLimitUsd = settings.monthlySpendLimitUsd,
                            onToggleAutonomousMode = viewModel::toggleAutonomousMode,
                            onPauseOperations = viewModel::pauseAutonomousOperations,
                            onResumeOperations = viewModel::resumeAutonomousOperations
                        )
                        AetherDestination.MONEY_MATRIX -> com.example.ui.screens.MoneyMatrixScreen(
                            dramaTasks = dramaTasks,
                            adTasks = adTasks,
                            reviewOpportunities = reviewOpps,
                            globalPlatforms = globalPlatforms,
                            accounts = mmAccounts,
                            reports = mmReports,
                            specialists = viewModel.mmCeoOrchestrator.specialistWorkforce,
                            onRecordDramaProgress = viewModel::recordDramaWatchProgress,
                            onConfirmDramaCredit = viewModel::confirmDramaRewardCredit,
                            onCompleteAdTask = viewModel::recordAdTaskCompletion,
                            onUpdateAdPlatformStatus = viewModel::updateAdPlatformPayingStatus,
                            onDraftReviewOutline = viewModel::assignAndDraftReviewOutline,
                            onUpdateReviewStatus = viewModel::updateReviewSubmissionStatus,
                            onRegisterPlatform = viewModel::registerEvaluatedPlatform,
                            onRegisterAccount = viewModel::registerMoneyMatrixAccount,
                            onRequestKycApproval = viewModel::requestKycVerificationApproval,
                            onRequestWithdrawalApproval = viewModel::requestWithdrawalApproval,
                            onGenerateReport = viewModel::generateMoneyMatrixCeoReport,
                            paymentAccounts = paymentAccounts,
                            earningRecords = earningRecords,
                            withdrawalRequests = withdrawalRequests,
                            paymentReceipts = paymentReceipts,
                            reconciliationRecords = reconciliationRecords,
                            providerConfigs = paymentProviderConfigs,
                            financialAlerts = financialAlerts,
                            doubleEntryLedger = doubleEntryLedger,
                            auditReport = transient.financialAuditReport,
                            lastProviderDiagnostic = transient.lastProviderDiagnostic,
                            csvExportPreview = transient.financialCsvExport,
                            pdfExportPath = transient.financialPdfExportPath,
                            onAddPaymentAccount = { p, l, num, bank, cur, holder, raast, iban, def ->
                                viewModel.addPaymentAccount(p, l, num, bank, cur, holder, raast, iban, def)
                            },
                            onEditPaymentAccount = { id, l, bank, holder, raast, iban ->
                                viewModel.editPaymentAccount(id, l, bank, holder, raast, iban)
                            },
                            onVerifyPaymentAccount = viewModel::verifyPaymentAccount,
                            onDeletePaymentAccount = viewModel::deletePaymentAccount,
                            onSetDefaultPaymentAccount = viewModel::setDefaultPaymentAccount,
                            onRecordRealEarning = { plat, acc, task, tx, gross, fees, cur, st, ref, ev, payer, cat, agent ->
                                viewModel.recordEarningLedgerEntry(plat, acc, task, tx, gross, fees, cur, st, ref, ev, payer, cat, agent)
                            },
                            onUpdateEarningStatus = viewModel::updateEarningStatus,
                            onUploadReceipt = viewModel::uploadReceipt,
                            onStageWithdrawal = viewModel::stageWithdrawalRequest,
                            onUpdateWithdrawalStatus = { wId, st, txId, rRef, fReason ->
                                viewModel.updateWithdrawalLifecycleStatus(wId, st, txId, rRef, fReason)
                            },
                            onExecuteWithdrawalViaProvider = viewModel::executeWithdrawalViaProvider,
                            onRunAudit = viewModel::runFinancialAudit,
                            onRunAutonomousSweep = viewModel::runAutonomousFinancialSweep,
                            onSaveProviderConfig = viewModel::savePaymentProviderConfig,
                            onRunProviderDiagnostics = viewModel::runProviderConnectionDiagnostics,
                            onExportCsv = { viewModel.exportFinancialCsv() },
                            onExportPdf = { filter -> viewModel.exportFinancialPdf(filter) },
                            onMarkAlertRead = viewModel::markFinancialAlertRead,
                            onMarkAllAlertsRead = viewModel::markAllFinancialAlertsRead,
                            onAskFinanceAgent = { currentDestination = AetherDestination.AI_CHAT },
                            globalCategories = globalCategories,
                            discoveredOpportunities = discoveredOpportunities,
                            platformVerifications = platformVerifications,
                            executionJobs = executionJobs,
                            aiSoftwareVentures = aiSoftwareVentures,
                            contentPipelineItems = contentPipelineItems,
                            dailyOperations = dailyOperations,
                            onRunGlobalDiscoverySweep = viewModel::runGlobalDiscoverySweep,
                            onVerifyOfficialPlatform = viewModel::verifyOfficialPlatform,
                            onStageExecutionJob = viewModel::stageExecutionJob,
                            onAdvanceExecutionJob = { jId, stage, qa, ext, net ->
                                viewModel.advanceExecutionJob(jId, stage, qa, ext, net)
                            },
                            onToggleGlobalCategory = viewModel::toggleGlobalCategory,
                            onRecalculateGlobalRankings = viewModel::recalculateGlobalRankings,
                            onCreateAiSoftwareVenture = viewModel::createAiSoftwareVenture,
                            onAdvanceSoftwareVenture = { vId, status, qa, docs, promo, sale ->
                                viewModel.advanceSoftwareVenture(vId, status, qa, docs, promo, sale)
                            },
                            onCreateContentPipelineItem = viewModel::createContentPipelineItem,
                            onAdvanceContentPipelineItem = { cId, stage, copy, pol, rev ->
                                viewModel.advanceContentPipelineItem(cId, stage, copy, pol, rev)
                            },
                            onPrepareAccountOnboarding = viewModel::prepareAccountOnboardingPackage,
                            onRunDailyOperationsNow = { viewModel.runDailyOperationsNow("PK") },
                            physicalAiContracts = physicalAiContracts,
                            securityPrograms = securityPrograms,
                            agentMarketListings = agentMarketListings,
                            computeGpuNodes = computeGpuNodes,
                            gameTestingProjects = gameTestingProjects,
                            openSourceBounties = openSourceBounties,
                            grantsAndCredits = grantsAndCredits,
                            socialMonetizationPrograms = socialMonetizationPrograms,
                            onRecordPhysicalAiProgress = viewModel::recordPhysicalAiProgress,
                            onPrepareSecurityReport = viewModel::prepareSecurityBountyReport,
                            onCreateAgentListing = viewModel::createAgentMarketplaceListing,
                            onEvaluateComputeNode = viewModel::evaluateAndSaveComputeNode,
                            onDiscoverGitHubBounties = viewModel::discoverGitHubBountiesNow,
                            onAdvanceOssBounty = viewModel::advanceOpenSourceBounty,
                            onRegisterGrantOrCredit = viewModel::registerGrantOrCredit,
                            onEvaluateSocialCompliance = viewModel::evaluateSocialCompliance,
                            v3AgentMarketJobs = v3AgentMarketJobs,
                            v3CryptoLedger = v3CryptoLedger,
                            v3ApiProducts = v3ApiProducts,
                            v3ApiCustomerKeys = v3ApiCustomerKeys,
                            v3SoftwareProducts = v3SoftwareProducts,
                            v3AgencyProjects = v3AgencyProjects,
                            v3MediaLicensing = v3MediaLicensing,
                            v3SupportDesks = v3SupportDesks,
                            v3CrmDeals = v3CrmDeals,
                            v3FinancialLegal = v3FinancialLegal,
                            v3OpportunityHunts = v3OpportunityHunts,
                            onSubmitV3MarketplaceJob = viewModel::submitV3MarketplaceJob,
                            onRecordV3CryptoLedger = viewModel::recordV3CryptoLedger,
                            onIssueV3ApiKeyAndMeter = viewModel::issueV3ApiKeyAndMeter,
                            onRequestV3ApiGoLive = viewModel::requestV3ApiGoLive,
                            onAdvanceV3SoftwareRelease = viewModel::advanceV3SoftwareRelease,
                            onCreateV3AgencyProject = viewModel::createV3AgencyProject,
                            onQueueV3MediaAsset = viewModel::queueV3MediaAsset,
                            onOnboardV3SupportDesk = viewModel::onboardV3SupportDesk,
                            onAdvanceV3CrmDeal = viewModel::advanceV3CrmDeal,
                            onRecordV3FinancialLegal = viewModel::recordV3FinancialLegal,
                            onRunV3OpportunityHunterAndCeoReview = viewModel::runV3OpportunityHunterAndCeoReview
                        )
                        AetherDestination.AI_CHAT -> AiChatScreen(
                            messages = chatMessages,
                            isBusy = transient.isBusy,
                            hasLiveExternalProvider = hasLiveExternalProvider,
                            onSendMessage = viewModel::sendChatMessage,
                            language = settings.languagePreference
                        )
                        AetherDestination.AI_WORKFORCE -> AiWorkforceScreen(
                            agents = agents,
                            mcpTools = viewModel.mcpTools,
                            agentMessages = agentMessages,
                            paperclipOverview = paperclipOverview,
                            onAssignAgentModel = viewModel::updateAgentModel,
                            onAssignPaperclipAdapter = viewModel::assignPaperclipAdapter,
                            onTriggerHeartbeat = { agentId -> viewModel.triggerPaperclipHeartbeat(agentId) },
                            onSendA2aExchange = viewModel::sendSupervisedA2aExchange
                        )
                        AetherDestination.EARNING_PLATFORMS -> EarningPlatformsScreen(
                            platforms = platforms,
                            citations = citations,
                            pakistanFocus = settings.pakistanFocusEnabled,
                            onSavePlatform = viewModel::addOrUpdatePlatform,
                            onVerifyPlatformUrl = viewModel::verifyPlatformUrl,
                            marketOpportunities = marketOpportunities,
                            onRunMarketResearchSweep = viewModel::runMarketResearchSweep
                        )
                        AetherDestination.AUTONOMOUS_TASKS -> AutonomousTasksScreen(
                            tasks = tasks,
                            isBusy = transient.isBusy,
                            onExecuteTask = viewModel::executeTask,
                            onRecoverTask = viewModel::recoverTask,
                            onCreateTask = viewModel::createManualTask
                        )
                        AetherDestination.BROWSER_AUTOMATION -> BrowserAutomationScreen(
                            tabs = transient.browserTabs,
                            activeTabIndex = transient.activeBrowserTabIndex,
                            history = browserHistory,
                            onSelectTab = viewModel::selectBrowserTab,
                            onAddTab = viewModel::addBrowserTab,
                            onRecordVerification = viewModel::recordBrowserVerification
                        )
                        AetherDestination.ANDROID_AUTOMATION -> AndroidAutomationScreen(
                            state = androidAutoState,
                            onArmToggle = viewModel::setAutomationArmed
                        )
                        AetherDestination.AI_TOOL_FACTORY -> AiToolFactoryScreen(
                            tools = tools,
                            sandboxProjects = sandboxProjects,
                            transient = transient,
                            toolVersionHistory = toolVersionHistory,
                            onSearchOpenSource = viewModel::searchOpenSource,
                            onRegisterTool = viewModel::registerToolFromRepo,
                            onCreateAgent = viewModel::createSpecialistAgent,
                            onCreateSandboxModule = viewModel::createSandboxModule,
                            onRollbackSandbox = viewModel::rollbackSandbox,
                            onRegisterToolViaPr = viewModel::registerOrUpgradeToolViaPr,
                            onRecordToolHealth = viewModel::recordToolHealthCheck,
                            onDeleteTool = viewModel::deleteTool
                        )
                        AetherDestination.DIGITAL_PRODUCTS -> DigitalProductsScreen(
                            products = products,
                            onCreateProduct = viewModel::addDigitalProduct
                        )
                        AetherDestination.CLIENTS_AND_SALES -> ClientsAndSalesScreen(
                            leads = leads,
                            supportTickets = supportTickets,
                            onAddLead = viewModel::addClientLead,
                            onCreateTicket = viewModel::createSupportTicket,
                            onUpdateLeadStage = viewModel::updateClientLeadStage
                        )
                        AetherDestination.FINANCE_AND_EARNINGS -> FinanceAndEarningsScreen(
                            entries = financeEntries,
                            resourceSnapshot = transient.resourceSnapshot,
                            onRefreshResources = viewModel::refreshResourceSnapshot,
                            onRecordEntry = viewModel::recordFinanceEntry,
                            earningRecords = earningRecords,
                            paymentAccounts = paymentAccounts,
                            withdrawalRequests = withdrawalRequests,
                            paymentReceipts = paymentReceipts,
                            auditReport = transient.financialAuditReport,
                            onAddAccount = { p, l, n, b, c ->
                                viewModel.addPaymentAccount(p, l, n, b, c)
                            },
                            onVerifyAccount = viewModel::verifyPaymentAccount,
                            onDeleteAccount = viewModel::deletePaymentAccount,
                            onRecordEarning = { plat, acc, task, tx, gross, fees, cur, st, ref, ev ->
                                viewModel.recordEarningLedgerEntry(plat, acc, task, tx, gross, fees, cur, st, ref, ev)
                            },
                            onUpdateEarningStatus = viewModel::updateEarningStatus,
                            onRequestWithdrawal = viewModel::stageWithdrawalRequest,
                            onUploadReceipt = viewModel::uploadReceipt,
                            onRunAudit = viewModel::runFinancialAudit,
                            onExportCsv = viewModel::exportFinancialCsv,
                            payoneerMode = payoneerMode,
                            language = settings.languagePreference,
                            onUpdateWithdrawalStatus = { wId, st ->
                                viewModel.updateWithdrawalLifecycleStatus(wId, st)
                            }
                        )
                        AetherDestination.COMPANY_MEMORY -> CompanyMemoryScreen(
                            memoryEntries = memoryEntries,
                            onGenerateReport = viewModel::generateBusinessReport
                        )
                        AetherDestination.ANALYTICS -> AnalyticsScreen(
                            tasks = tasks,
                            agents = agents,
                            apiSlots = apiSlots,
                            financeEntries = financeEntries,
                            traceSpans = traceSpans,
                            benchmarks = benchmarks,
                            onRunBenchmark = viewModel::runBenchmarkForAgent
                        )
                        AetherDestination.SECURITY_CENTER -> SecurityCenterScreen(
                            approvals = approvals,
                            auditLogs = auditLogs,
                            backups = backups,
                            emergencyStopActive = settings.emergencyStopActive,
                            transient = transient,
                            onResolveApproval = viewModel::resolveApproval,
                            onTestFirewall = viewModel::testPromptInjectionFirewall,
                            onEmergencyStop = viewModel::triggerEmergencyStop,
                            onResumeEmergencyStop = viewModel::resumeFromEmergencyStop,
                            onCreateBackup = viewModel::createEncryptedBackup,
                            onRunRestoreSelfTest = viewModel::runBackupRestoreSelfTest,
                            onRestoreBackup = viewModel::restoreBackup,
                            healingIncidents = healingIncidents,
                            githubCiRuns = githubCiRuns,
                            releaseHistory = releaseHistory,
                            trustedSigningIdentity = trustedSigningIdentity,
                            onRunSelfHealingDiagnostics = viewModel::runSelfHealingDiagnostics,
                            onTestSelfHealingCycle = viewModel::testSelfHealingRecoveryCycle,
                            onInspectLocalUpgrade = viewModel::inspectLocalUpdateCompatibility,
                            onPreparePreUpdateBackup = viewModel::preparePreUpdateBackup,
                            onCheckRemoteUpdate = viewModel::checkForAppUpdate,
                            onSyncGitHubCi = viewModel::syncGitHubCiStatus,
                            onDispatchGitHubBuild = viewModel::dispatchGitHubBuild,
                            onRefreshCapabilities = viewModel::refreshCapabilitiesAudit,
                            onFetchAndVerifyActionsRelease = viewModel::fetchAndVerifyActionsRelease,
                            onApproveTrustedFingerprint = viewModel::approveTrustedFingerprint,
                            onInspectRunFailure = viewModel::inspectRunFailureAndProposeFix,
                            onProposeCeoFix = viewModel::proposeCeoBranchFix,
                            onListPullRequests = viewModel::listOpenPullRequests,
                            onMergePullRequest = { prNum, title -> viewModel.mergePullRequest(prNum, title, approvalGranted = false) },
                            onReadRepoFile = viewModel::readGitHubSourceFile,
                            onCommitFixOnSameBranch = viewModel::commitFixOnExistingBranch
                        )
                        AetherDestination.TIKTOK_ASSISTANT -> TikTokAssistantScreen(
                            replyState = tiktokReplyState,
                            automationState = androidAutoState,
                            onUseVisibleText = { visibleText -> viewModel.setTikTokCommentDraft(visibleText) },
                            onRefreshScreen = { com.example.automation.android.AetherAccessibilityService.instance?.refreshSnapshot() },
                            onGenerateReply = viewModel::generateTikTokReply
                        )
                        AetherDestination.SETTINGS -> SettingsApiCenterScreen(
                            apiSlots = apiSlots,
                            testResults = transient.apiTestResults,
                            discoveredModelsBySlot = discoveredModelsBySlot,
                            fallbackHistory = fallbackHistory,
                            settings = settings,
                            cloudStatus = transient.cloudStatus,
                            paperclipStatus = transient.paperclipStatus,
                            getMaskedKey = viewModel::getMaskedKeyPreview,
                            getMaskedPaperclipToken = viewModel::getPaperclipTokenPreview,
                            analyzeOllamaUrl = viewModel::analyzeOllamaUrl,
                            onSaveSlot = viewModel::saveApiSlot,
                            onDeleteSlot = viewModel::deleteApiSlot,
                            onTestSlot = viewModel::testApiSlot,
                            onDiscoverSlotModels = viewModel::discoverSlotModels,
                            onSelectSlotModel = viewModel::selectSlotModel,
                            onSetPrimarySlot = viewModel::setActivePrimarySlot,
                            onSaveCloudUrl = viewModel::saveCloudBackendUrl,
                            onCheckCloudHealth = viewModel::checkCloudBackend,
                            onSavePaperclipConfig = viewModel::savePaperclipConfiguration,
                            onSyncPaperclip = viewModel::syncPaperclipCompany,
                            onSaveTelemetryAndSpend = viewModel::saveTelemetryAndSpendSettings,
                            onToggleBackgroundSync = viewModel::toggleBackgroundSync,
                            onUpdateRouting = viewModel::updateRoutingPreferences,
                            onUpdateConcurrency = viewModel::updateConcurrencySetting,
                            onSelectLanguage = viewModel::setCeoLanguage,
                            getMaskedGitHubPat = viewModel::getGitHubPatPreview,
                            onSaveGitHubConfig = viewModel::saveGitHubConfiguration,
                            onVerifyAndSaveGitHubToken = viewModel::verifyAndSaveGitHubToken,
                            tokenVerificationMessage = transient.tokenVerificationMessage,
                            tokenVerificationSuccess = transient.tokenVerificationSuccess,
                            verifiedGitHubRepoInfo = transient.githubRepoInfo
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(drawerContainerColor = MidnightNavy) { drawerContent() }
                },
                content = mainScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(drawerContainerColor = MidnightNavy) { drawerContent() }
                },
                content = mainScaffold
            )
        }
    }
}
