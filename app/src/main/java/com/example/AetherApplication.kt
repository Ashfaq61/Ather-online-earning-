package com.example

import android.app.Application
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class AetherApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AetherDatabase.getInstance(this) }
    val vault by lazy { KeystoreVault(this) }
    val settingsStore by lazy { AppSettingsDataStore(this) }
    val researchClient by lazy { OpenSourceResearchClient() }
    val cloudClient by lazy { CloudBackendClient() }
    val paperclipClient by lazy { PaperclipEngineClient() }
    val paperclipCoordinator by lazy { PaperclipCoordinator(database.dao(), paperclipClient) }
    val observabilityTracker by lazy { ObservabilityTracker(database.dao()) }
    val mcpBus by lazy { McpAndA2aBus(database.dao()) }
    val aiGateway by lazy { UnifiedAiGateway(database.dao(), vault, observabilityTracker, settingsStore) }
    val resourceMonitor by lazy { ResourceAutonomyMonitor(database.dao()) }
    val financialAuditor by lazy { com.example.finance.CeoFinancialAuditor(database.dao(), vault) }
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
        applicationScope.launch {
            CompanyBootstrapSeeder.seedOrMigrate(database.dao())
            val cur = settingsStore.settingsFlow.first()
            paperclipCoordinator.hydrateFromDaoAgents(
                budgetMonthlyCents = cur.paperclipBudgetMonthlyCents,
                defaultAdapter = cur.paperclipDefaultAdapter
            )
        }
    }
}
