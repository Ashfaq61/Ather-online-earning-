package com.example

import android.app.Application
import android.app.ActivityManager
import android.os.Process
import android.os.Build
import android.util.Log
import android.webkit.WebView
import com.example.ai.AiProviderType
import com.example.ai.UnifiedAiGateway
import com.example.continuity.BackupRecoveryManager
import com.example.continuity.ResourceAutonomyMonitor
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDatabase
import com.example.data.local.CompanyBootstrapSeeder
import com.example.data.network.CloudBackendClient
import com.example.data.network.OpenSourceResearchClient
import com.example.data.preferences.AppSettingsDataStore
import com.example.observability.ObservabilityTracker
import com.example.orchestrator.AutonomousCycleEngine
import com.example.orchestrator.CeoOrchestratorEngine
import com.example.paperclip.PaperclipCoordinator
import com.example.paperclip.PaperclipEngineClient
import com.example.protocol.McpAndA2aBus
import com.example.quality.AcceptanceTestSuite
import com.example.quality.AgentBenchmarkRunner
import com.example.sandbox.DevSandboxManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class AetherApplication : Application() {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("AetherApplication", "Handled background initialization error", throwable)
    }

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    val database by lazy { AetherDatabase.getInstance(this) }
    val vault by lazy { KeystoreVault(this) }
    val settingsStore by lazy { AppSettingsDataStore(this) }
    val researchClient by lazy { OpenSourceResearchClient() }
    val cloudClient by lazy { CloudBackendClient() }
    val paperclipClient by lazy { PaperclipEngineClient() }
    val paperclipCoordinator by lazy { PaperclipCoordinator(database.dao(), paperclipClient, applicationScope) }
    val observabilityTracker by lazy { ObservabilityTracker(database.dao()) }
    val mcpBus by lazy { McpAndA2aBus(database.dao()) }
    val aiGateway by lazy { UnifiedAiGateway(database.dao(), vault, observabilityTracker, settingsStore) }
    val resourceMonitor by lazy { ResourceAutonomyMonitor(database.dao()) }
    val financialAuditor by lazy { com.example.finance.CeoFinancialAuditor(database.dao(), vault) }
    val selfHealingEngine by lazy { com.example.healing.SelfHealingEngine(database.dao(), resourceMonitor) }
    val marketResearchEngine by lazy { com.example.research.MarketResearchEngine(database.dao(), researchClient) }
    val githubClient by lazy { com.example.github.GitHubAutonomousClient(database.dao(), vault) }
    val softwareEngineer by lazy { com.example.engineering.AutonomousSoftwareEngineer(database.dao(), aiGateway, githubClient) }
    val requirementsManager by lazy { com.example.ceo.RequirementsManager(database.dao(), vault) }
    val toolRegistryManager by lazy { com.example.quality.ToolRegistryManager(database.dao()) }
    val mmCountryEngine by lazy { com.example.moneymatrix.engine.GlobalCountryEngine() }
    val mmProfitEngine by lazy { com.example.moneymatrix.engine.ProfitIntelligenceEngine(database.dao(), mmCountryEngine) }
    val mmDramaEngine by lazy { com.example.moneymatrix.engine.DramaWatchingEngine(database.dao()) }
    val mmAdsEngine by lazy { com.example.moneymatrix.engine.AdsWatchingEngine(database.dao()) }
    val mmReviewEngine by lazy { com.example.moneymatrix.engine.ReviewEarningEngine(database.dao()) }
    val mmDiscoveryEngine by lazy { com.example.moneymatrix.engine.GlobalPlatformDiscoveryEngine(database.dao()) }
    val mmAccountManager by lazy { com.example.moneymatrix.engine.MoneyMatrixAccountManager(database.dao(), vault) }
    val mmCeoOrchestrator by lazy { com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator(database.dao(), mmCountryEngine, mmProfitEngine) }
    val mmCategoryRegistry by lazy { com.example.moneymatrix.engine.GlobalCategoryRegistry(database.dao()) }
    val mmVerificationEngine by lazy { com.example.moneymatrix.engine.PlatformVerificationEngine(database.dao(), researchClient) }
    val mmGlobalDiscoveryEngine by lazy { com.example.moneymatrix.engine.GlobalEarningDiscoveryEngine(database.dao(), researchClient, mmVerificationEngine) }
    val mmProfitRankingEngine by lazy { com.example.moneymatrix.engine.ProfitabilityRankingEngine(database.dao()) }
    val mmWorkExecutionEngine by lazy {
        com.example.moneymatrix.engine.GlobalWorkExecutionEngine(
            dao = database.dao(),
            vault = vault,
            researchClient = researchClient,
            discoveryEngine = mmGlobalDiscoveryEngine,
            rankingEngine = mmProfitRankingEngine
        )
    }
    val mmExpansionV2Engine by lazy {
        com.example.moneymatrix.engine.RevenueExpansionV2Engine(
            dao = database.dao(),
            researchClient = researchClient
        )
    }
    val mmExpansionV3Engine by lazy {
        com.example.moneymatrix.engine.BusinessExpansionV3Engine(
            dao = database.dao(),
            researchClient = researchClient
        )
    }
    val backupManager by lazy {
        BackupRecoveryManager(
            dao = database.dao(),
            backupDir = File(filesDir, "aether_backups"),
            cipher = vault
        )
    }
    val ceoOrchestrator by lazy {
        CeoOrchestratorEngine(
            dao = database.dao(),
            aiRepository = aiGateway,
            researchClient = researchClient,
            vault = vault,
            mcpBus = mcpBus
        )
    }
    val devSandbox by lazy { DevSandboxManager(database.dao(), aiGateway) }
    val benchmarkRunner by lazy { AgentBenchmarkRunner(database.dao()) }
    val cycleEngine by lazy {
        AutonomousCycleEngine(
            dao = database.dao(),
            ceo = ceoOrchestrator,
            researchClient = researchClient,
            resourceMonitor = resourceMonitor
        )
    }
    val acceptanceSuite by lazy {
        AcceptanceTestSuite(
            dao = database.dao(),
            ceo = ceoOrchestrator,
            researchClient = researchClient,
            cloudClient = cloudClient,
            mcpBus = mcpBus,
            sandbox = devSandbox,
            backupManager = backupManager,
            resourceMonitor = resourceMonitor
        )
    }

    override fun onCreate() {
        super.onCreate()
        // Fiverr and Freelancer use dedicated isolated WebView profiles. Upwork deliberately
        // stays in the main process so an existing AETHER browser login remains available.
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            manager.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName.orEmpty()
        }
        val profileSuffix = when (processName.substringAfterLast(':')) {
            "marketplace_fiverr" -> "aether_fiverr"
            "marketplace_freelancer" -> "aether_freelancer"
            else -> null
        }
        if (profileSuffix != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WebView.setDataDirectorySuffix(profileSuffix)
            }
            return // Never start app-wide workers or open Room in isolated browser processes.
        }
        // Robolectric unit tests instantiate a fresh Application per test method and inject
        // isolated TestScope/InMemoryAetherDao instances; launching real Dispatchers.IO
        // Room/DataStore tasks across test teardown leaks async exceptions before runTest.
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        selfHealingEngine.installGlobalCrashHandler()
        applicationScope.launch {
            runCatching {
                CompanyBootstrapSeeder.seedOrMigrate(database.dao())
                CompanyBootstrapSeeder.seedMoneyMatrix(database.dao(), vault)
                com.example.moneymatrix.worker.MoneyMatrixSyncWorker.schedule(this@AetherApplication)
                com.example.automation.android.AetherSyncWorker.schedule(this@AetherApplication)
                com.example.automation.android.FreelanceDraftWorker.schedule(this@AetherApplication)
                com.example.automation.android.FreelanceFeedDiscoveryWorker.schedule(this@AetherApplication)
                com.example.research.DailyResearchWorker.schedule(this@AetherApplication)
                com.example.automation.android.FlowAiGuidesTrafficAuditWorker.schedule(this@AetherApplication)
                com.example.upgrade.ReleaseUpdateWorker.schedule(this@AetherApplication)
                com.example.engineering.SoftwareRepairWorker.schedule(this@AetherApplication)
                val cur = settingsStore.settingsFlow.first()
                val enabledSlots = database.dao().getEnabledApiSlotsOnce()
                fun hasUsableCredential(slot: com.example.data.local.ApiSlotEntity): Boolean {
                    val provider = AiProviderType.fromStoredName(slot.providerType)
                    return !provider.requiresApiKey || vault.hasSecret(slot.secretAlias)
                }
                val savedPrimary = enabledSlots.firstOrNull { it.id == cur.activePrimarySlotId }
                val primarySlot = savedPrimary?.takeIf(::hasUsableCredential)
                    ?: enabledSlots.firstOrNull(::hasUsableCredential)
                    ?: savedPrimary
                    ?: enabledSlots.firstOrNull()
                if (primarySlot != null) {
                    if (cur.activePrimarySlotId != primarySlot.id) {
                        settingsStore.updateActivePrimarySlot(primarySlot.id)
                    }
                    val provider = AiProviderType.fromStoredName(primarySlot.providerType)
                    if (provider.requiresApiKey && vault.hasSecret(primarySlot.secretAlias)) {
                        runCatching {
                            aiGateway.ensureSelectedModelAvailable(primarySlot, cur.prioritizeFreeModels)
                        }.onFailure { error ->
                            Log.w("AetherApplication", "Primary model auto-discovery failed", error)
                        }
                    }
                }
                Log.i("AetherApplication", "Bootstrap complete: ${database.dao().getAgentsOnce().size}/11 agents; primary=${primarySlot?.label ?: "none"}")
                paperclipCoordinator.hydrateFromDaoAgents(
                    budgetMonthlyCents = cur.paperclipBudgetMonthlyCents,
                    defaultAdapter = cur.paperclipDefaultAdapter
                )
            }
        }
    }

    override fun onTerminate() {
        shutdownForTests()
        super.onTerminate()
    }

    fun shutdownForTests() {
        applicationScope.coroutineContext[Job]?.cancelChildren()
        AetherDatabase.resetInstanceForTests()
    }
}
