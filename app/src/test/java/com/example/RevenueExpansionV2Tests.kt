package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.AetherDatabase
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.GrantAndCreditEntity
import com.example.moneymatrix.data.OpenSourceBountyEntity
import com.example.moneymatrix.engine.GlobalCategoryRegistry
import com.example.moneymatrix.engine.GlobalCountryEngine
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator
import com.example.moneymatrix.engine.ProfitIntelligenceEngine
import com.example.moneymatrix.engine.RevenueExpansionV2Engine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RevenueExpansionV2Tests {

    private lateinit var testDispatcher: TestDispatcher

    @Before
    fun setUp() {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `physical ai data collection enforces consent and PII redaction and logs real settled payouts`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = RevenueExpansionV2Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV2IfEmpty("PK")

        val nexOrbit = dao.getPhysicalAiContractsOnce().first { it.providerName.contains("NexOrbit") }

        // Missing consent or PII redaction must be blocked
        assertTrue(
            engine.recordPhysicalAiProgress(
                contractId = nexOrbit.id,
                consentSigned = false,
                piiRedacted = true,
                submittedHours = 2.0,
                acceptedHours = 0.0,
                externalRef = "",
                actualSettledUsd = 0.0
            ).isFailure
        )
        assertTrue(
            engine.recordPhysicalAiProgress(
                contractId = nexOrbit.id,
                consentSigned = true,
                piiRedacted = false,
                submittedHours = 2.0,
                acceptedHours = 0.0,
                externalRef = "",
                actualSettledUsd = 0.0
            ).isFailure
        )

        // Compliant submission creates approval gate; real settlement logs verified earning record
        val queued = engine.recordPhysicalAiProgress(
            contractId = nexOrbit.id,
            consentSigned = true,
            piiRedacted = true,
            submittedHours = 4.0,
            acceptedHours = 0.0,
            externalRef = "",
            actualSettledUsd = 0.0
        ).getOrThrow()
        assertEquals("AWAITING_APPROVAL", queued.stage)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "SENSITIVE_DATA_COLLECTION_SUBMISSION" })

        val settled = engine.recordPhysicalAiProgress(
            contractId = nexOrbit.id,
            consentSigned = true,
            piiRedacted = true,
            submittedHours = 0.0,
            acceptedHours = 3.5,
            externalRef = "NXO-2026-881",
            actualSettledUsd = 63.0
        ).getOrThrow()
        assertEquals("SETTLED", settled.stage)
        assertEquals(3.5, settled.acceptedFootageHours, 0.01)
        assertEquals(63.0, settled.actualSettledUsd, 0.01)
        assertTrue(dao.getEarningRecordsOnce().any { it.transactionId == "NXO-2026-881" && it.amountUsd == 63.0 })
    }

    @Test
    fun `ethical cybersecurity blocks unauthorized actions and gates authorized reports for CEO approval`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = RevenueExpansionV2Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV2IfEmpty("PK")

        val h1 = dao.getSecurityProgramsOnce().first { it.platformName == "HackerOne" }

        // Missing auth ref blocked
        assertTrue(
            engine.prepareAuthorizedSecurityReport(
                programId = h1.id,
                targetDomain = "app.target.com",
                explicitAuthorizationRef = "",
                severity = "MEDIUM",
                reportTitle = "IDOR on invoice endpoint"
            ).isFailure
        )

        // Prohibited exploitation action blocked
        assertTrue(
            engine.prepareAuthorizedSecurityReport(
                programId = h1.id,
                targetDomain = "app.target.com",
                explicitAuthorizationRef = "H1-POLICY-2026",
                severity = "HIGH",
                reportTitle = "Attempt to exfiltrate customer database"
            ).isFailure
        )

        // Authorized in-scope report creates human approval request
        val drafted = engine.prepareAuthorizedSecurityReport(
            programId = h1.id,
            targetDomain = "staging-api.authorized-scope.com",
            explicitAuthorizationRef = "H1-POLICY-2026",
            severity = "MEDIUM",
            reportTitle = "Missing rate limit on public passwordless token endpoint"
        ).getOrThrow()
        assertEquals("HUMAN_APPROVAL_REQUIRED", drafted.stage)
        assertTrue(drafted.inScopeConfirmed)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "SECURITY_BOUNTY_DISCLOSURE" && it.status == "PENDING" })
    }

    @Test
    fun `agent marketplace queues human approval and compute GPU strictly blocks Android phones`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = RevenueExpansionV2Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV2IfEmpty("PK")

        // Agent Marketplace listing requires human CEO publish approval
        val listing = engine.createAndQueueMarketplaceListing(
            marketplaceName = "Upwork Project Catalog",
            serviceCategory = "DATA_ANALYSIS",
            listingTitle = "Financial Reconciliation & CSV Audit Automation",
            assignedAgentRoleId = "mm_agent_profit_intelligence",
            priceUsd = 175.0
        )
        assertEquals("AWAITING_APPROVAL", listing.listingStatus)
        assertTrue(listing.requiresHumanApproval)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "PUBLISH_AGENT_SERVICE_LISTING" })

        // Standard Android phone is ALWAYS blocked for GPU rental
        val phoneEval = engine.evaluateComputeGpuNode(
            marketplaceName = "Salad",
            officialUrl = "https://salad.com",
            nodeLabel = "Pixel Android Phone",
            deviceClass = "ANDROID_PHONE",
            gpuModel = "Adreno 740",
            vramGb = 8,
            systemRamGb = 12,
            storageGb = 256,
            hasDiscreteCudaGpu = false,
            networkMbps = 100,
            powerDrawWatts = 10,
            electricityRatePerKwhUsd = 0.10,
            grossHourlyRateUsd = 0.15,
            platformFeePct = 20.0,
            estimatedUptimePct = 0.90,
            countryEligible = true
        )
        assertEquals("BLOCKED_UNSUITABLE_HARDWARE", phoneEval.recommendationVerdict)
        assertEquals(0.0, phoneEval.estimatedNetMonthlyUsd, 0.001)
        assertFalse(phoneEval.rentalActive)

        // Workstation CUDA GPU computes realistic power & fee net monthly profit
        val workstationEval = engine.evaluateComputeGpuNode(
            marketplaceName = "Vast.ai",
            officialUrl = "https://vast.ai",
            nodeLabel = "RTX 4090 Node",
            deviceClass = "DEDICATED_GPU_RIG",
            gpuModel = "NVIDIA RTX 4090",
            vramGb = 24,
            systemRamGb = 64,
            storageGb = 1000,
            hasDiscreteCudaGpu = true,
            networkMbps = 250,
            powerDrawWatts = 400,
            electricityRatePerKwhUsd = 0.15,
            grossHourlyRateUsd = 0.35,
            platformFeePct = 25.0,
            estimatedUptimePct = 0.75,
            countryEligible = true
        )
        assertEquals("RECOMMENDED_PROFITABLE", workstationEval.recommendationVerdict)
        // 720 * 0.75 = 540h; gross=189; after 25% fee=141.75; power=0.4*540*0.15=32.4 -> net=109.35
        assertEquals(109.35, workstationEval.estimatedNetMonthlyUsd, 0.05)
    }

    @Test
    fun `open source bounties require open funded tests-passed originality and human PR approval`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = RevenueExpansionV2Engine(dao, OpenSourceResearchClient())

        val unfunded = OpenSourceBountyEntity(
            id = "b_unfunded",
            sourcePlatform = "GITHUB_ISSUE_BOUNTY",
            repositoryOrOrg = "org/repo",
            issueNumberOrRef = "#42",
            issueUrl = "https://github.com/org/repo/issues/42",
            title = "Fix async race condition",
            requiredLanguage = "Kotlin",
            isIssueStillOpen = true,
            fundingVerified = false,
            rewardAmountUsd = 200.0
        )
        val funded = unfunded.copy(id = "b_funded", fundingVerified = true)
        dao.upsertOpenSourceBounties(listOf(unfunded, funded))

        // Unfunded must fail
        assertTrue(engine.advanceOpenSourceBounty("b_unfunded", "PR_SUBMITTED", true, true, "https://github.com/pr/1").isFailure)
        // Failing unit tests or plagiarism check must fail
        assertTrue(engine.advanceOpenSourceBounty("b_funded", "PR_SUBMITTED", false, true, "https://github.com/pr/2").isFailure)
        assertTrue(engine.advanceOpenSourceBounty("b_funded", "PR_SUBMITTED", true, false, "https://github.com/pr/2").isFailure)

        // Compliant PR submission routes to human PR approval gate
        val approvedGate = engine.advanceOpenSourceBounty("b_funded", "PR_SUBMITTED", true, true, "https://github.com/org/repo/pull/99").getOrThrow()
        assertEquals("AWAITING_PR_APPROVAL", approvedGate.stage)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "OPEN_SOURCE_BOUNTY_SUBMISSION" })
    }

    @Test
    fun `grants tracker strictly separates cloud credits from withdrawable cash and social intel blocks VPN spoofing`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = RevenueExpansionV2Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV2IfEmpty("PK")

        val credit = engine.registerGrantOrCredit(
            providerName = "AWS Activate",
            programTitle = "AWS Activate Startup Credits",
            officialUrl = "https://aws.amazon.com/activate/",
            fundingCategory = "CLOUD_CREDITS",
            awardValueUsd = 5000.0,
            acceptsSelectedCountry = true,
            eligibilityCriteria = "Active startup"
        )
        assertFalse(credit.countsAsWithdrawableCash)

        val cashGrant = GrantAndCreditEntity(
            id = "g_cash",
            providerName = "NLnet",
            programTitle = "OSS Cash Grant",
            officialUrl = "https://nlnet.nl",
            fundingCategory = "CASH_GRANT",
            awardValueUsd = 10000.0,
            countsAsWithdrawableCash = true,
            eligibilityCriteria = "Milestone completion",
            actualCashReceivedUsd = 3500.0
        )
        dao.upsertGrantAndCredit(cashGrant)

        val summary = engine.summarizeGrantsVsCash(dao.getGrantsAndCreditsOnce())
        // Cloud credits ($5k + seeded $2k Google + $1k MS = $8k) NEVER enter verifiedCashGrantsReceivedUsd
        assertEquals(3500.0, summary.verifiedCashGrantsReceivedUsd, 0.01)
        assertTrue(summary.cloudCreditsAvailableUsd >= 8000.0)

        // Social media compliance blocks VPN / fake country
        val tikTokPk = dao.getSocialMonetizationProgramsOnce().first { it.platformName.contains("TikTok") }
        assertFalse(tikTokPk.officiallyEligibleInCountry)
        assertTrue(
            engine.evaluateSocialAccountDiagnostics(
                programId = tikTokPk.id,
                followers = 20000,
                watchOrViews = 500000,
                twoFactorEnabled = true,
                policyStrikes = 0,
                vpnOrFakeCountryAttempted = true
            ).isFailure
        )

        // YouTube PK eligible diagnostic works cleanly without VPN
        val ytPk = dao.getSocialMonetizationProgramsOnce().first { it.platformName.contains("YouTube") }
        assertTrue(ytPk.officiallyEligibleInCountry)
        val ytStatus = engine.evaluateSocialAccountDiagnostics(
            programId = ytPk.id,
            followers = 1500,
            watchOrViews = 4500,
            twoFactorEnabled = true,
            policyStrikes = 0,
            vpnOrFakeCountryAttempted = false
        ).getOrThrow()
        assertEquals("ELIGIBLE_AND_COMPLIANT", ytStatus.accountComplianceStatus)

        // Verify all 16 + 19 categories and all 15 agents remain preserved
        val registry = GlobalCategoryRegistry(dao)
        registry.seedCategoriesIfMissing()
        assertEquals(16, dao.getGlobalCategoriesOnce().count { it.isLegacyCanonical })
        assertEquals(28, dao.getGlobalCategoriesOnce().count { !it.isLegacyCanonical })
        val orchestrator = MoneyMatrixCeoOrchestrator(dao, GlobalCountryEngine(), ProfitIntelligenceEngine(dao, GlobalCountryEngine()))
        assertEquals(15, orchestrator.specialistWorkforce.size)
        assertEquals(15, orchestrator.advancedCapabilityMapping.size)
    }

    @Test
    fun `room migration 10 to 11 preserves existing v10 data and creates all 8 V2 expansion tables`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "test_migration_10_11_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    listOf(
                        "CREATE TABLE IF NOT EXISTS `agents` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `department` TEXT NOT NULL, `roleTitle` TEXT NOT NULL, `modelProvider` TEXT NOT NULL, `modelId` TEXT NOT NULL, `permissionsCsv` TEXT NOT NULL, `status` TEXT NOT NULL, `tasksCompleted` INTEGER NOT NULL, `tasksFailed` INTEGER NOT NULL, `qualityScore` REAL NOT NULL, `isCustomCreated` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `department` TEXT NOT NULL, `assignedAgentId` TEXT NOT NULL, `status` TEXT NOT NULL, `priority` INTEGER NOT NULL, `verificationEvidence` TEXT NOT NULL, `errorMessage` TEXT NOT NULL, `requiresApproval` INTEGER NOT NULL, `approvalCategory` TEXT NOT NULL, `dependsOnIdsCsv` TEXT NOT NULL, `deadlineAt` INTEGER, `checkpointStep` INTEGER NOT NULL, `checkpointData` TEXT NOT NULL, `retryCount` INTEGER NOT NULL, `maxRetries` INTEGER NOT NULL, `nextRetryAt` INTEGER NOT NULL, `resultSummary` TEXT NOT NULL, `policyTier` TEXT NOT NULL, `estimatedCostUsd` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `platforms` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `category` TEXT NOT NULL, `acceptsPakistan` INTEGER NOT NULL, `registrationRequirements` TEXT NOT NULL, `paymentMethods` TEXT NOT NULL, `feesDescription` TEXT NOT NULL, `taskAvailability` TEXT NOT NULL, `earningPotentialNote` TEXT NOT NULL, `competitionLevel` TEXT NOT NULL, `automationPolicy` TEXT NOT NULL, `termsSummary` TEXT NOT NULL, `verificationStatus` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `digital_products` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `artifactSpec` TEXT NOT NULL, `testStatus` TEXT NOT NULL, `listingStatus` TEXT NOT NULL, `priceUsd` REAL NOT NULL, `version` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `client_leads` (`id` TEXT NOT NULL, `clientName` TEXT NOT NULL, `platformName` TEXT NOT NULL, `projectTitle` TEXT NOT NULL, `stage` TEXT NOT NULL, `proposalDraft` TEXT NOT NULL, `budgetNote` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `finance_entries` (`id` TEXT NOT NULL, `entryType` TEXT NOT NULL, `amountUsd` REAL NOT NULL, `sourcePlatform` TEXT NOT NULL, `description` TEXT NOT NULL, `evidenceRef` TEXT NOT NULL, `isApproved` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `memory_entries` (`id` TEXT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `confidenceScore` REAL NOT NULL, `evidenceSummary` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `approval_requests` (`id` TEXT NOT NULL, `actionType` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `requestedByAgent` TEXT NOT NULL, `payloadPreview` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `resolvedAt` INTEGER, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `audit_logs` (`id` TEXT NOT NULL, `actor` TEXT NOT NULL, `action` TEXT NOT NULL, `target` TEXT NOT NULL, `policyResult` TEXT NOT NULL, `details` TEXT NOT NULL, `policyTier` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `api_slots` (`id` TEXT NOT NULL, `label` TEXT NOT NULL, `providerType` TEXT NOT NULL, `baseUrl` TEXT NOT NULL, `modelId` TEXT NOT NULL, `priorityOrder` INTEGER NOT NULL, `isFreeTier` INTEGER NOT NULL, `isEnabled` INTEGER NOT NULL, `lastTestStatus` TEXT NOT NULL, `lastTestLatencyMs` INTEGER NOT NULL, `requestsCount` INTEGER NOT NULL, `estimatedCostUsd` REAL NOT NULL, `secretAlias` TEXT NOT NULL, `lastSuccessAtMs` INTEGER NOT NULL, `lastErrorDetail` TEXT NOT NULL, `successCount` INTEGER NOT NULL, `errorCount` INTEGER NOT NULL, `discoveredModelsSummary` TEXT NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `tool_registry` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `licenseName` TEXT NOT NULL, `version` TEXT NOT NULL, `description` TEXT NOT NULL, `compatibilityNote` TEXT NOT NULL, `testPassed` INTEGER NOT NULL, `permissionsCsv` TEXT NOT NULL, `dependenciesCsv` TEXT NOT NULL, `healthStatus` TEXT NOT NULL, `lastCheckedAt` INTEGER NOT NULL, `securityReviewNote` TEXT NOT NULL, `prUrlOrBranch` TEXT NOT NULL, `ciSandboxRunId` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `browser_history` (`id` TEXT NOT NULL, `url` TEXT NOT NULL, `title` TEXT NOT NULL, `actionType` TEXT NOT NULL, `targetSelector` TEXT NOT NULL, `verificationResult` TEXT NOT NULL, `verifiedSuccess` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `chat_messages` (`id` TEXT NOT NULL, `sender` TEXT NOT NULL, `agentName` TEXT NOT NULL, `content` TEXT NOT NULL, `modelUsed` TEXT NOT NULL, `isNotice` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `agent_messages` (`id` TEXT NOT NULL, `fromAgent` TEXT NOT NULL, `toAgent` TEXT NOT NULL, `protocol` TEXT NOT NULL, `messageType` TEXT NOT NULL, `payload` TEXT NOT NULL, `permissionChecked` INTEGER NOT NULL, `allowed` INTEGER NOT NULL, `supervisedByCeo` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `trace_spans` (`id` TEXT NOT NULL, `traceId` TEXT NOT NULL, `parentSpanId` TEXT NOT NULL, `agentName` TEXT NOT NULL, `stage` TEXT NOT NULL, `modelUsed` TEXT NOT NULL, `tokensIn` INTEGER NOT NULL, `tokensOut` INTEGER NOT NULL, `costUsd` REAL NOT NULL, `durationMs` INTEGER NOT NULL, `status` TEXT NOT NULL, `errorDetail` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `research_citations` (`id` TEXT NOT NULL, `query` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `title` TEXT NOT NULL, `licenseName` TEXT NOT NULL, `isVerifiedFact` INTEGER NOT NULL, `evidenceNote` TEXT NOT NULL, `outdatedDepsNote` TEXT NOT NULL, `researchedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `sandbox_projects` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `branchName` TEXT NOT NULL, `codeSummary` TEXT NOT NULL, `testResult` TEXT NOT NULL, `staticCheckResult` TEXT NOT NULL, `vulnerabilityCheck` TEXT NOT NULL, `status` TEXT NOT NULL, `rollbackSnapshot` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `benchmark_runs` (`id` TEXT NOT NULL, `agentId` TEXT NOT NULL, `agentVersion` TEXT NOT NULL, `accuracyScore` REAL NOT NULL, `securityScore` REAL NOT NULL, `hallucinationRate` REAL NOT NULL, `costEfficiencyScore` REAL NOT NULL, `passed` INTEGER NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `backup_records` (`id` TEXT NOT NULL, `fileName` TEXT NOT NULL, `sha256Checksum` TEXT NOT NULL, `recordCount` INTEGER NOT NULL, `encrypted` INTEGER NOT NULL, `verifiedRestore` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `support_tickets` (`id` TEXT NOT NULL, `customerName` TEXT NOT NULL, `productOrProject` TEXT NOT NULL, `subject` TEXT NOT NULL, `status` TEXT NOT NULL, `draftReply` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `cycle_runs` (`id` TEXT NOT NULL, `stepNumber` INTEGER NOT NULL, `stepName` TEXT NOT NULL, `status` TEXT NOT NULL, `evidence` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `payment_accounts` (`id` TEXT NOT NULL, `providerType` TEXT NOT NULL, `accountLabel` TEXT NOT NULL, `encryptedAccountNumber` TEXT NOT NULL, `maskedIdentifier` TEXT NOT NULL, `bankOrProviderName` TEXT NOT NULL, `currency` TEXT NOT NULL, `isVerified` INTEGER NOT NULL, `verificationNotes` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `accountHolderName` TEXT NOT NULL, `raastId` TEXT NOT NULL, `iban` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `earning_records` (`id` TEXT NOT NULL, `platformName` TEXT NOT NULL, `platformAccount` TEXT NOT NULL, `taskId` TEXT NOT NULL, `transactionId` TEXT NOT NULL, `grossAmount` REAL NOT NULL, `platformFees` REAL NOT NULL, `netAmount` REAL NOT NULL, `currency` TEXT NOT NULL, `exchangeRateToPkr` REAL NOT NULL, `amountUsd` REAL NOT NULL, `amountPkr` REAL NOT NULL, `status` TEXT NOT NULL, `dateReceived` INTEGER, `paymentReference` TEXT NOT NULL, `receiptOrEvidence` TEXT NOT NULL, `verificationStatus` TEXT NOT NULL, `payerName` TEXT NOT NULL, `earningCategory` TEXT NOT NULL, `responsibleAgentId` TEXT NOT NULL, `settlementStatus` TEXT NOT NULL, `verificationDate` INTEGER, `idempotencyKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `withdrawal_requests` (`id` TEXT NOT NULL, `platformName` TEXT NOT NULL, `receivingAccountId` TEXT NOT NULL, `receivingAccountMasked` TEXT NOT NULL, `receivingProvider` TEXT NOT NULL, `grossAmountUsd` REAL NOT NULL, `feeAmountUsd` REAL NOT NULL, `netAmountUsd` REAL NOT NULL, `exchangeRateToPkr` REAL NOT NULL, `netAmountPkr` REAL NOT NULL, `status` TEXT NOT NULL, `requestReference` TEXT NOT NULL, `processingTimeEst` TEXT NOT NULL, `minRequirementUsd` REAL NOT NULL, `receiptRef` TEXT NOT NULL, `failureReason` TEXT NOT NULL, `taxAmountUsd` REAL NOT NULL, `idempotencyKey` TEXT NOT NULL, `approvedBy` TEXT NOT NULL, `approvalNotes` TEXT NOT NULL, `providerTransactionId` TEXT NOT NULL, `requestedAt` INTEGER NOT NULL, `confirmedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `payment_receipts` (`id` TEXT NOT NULL, `earningId` TEXT, `withdrawalId` TEXT, `transactionRef` TEXT NOT NULL, `receiptType` TEXT NOT NULL, `fileName` TEXT NOT NULL, `fileUriOrPath` TEXT NOT NULL, `sha256Hash` TEXT NOT NULL, `confirmedDate` INTEGER NOT NULL, `actualNetReceived` REAL NOT NULL, `currency` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `healing_incidents` (`id` TEXT NOT NULL, `component` TEXT NOT NULL, `category` TEXT NOT NULL, `severity` TEXT NOT NULL, `errorMessage` TEXT NOT NULL, `diagnosticDetails` TEXT NOT NULL, `retryCount` INTEGER NOT NULL, `maxRetries` INTEGER NOT NULL, `backoffDelayMs` INTEGER NOT NULL, `status` TEXT NOT NULL, `recoveryAction` TEXT NOT NULL, `healthCheckVerified` INTEGER NOT NULL, `localizedReport` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `resolvedAt` INTEGER, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `decision_records` (`id` TEXT NOT NULL, `cycleId` TEXT NOT NULL, `stage` TEXT NOT NULL, `objective` TEXT NOT NULL, `reasoning` TEXT NOT NULL, `epistemicTag` TEXT NOT NULL, `assumptions` TEXT NOT NULL, `evidence` TEXT NOT NULL, `outcome` TEXT NOT NULL, `lessonLearned` TEXT NOT NULL, `confidenceScore` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `market_opportunities` (`id` TEXT NOT NULL, `domain` TEXT NOT NULL, `platformName` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `demandSignal` TEXT NOT NULL, `targetCustomers` TEXT NOT NULL, `competitors` TEXT NOT NULL, `pricingAndFees` TEXT NOT NULL, `pakistanEligibility` TEXT NOT NULL, `payoutRails` TEXT NOT NULL, `requiredSkillsTools` TEXT NOT NULL, `estimatedDevCostUsd` TEXT NOT NULL, `risksAndScamWarnings` TEXT NOT NULL, `evidenceUrls` TEXT NOT NULL, `nextAction` TEXT NOT NULL, `epistemicTag` TEXT NOT NULL, `discoveredAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `github_ci_runs` (`id` TEXT NOT NULL, `repository` TEXT NOT NULL, `branch` TEXT NOT NULL, `workflowName` TEXT NOT NULL, `runId` INTEGER NOT NULL, `commitSha` TEXT NOT NULL, `status` TEXT NOT NULL, `conclusion` TEXT NOT NULL, `htmlUrl` TEXT NOT NULL, `artifactUrl` TEXT NOT NULL, `apkType` TEXT NOT NULL, `verifiedSha1` TEXT NOT NULL, `verifiedSha256` TEXT NOT NULL, `errorLogSummary` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `release_history` (`id` TEXT NOT NULL, `runId` INTEGER NOT NULL, `versionName` TEXT NOT NULL, `versionCode` INTEGER NOT NULL, `releaseDateMs` INTEGER NOT NULL, `releaseDateIso` TEXT NOT NULL, `commitSha` TEXT NOT NULL, `applicationId` TEXT NOT NULL, `sha1` TEXT NOT NULL, `sha256` TEXT NOT NULL, `buildResult` TEXT NOT NULL, `artifactLink` TEXT NOT NULL, `fingerprintMatchesRuntime` INTEGER NOT NULL, `sourceJson` TEXT NOT NULL, `verifiedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `trusted_signing_identities` (`id` TEXT NOT NULL, `applicationId` TEXT NOT NULL, `sha1Normalized` TEXT NOT NULL, `sha256Normalized` TEXT NOT NULL, `firstVerifiedAt` INTEGER NOT NULL, `lastVerifiedAt` INTEGER NOT NULL, `releaseBlocked` INTEGER NOT NULL, `pendingCandidateSha1` TEXT NOT NULL, `pendingCandidateSha256` TEXT NOT NULL, `lastStatusMessage` TEXT NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `tool_version_history` (`id` TEXT NOT NULL, `toolId` TEXT NOT NULL, `toolName` TEXT NOT NULL, `version` TEXT NOT NULL, `permissionsCsv` TEXT NOT NULL, `dependenciesCsv` TEXT NOT NULL, `licenseName` TEXT NOT NULL, `healthStatus` TEXT NOT NULL, `securityReviewNote` TEXT NOT NULL, `prBranch` TEXT NOT NULL, `testsPassed` INTEGER NOT NULL, `recordedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_drama_tasks` (`id` TEXT NOT NULL, `platformName` TEXT NOT NULL, `dramaTitle` TEXT NOT NULL, `episodeTitle` TEXT NOT NULL, `officialWatchUrl` TEXT NOT NULL, `durationMinutes` INTEGER NOT NULL, `watchedSeconds` INTEGER NOT NULL, `rewardPoints` INTEGER NOT NULL, `rewardCurrency` TEXT NOT NULL, `rewardAmount` REAL NOT NULL, `status` TEXT NOT NULL, `payoutEvidenceNote` TEXT NOT NULL, `countryAvailabilityCsv` TEXT NOT NULL, `timeSpentMinutes` INTEGER NOT NULL, `isVerifiedPaying` INTEGER NOT NULL, `scamRiskScore` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_ad_tasks` (`id` TEXT NOT NULL, `platformName` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `adFormat` TEXT NOT NULL, `rewardAmountUsd` REAL NOT NULL, `viewingTimeSeconds` INTEGER NOT NULL, `earningsPerMinuteUsd` REAL NOT NULL, `dailyLimitCount` INTEGER NOT NULL, `dailyCompletedCount` INTEGER NOT NULL, `status` TEXT NOT NULL, `platformPayingStatus` TEXT NOT NULL, `lastCreditedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_review_opportunities` (`id` TEXT NOT NULL, `platformName` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `compensationUsd` REAL NOT NULL, `estimatedMinutes` INTEGER NOT NULL, `hourlyEquivalentUsd` REAL NOT NULL, `eligibilityCriteria` TEXT NOT NULL, `eligibleCountriesCsv` TEXT NOT NULL, `submissionStatus` TEXT NOT NULL, `reviewOutline` TEXT NOT NULL, `disclosureIncentiveRequired` INTEGER NOT NULL, `payoutProofVerified` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_global_platforms` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `officialWebsite` TEXT NOT NULL, `category` TEXT NOT NULL, `countryAvailabilityCsv` TEXT NOT NULL, `registrationRequirements` TEXT NOT NULL, `ageRequirements` TEXT NOT NULL, `earningMethod` TEXT NOT NULL, `minWithdrawalUsd` REAL NOT NULL, `paymentMethodsCsv` TEXT NOT NULL, `actualPayoutEvidence` TEXT NOT NULL, `userReviewsAndComplaints` TEXT NOT NULL, `termsAndConditionsSummary` TEXT NOT NULL, `apiAvailability` TEXT NOT NULL, `riskAndScamScore` REAL NOT NULL, `legitimacyStatus` TEXT NOT NULL, `acceptsPakistan` INTEGER NOT NULL, `lastDiscoveredAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_accounts` (`id` TEXT NOT NULL, `platformId` TEXT NOT NULL, `platformName` TEXT NOT NULL, `accountEmail` TEXT NOT NULL, `maskedUsername` TEXT NOT NULL, `credentialSecretAlias` TEXT NOT NULL, `registrationStatus` TEXT NOT NULL, `verificationLevel` TEXT NOT NULL, `genuineCountry` TEXT NOT NULL, `accountRestrictionsNote` TEXT NOT NULL, `lastSessionActiveAt` INTEGER NOT NULL, `requiresUserApprovalForTx` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_reports` (`id` TEXT NOT NULL, `reportType` TEXT NOT NULL, `title` TEXT NOT NULL, `periodStart` INTEGER NOT NULL, `periodEnd` INTEGER NOT NULL, `totalGrossUsd` REAL NOT NULL, `totalNetUsd` REAL NOT NULL, `totalPkr` REAL NOT NULL, `hoursSpent` REAL NOT NULL, `hourlyAverageUsd` REAL NOT NULL, `tasksCompletedCount` INTEGER NOT NULL, `topPerformingPlatformsCsv` TEXT NOT NULL, `scamsDetectedCount` INTEGER NOT NULL, `executiveSummary` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `reconciliation_records` (`id` TEXT NOT NULL, `itemType` TEXT NOT NULL, `referenceId` TEXT NOT NULL, `platformOrProvider` TEXT NOT NULL, `externalReference` TEXT NOT NULL, `reportedAmount` REAL NOT NULL, `actualReceivedAmount` REAL NOT NULL, `discrepancyAmount` REAL NOT NULL, `currency` TEXT NOT NULL, `reconciliationStatus` TEXT NOT NULL, `discrepancyReason` TEXT NOT NULL, `evidenceRef` TEXT NOT NULL, `auditedByAgent` TEXT NOT NULL, `reconciledAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `payment_provider_configs` (`providerKey` TEXT NOT NULL, `displayName` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `isSandboxMode` INTEGER NOT NULL, `merchantIdOrEmail` TEXT NOT NULL, `apiKeyOrPasswordAlias` TEXT NOT NULL, `webhookSecretAlias` TEXT NOT NULL, `endpointUrl` TEXT NOT NULL, `connectionStatus` TEXT NOT NULL, `onboardingRequirements` TEXT NOT NULL, `lastDiagnosticsNote` TEXT NOT NULL, `lastTestedAt` INTEGER NOT NULL, PRIMARY KEY(`providerKey`))",
                        "CREATE TABLE IF NOT EXISTS `financial_alerts` (`id` TEXT NOT NULL, `alertType` TEXT NOT NULL, `title` TEXT NOT NULL, `message` TEXT NOT NULL, `severity` TEXT NOT NULL, `relatedEntityId` TEXT NOT NULL, `isRead` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `double_entry_ledger` (`id` TEXT NOT NULL, `transactionRef` TEXT NOT NULL, `debitAccount` TEXT NOT NULL, `creditAccount` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `description` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_earning_categories` (`id` TEXT NOT NULL, `groupCode` TEXT NOT NULL, `displayName` TEXT NOT NULL, `subcategoriesCsv` TEXT NOT NULL, `primaryAgentRoleId` TEXT NOT NULL, `isLegacyCanonical` INTEGER NOT NULL, `isEnabled` INTEGER NOT NULL, `discoveryKeywordsCsv` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_discovered_opportunities` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `platformName` TEXT NOT NULL, `sourceUrl` TEXT NOT NULL, `sourceChannel` TEXT NOT NULL, `categoryGroup` TEXT NOT NULL, `subcategory` TEXT NOT NULL, `regionBucket` TEXT NOT NULL, `countryCodesCsv` TEXT NOT NULL, `acceptsPakistan` INTEGER NOT NULL, `discoveryDate` INTEGER NOT NULL, `verificationDate` INTEGER, `confidenceLevel` TEXT NOT NULL, `eligibilityEvidence` TEXT NOT NULL, `httpProbeCode` INTEGER, `assignedAgentRoleId` TEXT NOT NULL, `workMode` TEXT NOT NULL, `expectedRevenueUsd` REAL NOT NULL, `actualRevenueUsd` REAL NOT NULL, `platformFeePercent` REAL NOT NULL, `operatingExpenseUsd` REAL NOT NULL, `apiCostUsd` REAL NOT NULL, `taxPercent` REAL NOT NULL, `netProfitUsd` REAL NOT NULL, `estimatedHours` REAL NOT NULL, `paymentDelayDays` INTEGER NOT NULL, `requiredInvestmentUsd` REAL NOT NULL, `availableWorkVolume` INTEGER NOT NULL, `riskLevel` TEXT NOT NULL, `historicalSuccessRate` REAL NOT NULL, `rankScore` REAL NOT NULL, `hasGenuinePaymentHistory` INTEGER NOT NULL, `requiresHumanApproval` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_platform_verifications` (`platformId` TEXT NOT NULL, `platformName` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `isGenuine` INTEGER NOT NULL, `acceptsSelectedCountry` INTEGER NOT NULL, `registrationOpen` INTEGER NOT NULL, `availableWork` TEXT NOT NULL, `requiredSkills` TEXT NOT NULL, `actualPaymentMethodsCsv` TEXT NOT NULL, `minPayoutUsd` REAL NOT NULL, `feesDescription` TEXT NOT NULL, `paymentSchedule` TEXT NOT NULL, `countryRestrictions` TEXT NOT NULL, `requiresIdVerification` INTEGER NOT NULL, `permitsAiAssistedWork` TEXT NOT NULL, `permitsAutomation` TEXT NOT NULL, `termsAndConditionsSummary` TEXT NOT NULL, `supportedCountriesCsv` TEXT NOT NULL, `supportedCurrenciesCsv` TEXT NOT NULL, `pakistanPaymentRailsCsv` TEXT NOT NULL, `globalPaymentRailsCsv` TEXT NOT NULL, `localBankSupport` INTEGER NOT NULL, `taxDocumentation` TEXT NOT NULL, `confidenceLevel` TEXT NOT NULL, `verificationNotes` TEXT NOT NULL, `lastVerifiedAt` INTEGER NOT NULL, PRIMARY KEY(`platformId`))",
                        "CREATE TABLE IF NOT EXISTS `mm_execution_jobs` (`id` TEXT NOT NULL, `opportunityId` TEXT NOT NULL, `platformName` TEXT NOT NULL, `categoryGroup` TEXT NOT NULL, `jobTitle` TEXT NOT NULL, `matchedAgentRoleId` TEXT NOT NULL, `stage` TEXT NOT NULL, `estimatedHours` REAL NOT NULL, `estimatedApiCostUsd` REAL NOT NULL, `expectedNetUsd` REAL NOT NULL, `actualNetUsd` REAL NOT NULL, `deliverableArtifact` TEXT NOT NULL, `qaNotes` TEXT NOT NULL, `requiresHumanApproval` INTEGER NOT NULL, `approvalReason` TEXT NOT NULL, `submissionMode` TEXT NOT NULL, `externalReference` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_ai_software_ventures` (`id` TEXT NOT NULL, `productName` TEXT NOT NULL, `revenueModel` TEXT NOT NULL, `marketNeedSummary` TEXT NOT NULL, `competitorAnalysis` TEXT NOT NULL, `architectureSpec` TEXT NOT NULL, `buildStatus` TEXT NOT NULL, `qaTestSummary` TEXT NOT NULL, `documentationSummary` TEXT NOT NULL, `promoCopySummary` TEXT NOT NULL, `priceUsd` REAL NOT NULL, `activeCustomersCount` INTEGER NOT NULL, `verifiedRevenueUsd` REAL NOT NULL, `openSupportTickets` INTEGER NOT NULL, `requiresHumanApprovalToPublish` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_content_pipeline` (`id` TEXT NOT NULL, `channelPlatform` TEXT NOT NULL, `niche` TEXT NOT NULL, `originalTopic` TEXT NOT NULL, `scriptOutline` TEXT NOT NULL, `productionStage` TEXT NOT NULL, `voiceLicenseNote` TEXT NOT NULL, `thumbnailSpec` TEXT NOT NULL, `seoMetadata` TEXT NOT NULL, `copyrightCheckStatus` TEXT NOT NULL, `youtubePolicyStatus` TEXT NOT NULL, `scheduledPublishAt` INTEGER, `authorizedChannelConnected` INTEGER NOT NULL, `verifiedRevenueUsd` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        "CREATE TABLE IF NOT EXISTS `mm_daily_operations` (`id` TEXT NOT NULL, `runDateLabel` TEXT NOT NULL, `opportunitiesDiscovered` INTEGER NOT NULL, `platformsReverified` INTEGER NOT NULL, `tasksDiscovered` INTEGER NOT NULL, `activeJobsMonitored` INTEGER NOT NULL, `rejectedWorkDetected` INTEGER NOT NULL, `earningsReconciledCount` INTEGER NOT NULL, `recommendedNextActions` TEXT NOT NULL, `status` TEXT NOT NULL, `executedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    ).forEach { db.execSQL(it) }

                    // Insert v10 opportunity record that MUST survive MIGRATION_10_11 intact
                    db.execSQL(
                        "INSERT INTO mm_discovered_opportunities VALUES ('opp_v10','Upwork Kotlin Dev','Upwork','https://upwork.com','FREELANCE','B_FREELANCING','Kotlin','PK','PK,US',1,1000,1000,'VERIFIED_OFFICIAL','Official ToS','200','mm_agent_freelance','MANUAL',100.0,0.0,10.0,0.0,0.0,0.0,90.0,4.0,7,0.0,3,'LOW',0.8,9500.0,1,1,1,1000)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        rawHelper.writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, AetherDatabase::class.java, dbName)
            .addMigrations(
                AetherDatabase.MIGRATION_1_2,
                AetherDatabase.MIGRATION_2_3,
                AetherDatabase.MIGRATION_3_4,
                AetherDatabase.MIGRATION_4_5,
                AetherDatabase.MIGRATION_5_6,
                AetherDatabase.MIGRATION_6_7,
                AetherDatabase.MIGRATION_7_8,
                AetherDatabase.MIGRATION_8_9,
                AetherDatabase.MIGRATION_9_10,
                AetherDatabase.MIGRATION_10_11,
                AetherDatabase.MIGRATION_11_12,
                AetherDatabase.MIGRATION_12_13
            )
            .allowMainThreadQueries()
            .build()

        try {
            val dao = roomDb.dao()
            val opps = dao.getDiscoveredOpportunitiesOnce()
            assertEquals(1, opps.size)
            assertEquals("Upwork Kotlin Dev", opps.first().title)
            assertEquals("", opps.first().requiredSkillsSummary)
            assertEquals(0.0, opps.first().minPayoutUsd, 0.001)

            // Verify all 8 V2 tables exist and pass Room schema validation
            assertTrue(dao.getPhysicalAiContractsOnce().isEmpty())
            assertTrue(dao.getSecurityProgramsOnce().isEmpty())
            assertTrue(dao.getAgentMarketListingsOnce().isEmpty())
            assertTrue(dao.getComputeGpuNodesOnce().isEmpty())
            assertTrue(dao.getGameTestingProjectsOnce().isEmpty())
            assertTrue(dao.getOpenSourceBountiesOnce().isEmpty())
            assertTrue(dao.getGrantsAndCreditsOnce().isEmpty())
            assertTrue(dao.getSocialMonetizationProgramsOnce().isEmpty())
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }
}
