package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDatabase
import com.example.data.local.EarningRecordEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentReceiptEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.finance.CeoFinancialAuditor
import com.example.finance.FinancialManager
import com.example.finance.PaymentProviderRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealPaymentEmpireTests {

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
    fun `dashboard computes all 10 metrics accurately and never credits pending or unverified earnings as withdrawable`() {
        val settledWithReceipt = EarningRecordEntity(
            id = "e_settled",
            platformName = "Upwork",
            platformAccount = "acc1",
            taskId = "t1",
            transactionId = "TX-SETTLED-1",
            grossAmount = 100.0,
            platformFees = 2.0,
            netAmount = 98.0,
            currency = "USD",
            exchangeRateToPkr = 278.50,
            amountUsd = 98.0,
            amountPkr = 98.0 * 278.50,
            status = "SETTLED",
            settlementStatus = "SETTLED",
            receiptOrEvidence = "stmt_upwork_1.pdf",
            verificationStatus = "VERIFIED"
        )
        val pendingEarning = EarningRecordEntity(
            id = "e_pending",
            platformName = "Fiverr",
            platformAccount = "acc2",
            taskId = "t2",
            transactionId = "TX-PEND-2",
            grossAmount = 60.0,
            platformFees = 3.0,
            netAmount = 57.0,
            currency = "USD",
            exchangeRateToPkr = 278.50,
            amountUsd = 57.0,
            amountPkr = 57.0 * 278.50,
            status = "PENDING",
            settlementStatus = "PENDING"
        )
        val paidWithoutProof = EarningRecordEntity(
            id = "e_no_proof",
            platformName = "Gumroad",
            platformAccount = "acc3",
            taskId = "t3",
            transactionId = "TX-NOPROOF-3",
            grossAmount = 40.0,
            platformFees = 4.0,
            netAmount = 36.0,
            currency = "USD",
            exchangeRateToPkr = 278.50,
            amountUsd = 36.0,
            amountPkr = 36.0 * 278.50,
            status = "PAID",
            settlementStatus = "VERIFIED",
            receiptOrEvidence = "",
            verificationStatus = "UNVERIFIED"
        )
        val reversedEarning = EarningRecordEntity(
            id = "e_rev",
            platformName = "AffiliateNet",
            platformAccount = "acc4",
            taskId = "t4",
            transactionId = "TX-REV-4",
            grossAmount = 25.0,
            platformFees = 0.0,
            netAmount = 25.0,
            amountUsd = 25.0,
            amountPkr = 25.0 * 278.50,
            status = "REVERSED",
            settlementStatus = "REVERSED"
        )
        val reservedWithdrawal = WithdrawalRequestEntity(
            id = "w_proc",
            platformName = "Upwork",
            receivingAccountId = "acc_jc",
            receivingAccountMasked = "0300••••567",
            receivingProvider = "JAZZCASH",
            grossAmountUsd = 20.0,
            feeAmountUsd = 0.25,
            taxAmountUsd = 0.12,
            netAmountUsd = 19.63,
            netAmountPkr = 19.63 * 278.50,
            status = "PROCESSING",
            requestReference = "WDR-PROC-1"
        )
        val completedWithdrawal = WithdrawalRequestEntity(
            id = "w_done",
            platformName = "Upwork",
            receivingAccountId = "acc_jc",
            receivingAccountMasked = "0300••••567",
            receivingProvider = "JAZZCASH",
            grossAmountUsd = 30.0,
            feeAmountUsd = 0.25,
            taxAmountUsd = 0.18,
            netAmountUsd = 29.57,
            netAmountPkr = 29.57 * 278.50,
            status = "COMPLETED",
            requestReference = "WDR-DONE-1",
            providerTransactionId = "JC-TX-88991"
        )
        val failedWithdrawal = WithdrawalRequestEntity(
            id = "w_fail",
            platformName = "Upwork",
            receivingAccountId = "acc_jc",
            receivingAccountMasked = "0300••••567",
            receivingProvider = "JAZZCASH",
            grossAmountUsd = 10.0,
            feeAmountUsd = 0.25,
            taxAmountUsd = 0.06,
            netAmountUsd = 9.69,
            netAmountPkr = 9.69 * 278.50,
            status = "FAILED",
            requestReference = "WDR-FAIL-1",
            failureReason = "Gateway timeout"
        )

        val recon = FinancialManager.reconcileFinancials(
            earnings = listOf(settledWithReceipt, pendingEarning, paidWithoutProof, reversedEarning),
            withdrawals = listOf(reservedWithdrawal, completedWithdrawal, failedWithdrawal),
            receipts = emptyList(),
            apiAndToolExpensesUsd = 0.0
        )
        val m = recon.dashboardMetrics

        // Settled eligible = 98.0 (paidWithoutProof withheld); reserved = 20.0; completed = 30.0 -> 48.0 withdrawable
        assertEquals(48.0, m.verifiedWithdrawableBalanceUsd, 0.01)
        assertEquals(57.0, m.pendingPaymentsUsd, 0.01)
        assertEquals(20.0, m.processingPaymentsUsd, 0.01)
        assertEquals(20.0, m.reservedFundsUsd, 0.01)
        assertEquals(30.0, m.totalSuccessfullyPaidUsd, 0.01)
        assertEquals(10.0, m.failedPaymentsUsd, 0.01)
        assertEquals(25.0, m.reversedTransactionsUsd, 0.01)
        assertEquals(60.0, m.totalWithdrawalHistoryUsd, 0.01) // 20 + 30 + 10
        assertEquals(3, m.totalWithdrawalCount)
        assertEquals(9.0, m.totalPlatformFeesUsd, 0.01) // 2 + 3 + 4 (reversed ignored)
        assertEquals(191.0, m.lifetimeEarningsUsd, 0.01) // 98 + 36 + 57
        assertTrue(recon.discrepancies.any { it.code == "PAID_WITHOUT_RECEIPT" })
    }

    @Test
    fun `reconciliation detects underpaid, overpaid, fx mismatch, duplicate idempotency, and unmatched receipts`() {
        val eUnder = EarningRecordEntity(
            id = "e_u1",
            platformName = "Upwork",
            platformAccount = "a",
            taskId = "t1",
            transactionId = "TX-UNDER",
            grossAmount = 100.0,
            platformFees = 0.0,
            netAmount = 100.0,
            exchangeRateToPkr = 278.50,
            amountUsd = 100.0,
            amountPkr = 27850.0,
            status = "SETTLED",
            idempotencyKey = "idem_1"
        )
        val rUnder = PaymentReceiptEntity(
            id = "r_u1",
            earningId = "e_u1",
            transactionRef = "TX-UNDER",
            receiptType = "STATEMENT",
            fileName = "u1.pdf",
            fileUriOrPath = "local",
            sha256Hash = "h1",
            actualNetReceived = 92.0
        )
        val eFxMismatch = EarningRecordEntity(
            id = "e_fx",
            platformName = "Fiverr",
            platformAccount = "a",
            taskId = "t2",
            transactionId = "TX-FX",
            grossAmount = 50.0,
            platformFees = 0.0,
            netAmount = 50.0,
            exchangeRateToPkr = 278.50,
            amountUsd = 50.0,
            amountPkr = 10000.0, // Should be 13925.0
            status = "PENDING",
            idempotencyKey = "idem_1" // duplicate idempotency key!
        )
        val rUnmatched = PaymentReceiptEntity(
            id = "r_orphan",
            transactionRef = "TX-ORPHAN-999",
            receiptType = "SCREENSHOT",
            fileName = "orphan.png",
            fileUriOrPath = "local",
            sha256Hash = "h2",
            actualNetReceived = 150.0
        )

        val recon = FinancialManager.reconcileFinancials(
            earnings = listOf(eUnder, eFxMismatch),
            withdrawals = emptyList(),
            receipts = listOf(rUnder, rUnmatched),
            apiAndToolExpensesUsd = 0.0
        )

        assertTrue(recon.discrepancies.any { it.code == "UNDERPAID_TRANSACTION" })
        assertTrue(recon.discrepancies.any { it.code == "FX_CONVERSION_MISMATCH" })
        assertTrue(recon.discrepancies.any { it.code == "DUPLICATE_IDEMPOTENCY_KEY" })
        assertTrue(recon.discrepancies.any { it.code == "UNMATCHED_BANK_RECEIPT" })
        // Unmatched receipt of $150 must NEVER inflate withdrawable cash
        assertTrue(recon.dashboardMetrics.verifiedWithdrawableBalanceUsd < 150.0)
        assertEquals(1, recon.reconciliationRecords.count { it.reconciliationStatus == "PARTIALLY_MATCHED" })
        assertEquals(1, recon.reconciliationRecords.count { it.reconciliationStatus == "DUPLICATE" })
    }

    @Test
    fun `withdrawal lifecycle enforces limits, idempotency, no fake completion, and safe reserve release on fail`() = runTest(testDispatcher) {
        val dao = InMemoryAetherDao()
        val context = RuntimeEnvironment.getApplication()
        val vault = KeystoreVault(context)
        val auditor = CeoFinancialAuditor(dao, vault)

        val account = PaymentAccountEntity(
            id = "acc_raast",
            providerType = "RAAST",
            accountLabel = "Primary Raast",
            encryptedAccountNumber = "enc",
            maskedIdentifier = "PK36 •••• •••• 1234",
            bankOrProviderName = "SBP Raast",
            currency = "PKR",
            isVerified = true,
            isDefault = true
        )
        dao.upsertPaymentAccount(account)
        dao.upsertEarningRecord(
            EarningRecordEntity(
                id = "e_big",
                platformName = "Upwork",
                platformAccount = "a",
                taskId = "t1",
                transactionId = "TX-BIG-1",
                grossAmount = 400.0,
                platformFees = 0.0,
                netAmount = 400.0,
                amountUsd = 400.0,
                amountPkr = 400.0 * 278.50,
                status = "WITHDRAWABLE",
                settlementStatus = "SETTLED",
                receiptOrEvidence = "upwork_stmt_1.pdf",
                verificationStatus = "VERIFIED"
            )
        )

        // 1. Below min ($5) rejected
        assertTrue(auditor.prepareWithdrawalRequest("Upwork", account, 2.0).isFailure)
        // 2. Above max ($2500) rejected
        assertTrue(auditor.prepareWithdrawalRequest("Upwork", account, 3000.0).isFailure)

        // 3. Valid high-value withdrawal ($300 >= $250 threshold) goes to UNDER_REVIEW and reserves funds
        val created = auditor.prepareWithdrawalRequest(
            platformName = "Upwork",
            account = account,
            amountUsd = 300.0,
            idempotencyKey = "idem_wdr_300"
        )
        assertTrue(created.isSuccess)
        val w = created.getOrThrow()
        assertEquals("UNDER_REVIEW", w.status)
        assertEquals(100.0, FinancialManager.reconcileFinancials(dao.getEarningRecordsOnce(), dao.getWithdrawalRequestsOnce(), emptyList(), 0.0).dashboardMetrics.verifiedWithdrawableBalanceUsd, 0.01)

        // 4. Duplicate idempotency key blocked
        val duplicate = auditor.prepareWithdrawalRequest("Upwork", account, 300.0, idempotencyKey = "idem_wdr_300")
        assertTrue(duplicate.isFailure)

        // 5. Attempting COMPLETED without providerTxId or receiptRef is blocked
        val fakeComplete = auditor.transitionWithdrawalStatus(w.id, "COMPLETED")
        assertTrue(fakeComplete.isFailure)

        // 6. Marking FAILED safely releases reserved $300 back to $400 withdrawable
        val failedRes = auditor.transitionWithdrawalStatus(w.id, "FAILED", failureReason = "Bank timeout")
        assertTrue(failedRes.isSuccess)
        assertEquals(400.0, FinancialManager.reconcileFinancials(dao.getEarningRecordsOnce(), dao.getWithdrawalRequestsOnce(), emptyList(), 0.0).dashboardMetrics.verifiedWithdrawableBalanceUsd, 0.01)

        // Double entry ledger recorded both reserve and release
        val ledger = dao.getDoubleEntryLedgerOnce()
        assertTrue(ledger.any { it.debitAccount == "ASSETS:RESERVED_WITHDRAWALS" })
        assertTrue(ledger.any { it.debitAccount == "ASSETS:WITHDRAWABLE_CASH" && it.creditAccount == "ASSETS:RESERVED_WITHDRAWALS" })
    }

    @Test
    fun `saved payment accounts validate Pakistani rails, mask identifiers, reject PINs and OTPs, and enforce default`() = runTest(testDispatcher) {
        assertTrue(FinancialManager.validateAccountDetails("JAZZCASH", "03001234567", "My JazzCash").isSuccess)
        assertTrue(FinancialManager.validateAccountDetails("EASYPAISA", "+923451234567", "My Easypaisa").isSuccess)
        assertTrue(FinancialManager.validateAccountDetails("RAAST", "PK36MEZN0002110105556789", "Raast IBAN").isSuccess)
        assertTrue(FinancialManager.validateAccountDetails("RAAST", "03211234567", "Raast Mobile").isSuccess)

        // Security rejects PIN/MPIN/OTP/Password
        assertTrue(FinancialManager.validateAccountDetails("JAZZCASH", "03001234567", "Wallet PIN 1234").isFailure)
        assertTrue(FinancialManager.validateAccountDetails("EASYPAISA", "mpin:9988", "Easypaisa").isFailure)
        assertTrue(FinancialManager.validateAccountDetails("RAAST", "otp-123456", "Raast").isFailure)

        assertEquals("0300••••567", FinancialManager.maskAccountIdentifier("03001234567", "JAZZCASH"))

        val dao = InMemoryAetherDao()
        dao.upsertPaymentAccount(PaymentAccountEntity("a1", "JAZZCASH", "JC 1", "e1", "0300••••111", "JazzCash", "PKR", isDefault = true))
        dao.upsertPaymentAccount(PaymentAccountEntity("a2", "RAAST", "Raast 2", "e2", "PK36••••222", "SBP Raast", "PKR", isDefault = false))
        dao.setDefaultPaymentAccount("a2")
        val updated = dao.getPaymentAccountsOnce().associateBy { it.id }
        assertFalse(updated["a1"]!!.isDefault)
        assertTrue(updated["a2"]!!.isDefault)
    }

    @Test
    fun `provider webhook hmac sha256 verification validates genuine signatures and rejects tampered payloads`() {
        val secret = "test_integrity_salt_secret"
        val payload = """{"transactionId":"JC-9001","status":"COMPLETED"}"""
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val sig = mac.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

        assertTrue(PaymentProviderRegistry.verifyWebhookHmacSha256(payload, sig, secret))
        assertTrue(PaymentProviderRegistry.verifyWebhookHmacSha256(payload, "sha256=$sig", secret))
        assertFalse(PaymentProviderRegistry.verifyWebhookHmacSha256("""{"transactionId":"JC-9001","status":"FAILED"}""", sig, secret))
        assertFalse(PaymentProviderRegistry.verifyWebhookHmacSha256(payload, "0000deadbeef", secret))
    }

    @Test
    fun `room migration 8 to 9 preserves existing accounts, earnings, and withdrawals cleanly`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "test_migration_8_9_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Build a complete v8 database manually with existing records in payment_accounts, earning_records, and withdrawal_requests
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // V1-V8 tables matching Room's v8 schema before MIGRATION_8_9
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
                        "CREATE TABLE IF NOT EXISTS `mm_reports` (`id` TEXT NOT NULL, `reportType` TEXT NOT NULL, `title` TEXT NOT NULL, `periodStart` INTEGER NOT NULL, `periodEnd` INTEGER NOT NULL, `totalGrossUsd` REAL NOT NULL, `totalNetUsd` REAL NOT NULL, `totalPkr` REAL NOT NULL, `hoursSpent` REAL NOT NULL, `hourlyAverageUsd` REAL NOT NULL, `tasksCompletedCount` INTEGER NOT NULL, `topPerformingPlatformsCsv` TEXT NOT NULL, `scamsDetectedCount` INTEGER NOT NULL, `executiveSummary` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    ).forEach { sql -> db.execSQL(sql) }

                    // V8 payment tables (before MIGRATION_8_9 alters them & adds v9 audit tables)
                    AetherDatabase.MIGRATION_3_4.migrate(db)

                    db.execSQL("INSERT INTO payment_accounts VALUES ('acc_old','JAZZCASH','Legacy JC','enc_old','0300••••999','JazzCash','PKR',1,'Verified',1000,1000)")
                    db.execSQL("INSERT INTO earning_records VALUES ('ern_old','Upwork','a1','task1','TX-OLD',100.0,2.0,98.0,'USD',278.5,98.0,27293.0,'WITHDRAWABLE',1000,'ref1','proof1','VERIFIED',1000,1000)")
                    db.execSQL("INSERT INTO withdrawal_requests VALUES ('wdr_old','Upwork','acc_old','0300••••999','JAZZCASH',50.0,0.25,49.75,278.5,13855.37,'COMPLETED','WDR-OLD','1d',10.0,'rcp1','',1000,1000,1000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        rawHelper.writableDatabase.close()

        // Open with Room v9 executing MIGRATION_8_9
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
            val accounts = dao.getPaymentAccountsOnce()
            val earnings = dao.getEarningRecordsOnce()
            val withdrawals = dao.getWithdrawalRequestsOnce()

            assertEquals(1, accounts.size)
            assertEquals("Legacy JC", accounts.first().accountLabel)
            assertFalse(accounts.first().isDefault)
            assertEquals(1, earnings.size)
            assertEquals("TX-OLD", earnings.first().transactionId)
            assertEquals("PENDING", earnings.first().settlementStatus)
            assertEquals(1, withdrawals.size)
            assertEquals("WDR-OLD", withdrawals.first().requestReference)
            assertEquals(0.0, withdrawals.first().taxAmountUsd, 0.001)
            // Verify new v9 tables exist and are queryable
            assertTrue(dao.getReconciliationRecordsOnce().isEmpty())
            assertTrue(dao.getPaymentProviderConfigsOnce().isEmpty())
            assertTrue(dao.getFinancialAlertsOnce().isEmpty())
            assertTrue(dao.getDoubleEntryLedgerOnce().isEmpty())
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }
}
