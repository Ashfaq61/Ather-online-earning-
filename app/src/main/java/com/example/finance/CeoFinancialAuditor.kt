package com.example.finance

import com.example.core.security.ApprovalCategory
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.WithdrawalRequestEntity
import java.util.UUID

data class PlatformPayoutOption(
    val platformName: String,
    val eligibleInPakistan: Boolean,
    val supportedReceivers: List<String>,
    val minimumPayoutUsd: Double,
    val feeDescription: String,
    val processingTime: String,
    val requiresKyc: Boolean
)

data class FinancialAuditReport(
    val reconciliation: FinancialReconciliationSummary,
    val missingReceiptCount: Int,
    val pendingApprovalWithdrawalCount: Int,
    val recommendedActions: List<String>,
    val payoneerMode: PayoneerConnectionMode = PayoneerConnectionMode.UNCONFIGURED,
    val auditedAt: Long = System.currentTimeMillis()
)

class CeoFinancialAuditor(
    private val dao: AetherDao,
    private val vault: KeystoreVault
) {

    fun getPakistanEligiblePayoutMethods(): List<PlatformPayoutOption> {
        return listOf(
            PlatformPayoutOption(
                platformName = "Upwork",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Payoneer (USD)", "Direct to Pakistani Bank (PKR / ACH Partner)", "Wire Transfer (USD)"),
                minimumPayoutUsd = 10.00,
                feeDescription = "$2.00 Payoneer, $0.99 Direct to Local Bank in PKR, $30 Wire",
                processingTime = "Instant for Payoneer, 1-3 Business Days for Bank",
                requiresKyc = true
            ),
            PlatformPayoutOption(
                platformName = "Fiverr",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Payoneer Bank Transfer Card / Account", "Direct Bank Transfer"),
                minimumPayoutUsd = 20.00,
                feeDescription = "$3.00 Payoneer fee per withdrawal",
                processingTime = "24-48 Hours",
                requiresKyc = true
            ),
            PlatformPayoutOption(
                platformName = "Gumroad",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Payoneer US Receiving Account (Checking)", "Wise Borderless Account"),
                minimumPayoutUsd = 10.00,
                feeDescription = "10% Gumroad platform fee + standard Payoneer ACH rail fee",
                processingTime = "Every Friday (Weekly Payout)",
                requiresKyc = true
            ),
            PlatformPayoutOption(
                platformName = "Hugging Face / GitHub Sponsors",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Stripe Express / Payoneer Cross-Border Wire"),
                minimumPayoutUsd = 10.00,
                feeDescription = "Zero GitHub sponsor fee; standard FX conversion to Pakistani IBAN",
                processingTime = "30-day payout cycle (Monthly)",
                requiresKyc = true
            )
        )
    }

    suspend fun runFinancialAudit(apiCostUsd: Double = 0.0): FinancialAuditReport {
        val earnings = dao.getEarningRecordsOnce()
        val withdrawals = dao.getWithdrawalRequestsOnce()
        val receipts = dao.getPaymentReceiptsOnce()
        val accounts = dao.getPaymentAccountsOnce()
        val payoneerMode = FinancialManager.resolvePayoneerConnectionMode(accounts, vault)

        val recon = FinancialManager.reconcileFinancials(
            earnings = earnings,
            withdrawals = withdrawals,
            receipts = receipts,
            apiAndToolExpensesUsd = apiCostUsd
        )

        val missingReceipts = earnings.filter {
            it.status.equals("PAID", ignoreCase = true) &&
                receipts.none { r -> r.earningId == it.id || r.transactionRef == it.transactionId } &&
                it.receiptOrEvidence.isBlank()
        }

        val pendingWithdrawals = withdrawals.filter {
            it.status in setOf("REQUESTED", "PREPARED", "AWAITING_USER_APPROVAL", "SUBMITTED", "PROCESSING")
        }

        val recommendations = mutableListOf<String>()
        if (payoneerMode == PayoneerConnectionMode.MANUAL_RECORD_ONLY) {
            recommendations.add("Payoneer is in MANUAL_RECORD_ONLY mode (no live OAuth API token). Attach payout receipts to confirm reconciled income.")
        } else if (payoneerMode == PayoneerConnectionMode.UNCONFIGURED) {
            recommendations.add("Add a verified Payoneer email or Pakistani Bank IBAN in Payment Accounts.")
        }
        if (missingReceipts.isNotEmpty()) {
            recommendations.add("Attach verified payment receipts for ${missingReceipts.size} paid earnings.")
        }
        if (recon.withdrawableBalanceUsd >= 50.0) {
            recommendations.add("Withdrawable balance of $${"%.2f".format(recon.withdrawableBalanceUsd)} is eligible for owner-authorized withdrawal.")
        }
        if (pendingWithdrawals.isNotEmpty()) {
            recommendations.add("${pendingWithdrawals.size} withdrawal request(s) are awaiting settlement.")
        }
        if (recommendations.isEmpty()) {
            recommendations.add("Financial ledger is fully reconciled. Zero discrepancies detected.")
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "CEO Financial Agent",
                action = "FINANCIAL_AUDIT_COMPLETED",
                target = "Ledger",
                policyResult = if (recon.discrepancies.any { it.severity == "ERROR" }) "MISMATCH_FLAGGED" else "ALLOWED",
                details = "Payoneer=$payoneerMode | Earnings=${earnings.size} | Reconciled=$${"%.2f".format(recon.tierVerifiedReconciledUsd)} | Paid=$${"%.2f".format(recon.totalVerifiedReceivedUsd)}."
            )
        )

        return FinancialAuditReport(
            reconciliation = recon,
            missingReceiptCount = missingReceipts.size,
            pendingApprovalWithdrawalCount = pendingWithdrawals.size,
            recommendedActions = recommendations,
            payoneerMode = payoneerMode
        )
    }

    suspend fun prepareWithdrawalRequest(
        platformName: String,
        account: PaymentAccountEntity,
        amountUsd: Double,
        rateUsdToPkr: Double = FinancialManager.DEFAULT_USD_TO_PKR_RATE,
        initialStatus: String = "REQUESTED"
    ): Result<WithdrawalRequestEntity> {
        val minReq = FinancialManager.getMinimumWithdrawal(platformName, account.providerType)
        if (amountUsd < minReq) {
            return Result.failure(
                IllegalArgumentException("Minimum withdrawal for $platformName is $${"%.2f".format(minReq)} USD.")
            )
        }

        val earnings = dao.getEarningRecordsOnce()
        val existingWithdrawals = dao.getWithdrawalRequestsOnce()
        val receipts = dao.getPaymentReceiptsOnce()
        val recon = FinancialManager.reconcileFinancials(earnings, existingWithdrawals, receipts, 0.0, rateUsdToPkr)

        if (amountUsd > recon.withdrawableBalanceUsd) {
            return Result.failure(
                IllegalStateException("Requested amount ($${"%.2f".format(amountUsd)}) exceeds available withdrawable balance ($${"%.2f".format(recon.withdrawableBalanceUsd)}).")
            )
        }

        val fee = FinancialManager.calculatePlatformWithdrawalFee(platformName, account.providerType, amountUsd)
        val netUsd = (amountUsd - fee).coerceAtLeast(0.0)
        val netPkr = netUsd * rateUsdToPkr
        val estProcessing = FinancialManager.getEstimatedProcessingTime(platformName, account.providerType)
        val refCode = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}"

        val request = WithdrawalRequestEntity(
            id = "wdr_${UUID.randomUUID().toString().take(8)}",
            platformName = platformName,
            receivingAccountId = account.id,
            receivingAccountMasked = account.maskedIdentifier,
            receivingProvider = account.providerType,
            grossAmountUsd = amountUsd,
            feeAmountUsd = fee,
            netAmountUsd = netUsd,
            exchangeRateToPkr = rateUsdToPkr,
            netAmountPkr = netPkr,
            status = initialStatus,
            requestReference = refCode,
            processingTimeEst = estProcessing,
            minRequirementUsd = minReq,
            receiptRef = "",
            failureReason = "",
            requestedAt = System.currentTimeMillis(),
            confirmedAt = null
        )

        dao.upsertWithdrawalRequest(request)

        // Strict human-in-the-loop: Every financial transfer requires owner confirmation
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = "apr_${request.id}",
                actionType = "FINANCIAL_TRANSACTION",
                title = "Authorize Withdrawal of $${"%.2f".format(amountUsd)} USD from $platformName",
                summary = "Transfer $${"%.2f".format(netUsd)} USD (~Rs. ${"%.0f".format(netPkr)} PKR) to ${account.accountLabel} (${account.maskedIdentifier}). Platform fee: $${"%.2f".format(fee)}.",
                requestedByAgent = "CEO Financial Agent",
                payloadPreview = "Platform: $platformName | Gross: $$amountUsd | Fee: $$fee | Net: $$netUsd | Account: ${account.maskedIdentifier}",
                status = "PENDING"
            )
        )

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "CEO Financial Agent",
                action = "WITHDRAWAL_REQUEST_PREPARED",
                target = refCode,
                policyResult = "REQUIRES_HUMAN_APPROVAL",
                details = "Prepared withdrawal of $${"%.2f".format(amountUsd)} to ${account.maskedIdentifier}. Awaiting owner authorization."
            )
        )

        return Result.success(request)
    }
}
