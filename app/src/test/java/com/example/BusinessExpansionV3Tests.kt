package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.AetherDatabase
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.engine.BusinessExpansionV3Engine
import com.example.moneymatrix.engine.GlobalCategoryRegistry
import com.example.moneymatrix.engine.GlobalCountryEngine
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator
import com.example.moneymatrix.engine.ProfitIntelligenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
class BusinessExpansionV3Tests {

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
    fun `v3 seeding preserves 16 legacy plus 28 extended categories and 15 agents with zero fake settled revenue`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val registry = GlobalCategoryRegistry(dao)
        registry.seedCategoriesIfMissing()

        val categories = dao.getGlobalCategoriesOnce()
        assertEquals(16, categories.count { it.isLegacyCanonical })
        assertEquals(28, categories.count { !it.isLegacyCanonical })
        assertEquals(44, categories.size)

        val orchestrator = MoneyMatrixCeoOrchestrator(
            dao,
            GlobalCountryEngine(),
            ProfitIntelligenceEngine(dao, GlobalCountryEngine())
        )
        assertEquals(15, orchestrator.specialistWorkforce.size)
        assertEquals(15, orchestrator.advancedCapabilityMapping.size)

        val engine = BusinessExpansionV3Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV3IfEmpty("PK")

        assertEquals(5, dao.getV3AgentMarketJobsOnce().size)
        assertEquals(8, dao.getV3ApiProductsOnce().size)
        assertEquals(4, dao.getV3SoftwareProductsOnce().size)
        assertEquals(3, dao.getV3AgencyProjectsOnce().size)
        assertEquals(2, dao.getV3MediaLicensingOnce().size)
        assertEquals(1, dao.getV3SupportDesksOnce().size)
        assertEquals(1, dao.getV3CrmDealsOnce().size)
        assertEquals(1, dao.getV3FinancialLegalOnce().size)
        assertEquals(2, dao.getV3OpportunityHuntsOnce().size)
        assertTrue(dao.getEarningRecordsOnce().isEmpty())

        val pnl = engine.computeExpansionV3PnlSummary(
            financialRecords = dao.getV3FinancialLegalOnce(),
            cryptoLedger = dao.getV3CryptoLedgerOnce(),
            apiProducts = dao.getV3ApiProductsOnce(),
            softwareProducts = dao.getV3SoftwareProductsOnce(),
            agencyProjects = dao.getV3AgencyProjectsOnce(),
            mediaAssets = dao.getV3MediaLicensingOnce(),
            supportDesks = dao.getV3SupportDesksOnce()
        )
        assertEquals(0.0, pnl.settledPkrRevenue, 0.001)
    }

    @Test
    fun `agent marketplaces and segregated crypto ledger exclude unconverted crypto from settled cash until bank converted`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = BusinessExpansionV3Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV3IfEmpty("PK")

        // 1. Crypto job without segregated wallet ref must be blocked
        val blockedCrypto = engine.prepareAndSubmitMarketplaceJob(
            marketplaceName = "Superteam Earn",
            officialUrl = "https://earn.superteam.fun",
            jobTitle = "Solana SDK Docs",
            category = "CRYPTO_BOUNTY",
            assignedAgentRoleId = "mm_agent_freelance",
            settlementAsset = "USDC_CRYPTO",
            budgetAmount = 150.0,
            estimatedFeeUsd = 1.0,
            separateCryptoWalletRef = ""
        )
        assertTrue(blockedCrypto.isFailure)

        // 2. Crypto job WITH segregated wallet succeeds and queues approval
        val queuedJob = engine.prepareAndSubmitMarketplaceJob(
            marketplaceName = "Superteam Earn",
            officialUrl = "https://earn.superteam.fun",
            jobTitle = "Solana SDK Docs",
            category = "CRYPTO_BOUNTY",
            assignedAgentRoleId = "mm_agent_freelance",
            settlementAsset = "USDC_CRYPTO",
            budgetAmount = 150.0,
            estimatedFeeUsd = 1.0,
            separateCryptoWalletRef = "SOL-VAULT-SEGREGATED-01"
        ).getOrThrow()
        assertEquals("AWAITING_APPROVAL", queuedJob.deliverableStatus)
        assertFalse(queuedJob.countsAsSettledPkrIncome)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "V3_AGENT_MARKETPLACE_SUBMISSION" })

        // 3. Record unconverted on-chain receipt: must NOT count as settled cash income
        val unconverted = engine.recordCryptoReceiptAndConvertToCash(
            walletLabel = "SOL-VAULT-SEGREGATED-01",
            networkChain = "SOLANA",
            assetSymbol = "USDC",
            marketplaceJobId = queuedJob.id,
            txHash = "5xTxUnconvertedHash001",
            tokenAmount = 150.0,
            estimatedUsdAtReceipt = 150.0,
            convertToFiatUsd = 0.0,
            bankSettlementRef = ""
        ).getOrThrow()
        assertFalse(unconverted.countsAsSettledCashIncome)
        assertEquals("UNCONVERTED_VOLATILITY_HOLD", unconverted.riskFlag)
        assertTrue(dao.getEarningRecordsOnce().isEmpty())

        // 4. Convert to fiat with bank settlement reference: now settles PKR & earning record
        val converted = engine.recordCryptoReceiptAndConvertToCash(
            walletLabel = "SOL-VAULT-SEGREGATED-01",
            networkChain = "SOLANA",
            assetSymbol = "USDC",
            marketplaceJobId = queuedJob.id,
            txHash = "5xTxConvertedHash002",
            tokenAmount = 150.0,
            estimatedUsdAtReceipt = 150.0,
            convertToFiatUsd = 148.5,
            bankSettlementRef = "PKR-RAAST-BANK-9981"
        ).getOrThrow()
        assertTrue(converted.countsAsSettledCashIncome)
        assertEquals("CONVERTED_TO_FIAT_SETTLED", converted.riskFlag)
        assertTrue(converted.convertedSettledPkr > 0.0)
        assertEquals(1, dao.getEarningRecordsOnce().size)
        assertEquals("SETTLED", dao.getEarningRecordsOnce().first().settlementStatus)
    }

    @Test
    fun `api business factory enforces rpm limits masks keys queues go live approval and bills paid invoices only`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = BusinessExpansionV3Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV3IfEmpty("PK")

        // Exceeding RPM must fail with HTTP 429
        val rateLimited = engine.issueMeteredApiKeyAndRecordUsage(
            apiProductId = "v3_api_urdu_trans",
            customerName = "Acme Localization",
            subscriptionPlan = "SUBSCRIPTION",
            rateLimitRpm = 60,
            callsToRecord = 120,
            callsInCurrentMinute = 75
        )
        assertTrue(rateLimited.isFailure)
        assertTrue(rateLimited.exceptionOrNull()?.message.orEmpty().contains("429"))

        // Open unpaid invoice must issue masked key without counting billed revenue
        val openKey = engine.issueMeteredApiKeyAndRecordUsage(
            apiProductId = "v3_api_urdu_trans",
            customerName = "Lahore Logistics Ltd",
            subscriptionPlan = "SUBSCRIPTION",
            rateLimitRpm = 60,
            callsToRecord = 1000,
            callsInCurrentMinute = 20,
            invoicePaidWithBankRef = ""
        ).getOrThrow()
        assertTrue(openKey.keyPreviewMasked.startsWith("mmk_live_••••"))
        assertEquals("OPEN", openKey.invoiceStatus)
        assertEquals(0.0, dao.getV3ApiProductsOnce().first { it.id == "v3_api_urdu_trans" }.billedRevenueUsd, 0.001)

        // Paid invoice credits billedRevenueUsd + settled earnings
        val paidKey = engine.issueMeteredApiKeyAndRecordUsage(
            apiProductId = "v3_api_urdu_trans",
            customerName = "Karachi Fintech Inc",
            subscriptionPlan = "SUBSCRIPTION",
            rateLimitRpm = 60,
            callsToRecord = 500,
            callsInCurrentMinute = 10,
            invoicePaidWithBankRef = "INV-API-PAID-101"
        ).getOrThrow()
        assertEquals("PAID", paidKey.invoiceStatus)
        assertTrue(dao.getV3ApiProductsOnce().first { it.id == "v3_api_urdu_trans" }.billedRevenueUsd > 0.0)
        assertEquals(1, dao.getEarningRecordsOnce().size)

        val published = engine.publishApiProductForApproval("v3_api_urdu_trans").getOrThrow()
        assertEquals("AWAITING_APPROVAL", published.apiStatus)
        assertTrue(dao.getApprovalsOnce().any { it.actionType == "V3_API_PRODUCT_GO_LIVE" })
    }

    @Test
    fun `software factory agency media firewall support privacy and crm binding gates enforce safety rules`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = BusinessExpansionV3Engine(dao, OpenSourceResearchClient())
        engine.seedExpansionV3IfEmpty("PK")

        // Software factory: bad SemVer or missing tests/docs blocked
        assertTrue(
            engine.advanceSoftwareProductRelease(
                productId = "v3_sw_chrome",
                targetStage = "PUBLISHED",
                versionSemver = "bad-ver",
                automatedTestsPassed = true,
                testsPassSummary = "OK",
                documentationReady = true
            ).isFailure
        )
        assertTrue(
            engine.advanceSoftwareProductRelease(
                productId = "v3_sw_chrome",
                targetStage = "PUBLISHED",
                versionSemver = "1.0.1",
                automatedTestsPassed = false,
                testsPassSummary = "Skipped",
                documentationReady = true
            ).isFailure
        )
        val swRelease = engine.advanceSoftwareProductRelease(
            productId = "v3_sw_chrome",
            targetStage = "PUBLISHED",
            versionSemver = "1.0.1",
            automatedTestsPassed = true,
            testsPassSummary = "All 18 Playwright checks passed",
            documentationReady = true
        ).getOrThrow()
        assertEquals("AWAITING_RELEASE_APPROVAL", swRelease.releaseStage)

        // Agency quote + contract approval request
        val agency = engine.createAgencyQuoteOrContract(
            clientName = "Islamabad Hardware Co",
            marketRegion = "PK",
            serviceOffering = "INVENTORY_SOFTWARE",
            quotedAmountUsd = 480.0,
            maintenancePlanMonthlyUsd = 60.0,
            requestContractApproval = true
        ).getOrThrow()
        assertEquals("AWAITING_CONTRACT_APPROVAL", agency.projectStage)
        assertTrue(agency.quotationNumber.startsWith("MM-PK-"))

        // Media firewall: CNIC/PII or missing consent must block
        assertTrue(
            engine.validateAndQueueMediaAsset(
                assetTitle = "Customer CNIC Scan Archive",
                mediaType = "EDUCATIONAL_DATASET",
                creatorOriginNote = "Raw scan files",
                licenseTerms = "COMMERCIAL",
                copyrightClearVerified = true,
                containsNoUnauthorizedPii = true,
                consentSigned = true,
                pricePerLicenseUsd = 20.0
            ).isFailure
        )
        val cleanMedia = engine.validateAndQueueMediaAsset(
            assetTitle = "Original Urdu UI Voice Prompt Clips",
            mediaType = "URDU_AUDIO",
            creatorOriginNote = "Recorded in-house with actor release",
            licenseTerms = "ROYALTY_FREE_COMMERCIAL",
            copyrightClearVerified = true,
            containsNoUnauthorizedPii = true,
            consentSigned = true,
            pricePerLicenseUsd = 25.0
        ).getOrThrow()
        assertEquals(64, cleanMedia.provenanceRecordHash.length)
        assertEquals("AWAITING_APPROVAL", cleanMedia.catalogStatus)

        // Support desk requires privacyConsentVerified
        assertTrue(
            engine.onboardSupportDesk(
                clientBusinessName = "ShopPK",
                supportedLanguagesCsv = "Urdu,Roman Urdu",
                channelsCsv = "Chat,Tickets",
                monthlyRetainerUsd = 220.0,
                privacyConsentVerified = false,
                piiAccessScopedOnly = true
            ).isFailure
        )
        val supportOk = engine.onboardSupportDesk(
            clientBusinessName = "ShopPK",
            supportedLanguagesCsv = "Urdu,English,Roman Urdu",
            channelsCsv = "Chat,Email,OrderTracking",
            monthlyRetainerUsd = 220.0,
            privacyConsentVerified = true,
            piiAccessScopedOnly = true
        ).getOrThrow()
        assertEquals("AWAITING_APPROVAL", supportOk.serviceStatus)

        // CRM binding contract cannot become CONTRACT_ACTIVE without human CEO approval
        assertTrue(
            engine.advanceCrmDeal(
                dealId = null,
                clientName = "Gulf Traders",
                contactChannel = "Email",
                dealTitle = "Custom CRM Integration",
                targetStage = "CONTRACT_ACTIVE",
                quotationUsd = 900.0,
                contractApprovedByHuman = false
            ).isFailure
        )
        val pendingDeal = engine.advanceCrmDeal(
            dealId = null,
            clientName = "Gulf Traders",
            contactChannel = "Email",
            dealTitle = "Custom CRM Integration",
            targetStage = "CONTRACT_PENDING_APPROVAL",
            quotationUsd = 900.0,
            contractApprovedByHuman = false
        ).getOrThrow()
        assertEquals("CONTRACT_PENDING_APPROVAL", pendingDeal.pipelineStage)
    }

    @Test
    fun `v3 financial pnl excludes grants promo credits and unconverted crypto from settled pkr revenue`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val engine = BusinessExpansionV3Engine(dao, OpenSourceResearchClient())

        val promo = engine.recordFinancialLegalItem(
            recordCategory = "INVOICE_RECORD",
            countryCode = "PK",
            title = "Cloud Startup Promo Credit",
            referenceNumber = "GCP-CREDIT-2026",
            sourceAssetType = "PROMO_CREDIT",
            originalCurrency = "USD",
            originalAmount = 2000.0
        )
        val grant = engine.recordFinancialLegalItem(
            recordCategory = "INVOICE_RECORD",
            countryCode = "PK",
            title = "OSS Non-Cash Compute Grant",
            referenceNumber = "GRANT-2026",
            sourceAssetType = "GRANT_NON_CASH",
            originalCurrency = "USD",
            originalAmount = 1500.0
        )
        val cryptoHold = engine.recordFinancialLegalItem(
            recordCategory = "CURRENCY_RECONCILIATION",
            countryCode = "PK",
            title = "Unconverted USDC Holding",
            referenceNumber = "TX-UNCONV",
            sourceAssetType = "CRYPTO_UNCONVERTED",
            originalCurrency = "USD",
            originalAmount = 500.0
        )
        val settledFiat = engine.recordFinancialLegalItem(
            recordCategory = "INVOICE_RECORD",
            countryCode = "PK",
            title = "Settled Client Wire",
            referenceNumber = "PRC-BANK-7788",
            sourceAssetType = "FIAT_BANK_SETTLED",
            originalCurrency = "USD",
            originalAmount = 100.0,
            taxRatePct = 1.0
        )
        val expense = engine.recordFinancialLegalItem(
            recordCategory = "BUSINESS_EXPENSE",
            countryCode = "PK",
            title = "Server Hosting",
            referenceNumber = "EXP-HOST-01",
            sourceAssetType = "FIAT_BANK_SETTLED",
            originalCurrency = "USD",
            originalAmount = 20.0
        )

        assertFalse(promo.countsAsSettledPkrIncome)
        assertFalse(grant.countsAsSettledPkrIncome)
        assertFalse(cryptoHold.countsAsSettledPkrIncome)
        assertTrue(settledFiat.countsAsSettledPkrIncome)
        assertFalse(expense.countsAsSettledPkrIncome)

        val pnl = engine.computeExpansionV3PnlSummary(
            financialRecords = dao.getV3FinancialLegalOnce(),
            cryptoLedger = dao.getV3CryptoLedgerOnce(),
            apiProducts = dao.getV3ApiProductsOnce(),
            softwareProducts = dao.getV3SoftwareProductsOnce(),
            agencyProjects = dao.getV3AgencyProjectsOnce(),
            mediaAssets = dao.getV3MediaLicensingOnce(),
            supportDesks = dao.getV3SupportDesksOnce()
        )
        val expectedSettledPkr = 100.0 * GlobalCountryEngine.USD_TO_PKR_RATE
        assertEquals(expectedSettledPkr, pnl.settledPkrRevenue, 0.01)
        assertEquals(100.0, pnl.settledUsdEquivalent, 0.01)
        assertEquals(20.0, pnl.operatingExpensesUsd, 0.01)
        assertEquals(1.0, pnl.estimatedTaxDueUsd, 0.01)
        assertEquals(3500.0, pnl.excludedGrantsAndPromoUsd, 0.01)
        assertEquals(79.0, pnl.netProfitUsd, 0.01)
    }

    @Test
    fun `opportunity hunter sweep ingests github huggingface and verified official sites and generates ceo review`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                val jsonType = "application/json; charset=utf-8".toMediaType()
                val (code, body) = when {
                    url.contains("api.github.com") -> 200 to """{"items":[{"id":101,"full_name":"algora/bounty-sdk","description":"Bounty tools","html_url":"https://github.com/algora/bounty-sdk","stargazers_count":320,"language":"TypeScript","pushed_at":"2026-12-01T00:00:00Z","license":{"spdx_id":"MIT"}}]}"""
                    url.contains("huggingface.co/api/models") -> 200 to """[{"id":"openai/whisper-urdu-helper","downloads":8500,"pipeline_tag":"automatic-speech-recognition","lastModified":"2026-12-01","tags":["license:apache-2.0"]}]"""
                    else -> 200 to ""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("OK")
                    .body(body.toResponseBody(jsonType))
                    .build()
            })
            .build()

        val client = OpenSourceResearchClient(client = mockHttp, ioDispatcher = testDispatcher)
        val engine = BusinessExpansionV3Engine(dao, client)
        engine.seedExpansionV3IfEmpty("PK")

        val summary = engine.runOpportunityHunterSweep()
        assertEquals(1, summary.githubHunts)
        assertEquals(1, summary.huggingFaceHunts)
        assertEquals(5, summary.officialSitesVerified)
        assertEquals(7, summary.totalPersisted)
        assertTrue(dao.getV3OpportunityHuntsOnce().any { it.hunterChannel == "GITHUB_API" })
        assertTrue(dao.getV3OpportunityHuntsOnce().any { it.hunterChannel == "HUGGINGFACE_API" })

        val orchestrator = MoneyMatrixCeoOrchestrator(
            dao,
            GlobalCountryEngine(),
            ProfitIntelligenceEngine(dao, GlobalCountryEngine())
        )
        orchestrator.generateAutonomousV3BusinessReview(engine)
        assertTrue(dao.getMoneyMatrixReportsOnce().any { it.reportType == "V3_AUTONOMOUS_CEO_REVIEW" })
    }

    @Test
    fun `room migration 11 to 12 preserves existing v11 data and creates all 11 V3 expansion tables`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "test_migration_11_12_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(11) {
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

                    // Upgrade v10 -> v11 schema (adds 4 columns to mm_discovered_opportunities + 8 V2 tables)
                    AetherDatabase.MIGRATION_10_11.migrate(db)

                    // Insert v11 data that MUST survive MIGRATION_11_12 intact
                    db.execSQL(
                        "INSERT INTO mm_physical_ai_contracts VALUES ('phys_v11','NexOrbit','https://nexorbit.ai','URDU_TRANSCRIPTION','Urdu Speech Cleaning',18.0,2.5,0.5,0.98,45.0,1,1,1,'PAYONEER','VERIFIED','SETTLED','REF-V11',1000)"
                    )
                    db.execSQL(
                        "INSERT INTO mm_discovered_opportunities VALUES ('opp_v11','Upwork Kotlin Dev','Upwork','https://upwork.com','FREELANCE','B_FREELANCING','Kotlin','PK','PK,US',1,1000,1000,'VERIFIED_OFFICIAL','Official ToS','200','mm_agent_freelance','MANUAL',100.0,0.0,10.0,0.0,0.0,0.0,90.0,4.0,7,0.0,3,'LOW',0.8,9500.0,1,1,1,1000,'Kotlin,Compose','PAYONEER',10.0,'Bi-weekly')"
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
            val phys = dao.getPhysicalAiContractsOnce()
            assertEquals(1, phys.size)
            assertEquals("NexOrbit", phys.first().providerName)
            assertEquals(45.0, phys.first().actualSettledUsd, 0.001)

            val opps = dao.getDiscoveredOpportunitiesOnce()
            assertEquals(1, opps.size)
            assertEquals("Kotlin,Compose", opps.first().requiredSkillsSummary)

            // Verify all 11 new V3 tables exist and pass Room schema validation
            assertTrue(dao.getV3AgentMarketJobsOnce().isEmpty())
            assertTrue(dao.getV3CryptoLedgerOnce().isEmpty())
            assertTrue(dao.getV3ApiProductsOnce().isEmpty())
            assertTrue(dao.getV3ApiCustomerKeysOnce().isEmpty())
            assertTrue(dao.getV3SoftwareProductsOnce().isEmpty())
            assertTrue(dao.getV3AgencyProjectsOnce().isEmpty())
            assertTrue(dao.getV3MediaLicensingOnce().isEmpty())
            assertTrue(dao.getV3SupportDesksOnce().isEmpty())
            assertTrue(dao.getV3CrmDealsOnce().isEmpty())
            assertTrue(dao.getV3FinancialLegalOnce().isEmpty())
            assertTrue(dao.getV3OpportunityHuntsOnce().isEmpty())
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }
}
