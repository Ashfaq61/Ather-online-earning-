package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDatabase
import com.example.data.local.EarningRecordEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import com.example.moneymatrix.data.ExecutionJobEntity
import com.example.moneymatrix.engine.GlobalCategoryRegistry
import com.example.moneymatrix.engine.GlobalCountryEngine
import com.example.moneymatrix.engine.GlobalEarningDiscoveryEngine
import com.example.moneymatrix.engine.GlobalPlatformDiscoveryEngine
import com.example.moneymatrix.engine.GlobalWorkExecutionEngine
import com.example.moneymatrix.engine.MoneyMatrixAccountManager
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator
import com.example.moneymatrix.engine.PlatformVerificationEngine
import com.example.moneymatrix.engine.ProfitIntelligenceEngine
import com.example.moneymatrix.engine.ProfitabilityRankingEngine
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
class GlobalEarningEmpire2026Tests {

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
    fun `category registry preserves all 16 canonical categories and adds all 11 families A to K`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val legacyDiscovery = GlobalPlatformDiscoveryEngine(dao)
        assertEquals(16, legacyDiscovery.canonicalCategories.size)

        val registry = GlobalCategoryRegistry(dao)
        registry.seedCategoriesIfMissing()
        val categories = dao.getGlobalCategoriesOnce()

        val legacyCount = categories.count { it.isLegacyCanonical }
        val extendedCount = categories.count { !it.isLegacyCanonical }
        assertEquals(16, legacyCount)
        assertEquals(28, extendedCount)
        assertTrue(categories.any { it.groupCode == "A_AI_ANNOTATION" && it.subcategoriesCsv.contains("Urdu annotation") })
        assertTrue(categories.any { it.groupCode == "D_MICROTASKS" && it.subcategoriesCsv.contains("DarePK") })
        assertTrue(categories.any { it.groupCode == "I_ECOMMERCE" && it.subcategoriesCsv.contains("Daraz") })
        assertTrue(categories.any { it.groupCode == "L_PHYSICAL_AI" && it.subcategoriesCsv.contains("First-person video") && it.discoveryKeywordsCsv.contains("nexorbit") })

        val custom = registry.registerCustomCategory(
            displayName = "Robotics Telemetry QA",
            groupCode = "K_ADDITIONAL",
            subcategoriesCsv = "Sensor annotation,Field validation",
            agentRoleId = "mm_agent_reviews",
            keywordsCsv = "robotics,sensor qa"
        )
        assertEquals(45, dao.getGlobalCategoriesOnce().size)
        assertTrue(custom.isEnabled)
    }

    @Test
    fun `14-point platform verification enforces strict confidence and honest Pakistan and Global rails`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val client = OpenSourceResearchClient()
        val engine = PlatformVerificationEngine(dao, client)

        // Never mark VERIFIED_OFFICIAL when docs/URL are missing
        val searchOnly = PlatformVerificationEngine.VerificationChecklistInput(
            platformId = "pv_search",
            platformName = "RandomSearchHit",
            officialUrl = "https://example.com",
            selectedCountryCode = "PK",
            isGenuineEntity = true,
            acceptsSelectedCountry = true,
            registrationOpen = true,
            availableWork = "Tasks",
            requiredSkills = "General",
            actualPaymentMethods = listOf("PAYONEER"),
            minPayoutUsd = 10.0,
            feesDescription = "5%",
            paymentSchedule = "Monthly",
            countryRestrictions = "Global",
            requiresIdVerification = true,
            permitsAiAssistedWork = "DISCLOSURE_REQUIRED",
            permitsAutomation = "NO_AUTOMATION",
            termsSummary = "Standard ToS",
            supportedCountries = listOf("PK", "US"),
            supportedCurrencies = listOf("USD"),
            taxDocumentation = "W-8BEN",
            hasVerifiedOfficialUrl = false,
            hasOfficialDocsAndTos = false
        )
        assertEquals(PlatformVerificationEngine.CONF_UNVERIFIED, engine.evaluateConfidenceLevel(searchOnly))

        // Upfront fee scam is strictly REJECTED
        val scam = searchOnly.copy(
            hasVerifiedOfficialUrl = true,
            hasOfficialDocsAndTos = true,
            upfrontFeeRequired = true
        )
        assertEquals(PlatformVerificationEngine.CONF_REJECTED, engine.evaluateConfidenceLevel(scam))

        // Country mismatch requires eligibility check
        val mismatch = searchOnly.copy(
            hasVerifiedOfficialUrl = true,
            hasOfficialDocsAndTos = true,
            acceptsSelectedCountry = false
        )
        assertEquals(PlatformVerificationEngine.CONF_ELIGIBILITY_CHECK, engine.evaluateConfidenceLevel(mismatch))

        // Full official platform achieves VERIFIED_OFFICIAL
        val verified = searchOnly.copy(hasVerifiedOfficialUrl = true, hasOfficialDocsAndTos = true)
        val profile = engine.verifyAndPersistPlatform(verified, performLiveHttpProbe = false)
        assertEquals(PlatformVerificationEngine.CONF_VERIFIED_OFFICIAL, profile.confidenceLevel)

        // Pakistan rails NEVER assume JazzCash/Easypaisa if platform only lists Payoneer
        assertFalse(profile.pakistanPaymentRailsCsv.contains("JazzCash (direct"))
        assertTrue(profile.pakistanPaymentRailsCsv.contains("Payoneer"))
        assertFalse(profile.globalPaymentRailsCsv.contains("PayPal"))

        // Global US rail omits PayPal when PK is selected, includes PayPal when US is selected
        val usRails = engine.filterSupportedGlobalRails(listOf("PAYPAL", "STRIPE_CONNECT", "PAYONEER"), "US")
        assertTrue(usRails.any { it.contains("PayPal") })
        assertTrue(usRails.any { it.contains("Stripe Connect") })
    }

    @Test
    fun `7-factor profitability ranking computes net profit and orders strictly by eligibility and history`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val rankingEngine = ProfitabilityRankingEngine(dao)

        val pkVerified = DiscoveredOpportunityEntity(
            id = "opp_pk_yes",
            title = "PK Eligible Verified",
            platformName = "Upwork",
            sourceUrl = "https://www.upwork.com",
            sourceChannel = "FREELANCE_MARKETPLACE",
            categoryGroup = "B_FREELANCING",
            subcategory = "Upwork",
            regionBucket = "PK",
            countryCodesCsv = "PK,US",
            acceptsPakistan = true,
            discoveryDate = 1000L,
            verificationDate = 1000L,
            confidenceLevel = PlatformVerificationEngine.CONF_VERIFIED_OFFICIAL,
            eligibilityEvidence = "Official ToS",
            assignedAgentRoleId = "mm_agent_freelance",
            workMode = "MANUAL_WORKFLOW",
            expectedRevenueUsd = 100.0,
            platformFeePercent = 10.0,
            operatingExpenseUsd = 5.0,
            apiCostUsd = 2.0,
            taxPercent = 0.0,
            estimatedHours = 5.0,
            paymentDelayDays = 7,
            requiredInvestmentUsd = 0.0,
            availableWorkVolume = 3,
            riskLevel = "LOW",
            hasGenuinePaymentHistory = true
        )
        val nonEligibleHighGross = pkVerified.copy(
            id = "opp_pk_no",
            title = "US Only Giant Bounty",
            platformName = "USResearchOnly",
            countryCodesCsv = "US",
            acceptsPakistan = false,
            expectedRevenueUsd = 2000.0
        )
        dao.upsertDiscoveredOpportunities(listOf(nonEligibleHighGross, pkVerified))

        val jobs = listOf(
            ExecutionJobEntity(
                id = "j1", opportunityId = "opp_pk_yes", platformName = "Upwork",
                categoryGroup = "B_FREELANCING", jobTitle = "Client 1",
                matchedAgentRoleId = "mm_agent_freelance", stage = "CLIENT_APPROVED",
                estimatedHours = 4.0, estimatedApiCostUsd = 1.0, expectedNetUsd = 83.0
            ),
            ExecutionJobEntity(
                id = "j2", opportunityId = "opp_pk_yes", platformName = "Upwork",
                categoryGroup = "B_FREELANCING", jobTitle = "Client 2",
                matchedAgentRoleId = "mm_agent_freelance", stage = "REJECTED",
                estimatedHours = 4.0, estimatedApiCostUsd = 1.0, expectedNetUsd = 83.0
            )
        )
        dao.upsertExecutionJob(jobs[0])
        dao.upsertExecutionJob(jobs[1])

        val breakdown = rankingEngine.computeBreakdown(pkVerified, "PK", jobs, emptyList())
        // 100 - 10% (10) - 5 - 2 = 83.0 net
        assertEquals(83.0, breakdown.projectedNetProfitUsd, 0.01)
        assertEquals(16.6, breakdown.hourlyProjectedUsd, 0.01)
        assertEquals(0.5, breakdown.historicalSuccessRate, 0.01)
        assertTrue(breakdown.incomeDisclaimer.contains("No income is guaranteed"))

        val ranked = rankingEngine.recalculateAndPersistRankings("PK")
        assertEquals("opp_pk_yes", ranked.first().id)
    }

    @Test
    fun `execution engine enforces human approval on submission and rejects unverified earnings`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val context = RuntimeEnvironment.getApplication()
        val vault = KeystoreVault(context)
        val client = OpenSourceResearchClient()
        val verifier = PlatformVerificationEngine(dao, client)
        val discovery = GlobalEarningDiscoveryEngine(dao, client, verifier)
        val ranking = ProfitabilityRankingEngine(dao)
        val exec = GlobalWorkExecutionEngine(dao, vault, client, discovery, ranking)

        discovery.seedGlobalBaselineCatalogIfEmpty("PK")
        val opps = dao.getDiscoveredOpportunitiesOnce()
        assertTrue(opps.size >= 11)
        assertTrue(opps.all { it.sourceUrl.isNotBlank() && it.discoveryDate > 0L && it.eligibilityEvidence.isNotBlank() })

        val opp = opps.first()
        val job = exec.stageExecutionJobFromOpportunity(
            opportunity = opp,
            jobTitle = "Deliver Kotlin Audit Report",
            estimatedHours = 4.0,
            estimatedApiCostUsd = 0.50,
            deliverableNotes = "Full architecture & security review markdown"
        )
        assertEquals("DELIVERABLE_PREPARED", job.stage)
        assertTrue(job.requiresHumanApproval)

        // Attempting SUBMITTED routes to AWAITING_HUMAN_APPROVAL + creates ApprovalRequestEntity
        val submitAttempt = exec.advanceJobStage(job.id, "SUBMITTED", qaNotes = "QA clean")
        assertTrue(submitAttempt.isSuccess)
        assertEquals("AWAITING_HUMAN_APPROVAL", submitAttempt.getOrThrow().stage)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "WORK_SUBMISSION_OR_CONTRACT" && it.status == "PENDING" })

        // Recording earnings without external reference or positive USD must fail
        assertTrue(exec.advanceJobStage(job.id, "EARNING_RECORDED", externalReference = "", actualNetUsd = 50.0).isFailure)
        assertTrue(exec.advanceJobStage(job.id, "EARNING_RECORDED", externalReference = "ORD-1", actualNetUsd = 0.0).isFailure)

        // Valid verified earning records as PENDING settlement (never auto-settled)
        val recorded = exec.advanceJobStage(job.id, "EARNING_RECORDED", externalReference = "ORD-7781", actualNetUsd = 95.0)
        assertTrue(recorded.isSuccess)
        val earning = dao.getEarningRecordsOnce().first { it.taskId == job.id }
        assertEquals("PENDING", earning.settlementStatus)
        assertEquals(95.0, earning.amountUsd, 0.01)
    }

    @Test
    fun `ai software factory gates publishing and content pipeline blocks fake engagement and copyright bypass`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val context = RuntimeEnvironment.getApplication()
        val vault = KeystoreVault(context)
        val client = OpenSourceResearchClient()
        val verifier = PlatformVerificationEngine(dao, client)
        val discovery = GlobalEarningDiscoveryEngine(dao, client, verifier)
        val ranking = ProfitabilityRankingEngine(dao)
        val exec = GlobalWorkExecutionEngine(dao, vault, client, discovery, ranking)

        // 1. AI Software Business Factory publish gate
        val venture = exec.createAiSoftwareVenture(
            productName = "Urdu Invoice SaaS",
            revenueModel = "SUBSCRIPTION",
            marketNeedSummary = "SMBs in PK need Raast-ready billing",
            competitorAnalysis = "Existing tools lack Urdu PDF & Raast QR",
            architectureSpec = "Ktor + PostgreSQL + PDFBox",
            priceUsd = 19.0
        )
        val pubAttempt = exec.advanceSoftwareVentureStage(venture.id, "PUBLISHED", qaSummary = "100% unit tests passed")
        assertTrue(pubAttempt.isSuccess)
        assertEquals("AWAITING_APPROVAL", pubAttempt.getOrThrow().buildStatus)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "PUBLISH_AI_SOFTWARE_PRODUCT" })

        // 2. Content Pipeline strictly blocks fake views/subscribers/click bots
        val blocked = exec.createContentPipelineItem(
            channelPlatform = "YOUTUBE",
            niche = "Tech",
            originalTopic = "How to buy subscribers and fake view bots",
            scriptOutline = "Use auto view scripts",
            seoMetadata = "watch time bot"
        )
        assertTrue(blocked.isFailure)

        // 3. Legitimate video blocked from publish until Copyright + Policy pass
        val valid = exec.createContentPipelineItem(
            channelPlatform = "YOUTUBE",
            niche = "Android Dev",
            originalTopic = "Kotlin Coroutines Production Patterns",
            scriptOutline = "Structured concurrency and flows",
            seoMetadata = "kotlin,android,coroutines"
        ).getOrThrow()
        val earlyPublish = exec.updateContentPipelineStage(valid.id, "PUBLISHED")
        assertTrue(earlyPublish.isFailure)

        val compliantPublish = exec.updateContentPipelineStage(
            itemId = valid.id,
            stage = "SCHEDULED_PUBLISH",
            copyrightStatus = "PASSED_ORIGINAL",
            policyStatus = "COMPLIANT",
            thumbnailSpec = "Clean schematic diagram"
        )
        assertTrue(compliantPublish.isSuccess)
        assertEquals("SCHEDULED_PUBLISH", compliantPublish.getOrThrow().productionStage)
    }

    @Test
    fun `account onboarding blocks spoofing and workforce retains all 15 specialist agents`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val context = RuntimeEnvironment.getApplication()
        val vault = KeystoreVault(context)

        val accountManager = MoneyMatrixAccountManager(dao, vault)
        assertTrue(
            accountManager.prepareAccountRegistrationPackage(
                platformName = "Upwork",
                genuineCountry = "US via proxy",
                legalFullName = "Fake Burner",
                desiredUsername = "spoof99",
                primarySkills = "Kotlin"
            ).isFailure
        )

        val pkg = accountManager.prepareAccountRegistrationPackage(
            platformName = "Outlier AI",
            genuineCountry = "Pakistan",
            legalFullName = "Tariq Mehmood",
            desiredUsername = "tariq_ml_pk",
            primarySkills = "Urdu RLHF, Kotlin"
        ).getOrThrow()
        assertTrue(pkg.requiresHumanApprovalToCreate)
        assertTrue(pkg.usernameRuleValid)
        assertTrue(pkg.requiredDocuments.any { it.contains("CNIC") })

        val countryEngine = GlobalCountryEngine()
        val profitEngine = ProfitIntelligenceEngine(dao, countryEngine)
        val orchestrator = MoneyMatrixCeoOrchestrator(dao, countryEngine, profitEngine)
        assertEquals(15, orchestrator.specialistWorkforce.size)
        assertEquals(15, orchestrator.advancedCapabilityMapping.size)

        // Offline-safe daily ops run
        val client = OpenSourceResearchClient()
        val exec = GlobalWorkExecutionEngine(
            dao = dao,
            vault = vault,
            researchClient = client,
            discoveryEngine = GlobalEarningDiscoveryEngine(dao, client, PlatformVerificationEngine(dao, client)),
            rankingEngine = ProfitabilityRankingEngine(dao)
        )
        val daily = exec.runDailyAutonomousOperations(selectedCountry = "PK", runLiveNetwork = false)
        assertEquals("COMPLETED", daily.status)
        assertEquals(1, dao.getDailyOperationsOnce().size)
    }

    @Test
    fun `room migration 9 to 10 preserves existing v9 data and creates all 7 new empire tables`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "test_migration_9_10_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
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
                        "CREATE TABLE IF NOT EXISTS `double_entry_ledger` (`id` TEXT NOT NULL, `transactionRef` TEXT NOT NULL, `debitAccount` TEXT NOT NULL, `creditAccount` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `description` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    ).forEach { sql -> db.execSQL(sql) }

                    // Insert v9 records that MUST survive MIGRATION_9_10 intact
                    db.execSQL(
                        "INSERT INTO payment_accounts VALUES ('acc_v9','RAAST','Primary Raast V9','enc_v9','PK36••••9999','SBP Raast','PKR',1,'Verified',1,'Tariq','03001234567','PK36MEZN000000001234',1000,1000)"
                    )
                    db.execSQL(
                        "INSERT INTO earning_records VALUES ('ern_v9','Upwork','acc_v9','task_v9','TX-V9-1',120.0,12.0,108.0,'USD',278.5,108.0,30078.0,'SETTLED',1000,'ref_v9','receipt_v9.pdf','VERIFIED','Upwork Client','FREELANCING','mm_agent_freelance','SETTLED',1000,'idem_v9',1000,1000)"
                    )
                    db.execSQL(
                        "INSERT INTO mm_global_platforms VALUES ('plat_v9','Upwork Global','https://upwork.com','FREELANCING','PK,US,UK','KYC','18+','Hourly & Fixed',1.0,'PAYONEER,BANK','Verified','High','Standard','API',95.0,'VERIFIED_LEGITIMATE',1,1000,1000)"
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
            // Legacy v9 data preserved cleanly
            val accounts = dao.getPaymentAccountsOnce()
            assertEquals(1, accounts.size)
            assertEquals("Primary Raast V9", accounts.first().accountLabel)

            val earnings = dao.getEarningRecordsOnce()
            assertEquals(1, earnings.size)
            assertEquals("TX-V9-1", earnings.first().transactionId)

            val platforms = dao.getGlobalPlatformsOnce()
            assertEquals(1, platforms.size)
            assertEquals("Upwork Global", platforms.first().name)

            // All 7 new v10 tables exist and work with Room schema validation
            assertTrue(dao.getGlobalCategoriesOnce().isEmpty())
            assertTrue(dao.getDiscoveredOpportunitiesOnce().isEmpty())
            assertTrue(dao.getPlatformVerificationsOnce().isEmpty())
            assertTrue(dao.getExecutionJobsOnce().isEmpty())
            assertTrue(dao.getAiSoftwareVenturesOnce().isEmpty())
            assertTrue(dao.getContentPipelineOnce().isEmpty())
            assertTrue(dao.getDailyOperationsOnce().isEmpty())
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }
}
