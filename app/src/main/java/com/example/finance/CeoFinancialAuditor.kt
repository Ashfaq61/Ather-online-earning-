package com.example.finance

import android.content.Context
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDao
import com.example.data.local.AgentMessageEntity
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.EarningRecordEntity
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
                platformName = "Gumroad / Digital Products",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Payoneer US Receiving Account", "Wise Borderless Account"),
                minimumPayoutUsd = 10.00,
                feeDescription = "10% Gumroad fee + standard Payoneer ACH rail fee",
                processingTime = "Every Friday (Weekly Payout)",
                requiresKyc = true
            ),
            PlatformPayoutOption(
                platformName = "YouTube / Google AdSense",
                eligibleInPakistan = true,
                supportedReceivers = listOf("Pakistani Bank IBAN Wire (USD to PKR)", "Western Union legacy disabled"),
                minimumPayoutUsd = 100.00,
                feeDescription = "Zero AdSense payout fee; receiving Pakistani bank FX spread & IT remittance rate",
                processingTime = "21st - 26th Monthly",
                requiresKyc = true
            ),
            PlatformPayoutOption(
                platformName = "Pakistani Wallets & Raast",
                eligibleInPakistan = true,
                supportedReceivers = listOf("JazzCash", "Easypaisa", "SBP Raast IBAN / Mobile", "Local Bank IBAN"),
                minimumPayoutUsd = 5.00,
                feeDescription = "Raast $0.00 SBP rail; JazzCash/Easypaisa Merchant or Manual settlement",
                processingTime = "Instant (Raast/Merchant API) or 1-24h Manual Verification",
                requiresKyc = true
            )
        )
    }

    suspend fun ensureDefaultProviderConfigsSeeded() {
        val existing = dao.getPaymentProviderConfigsOnce().associateBy { it.providerKey }
        val missing = PaymentProviderRegistry.DEFAULT_PROVIDER_CONFIGS.filter { it.providerKey !in existing }
        if (missing.isNotEmpty()) {
            dao.upsertPaymentProviderConfigs(missing)
        }
    }

    suspend fun runFinancialAudit(apiCostUsd: Double = 0.0, context: Context? = null): FinancialAuditReport {
        ensureDefaultProviderConfigsSeeded()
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

        if (recon.reconciliationRecords.isNotEmpty()) {
            dao.upsertReconciliationRecords(recon.reconciliationRecords)
        }

        // Emit alerts for severe discrepancies (avoid spamming duplicate unread alerts with same entity+code)
        val existingAlerts = dao.getFinancialAlertsOnce()
        for (d in recon.discrepancies) {
            val alreadyOpen = existingAlerts.any {
                !it.isRead && it.relatedEntityId == d.entityRefId && it.alertType == "DISCREPANCY_FLAGGED" && it.message.contains(d.code)
            }
            if (!alreadyOpen) {
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = if (d.code == "PAID_WITHOUT_RECEIPT") "PAYMENT_MISSING" else "DISCREPANCY_FLAGGED",
                    title = "Reconciliation Alert: ${d.code}",
                    message = d.message,
                    severity = if (d.severity == "ERROR") "CRITICAL" else "WARNING",
                    relatedEntityId = d.entityRefId
                )
            }
        }

        val missingReceipts = earnings.filter {
            it.status.uppercase() in setOf("PAID", "SETTLED", "WITHDRAWABLE") &&
                receipts.none { r -> r.earningId == it.id || (it.transactionId.isNotBlank() && r.transactionRef == it.transactionId) } &&
                it.receiptOrEvidence.isBlank()
        }

        val pendingWithdrawals = withdrawals.filter {
            it.status.uppercase() in setOf("REQUESTED", "UNDER_REVIEW", "PREPARED", "AWAITING_USER_APPROVAL", "SUBMITTED", "APPROVED", "PROCESSING")
        }

        val recommendations = mutableListOf<String>()
        if (payoneerMode == PayoneerConnectionMode.MANUAL_RECORD_ONLY) {
            recommendations.add("Payoneer is in MANUAL_RECORD_ONLY mode (no partner API credentials). Attach payout receipts to confirm reconciled income.")
        } else if (payoneerMode == PayoneerConnectionMode.UNCONFIGURED) {
            recommendations.add("Add a verified JazzCash, Easypaisa, Raast, Bank IBAN, or Payoneer account in Saved Payout Accounts.")
        }
        if (missingReceipts.isNotEmpty()) {
            recommendations.add("Attach verified payment receipts for ${missingReceipts.size} paid/settled earning(s) before withdrawal.")
        }
        if (recon.dashboardMetrics.verifiedWithdrawableBalanceUsd >= 10.0) {
            recommendations.add("Verified withdrawable balance of $${"%.2f".format(recon.dashboardMetrics.verifiedWithdrawableBalanceUsd)} is ready for owner-authorized payout.")
        }
        if (pendingWithdrawals.isNotEmpty()) {
            recommendations.add("${pendingWithdrawals.size} withdrawal request(s) currently reserving $${"%.2f".format(recon.dashboardMetrics.reservedFundsUsd)}.")
        }
        if (recon.discrepancies.isNotEmpty()) {
            recommendations.add("${recon.discrepancies.size} reconciliation discrepancy(ies) require human audit review.")
        }
        if (recommendations.isEmpty()) {
            recommendations.add("Financial ledger is fully reconciled. Zero discrepancies detected.")
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_profit_intelligence (Finance Auditor)",
                action = "FINANCIAL_AUDIT_COMPLETED",
                target = "Ledger",
                policyResult = if (recon.discrepancies.any { it.severity == "ERROR" }) "MISMATCH_FLAGGED" else "ALLOWED",
                details = "Payoneer=$payoneerMode | Earnings=${earnings.size} | Withdrawable=$${"%.2f".format(recon.dashboardMetrics.verifiedWithdrawableBalanceUsd)} | Reconciled=$${"%.2f".format(recon.tierVerifiedReconciledUsd)} | Discrepancies=${recon.discrepancies.size}."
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
        idempotencyKey: String = "",
        context: Context? = null
    ): Result<WithdrawalRequestEntity> {
        if (amountUsd <= 0.0 || amountUsd.isNaN() || amountUsd.isInfinite()) {
            return Result.failure(IllegalArgumentException("Withdrawal amount must be a positive number."))
        }
        val minReq = FinancialManager.getMinimumWithdrawal(platformName, account.providerType)
        if (amountUsd < minReq) {
            return Result.failure(
                IllegalArgumentException("Minimum withdrawal for ${account.providerType} / $platformName is $${"%.2f".format(minReq)} USD.")
            )
        }
        val maxReq = FinancialManager.getMaximumWithdrawal()
        if (amountUsd > maxReq) {
            return Result.failure(
                IllegalArgumentException("Requested amount exceeds single-withdrawal limit of $${"%.2f".format(maxReq)} USD.")
            )
        }

        val existingWithdrawals = dao.getWithdrawalRequestsOnce()
        val effectiveIdempotencyKey = idempotencyKey.trim().ifBlank {
            "wdr_${account.id}_${platformName.lowercase()}_${"%.2f".format(amountUsd)}_${System.currentTimeMillis() / 10000L}"
        }
        if (existingWithdrawals.any { it.idempotencyKey == effectiveIdempotencyKey && it.status !in setOf("FAILED", "CANCELLED", "REJECTED") }) {
            return Result.failure(IllegalStateException("Duplicate withdrawal blocked by idempotency protection ($effectiveIdempotencyKey)."))
        }

        val earnings = dao.getEarningRecordsOnce()
        val receipts = dao.getPaymentReceiptsOnce()
        val recon = FinancialManager.reconcileFinancials(earnings, existingWithdrawals, receipts, 0.0, rateUsdToPkr)
        val availableUsd = recon.dashboardMetrics.verifiedWithdrawableBalanceUsd

        if (amountUsd > availableUsd) {
            return Result.failure(
                IllegalStateException("Requested $${"%.2f".format(amountUsd)} exceeds Verified Withdrawable Balance ($${"%.2f".format(availableUsd)}). Only settled, evidence-backed funds are withdrawable.")
            )
        }

        val fee = FinancialManager.calculatePlatformWithdrawalFee(platformName, account.providerType, amountUsd)
        val tax = FinancialManager.calculateWithdrawalTaxUsd(account.providerType, amountUsd)
        val netUsd = (amountUsd - fee - tax).coerceAtLeast(0.0)
        val netPkr = netUsd * rateUsdToPkr
        val estProcessing = FinancialManager.getEstimatedProcessingTime(platformName, account.providerType)
        val refCode = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}"

        val requiresHighValueOrNewAccountReview = amountUsd >= FinancialManager.HIGH_VALUE_APPROVAL_THRESHOLD_USD || !account.isVerified
        val initialStatus = if (requiresHighValueOrNewAccountReview) "UNDER_REVIEW" else "REQUESTED"
        val fraudReason = buildString {
            if (!account.isVerified) append("Unverified destination account. ")
            if (amountUsd >= FinancialManager.HIGH_VALUE_APPROVAL_THRESHOLD_USD) append("High-value transfer >= $${FinancialManager.HIGH_VALUE_APPROVAL_THRESHOLD_USD}. ")
        }.trim()

        val request = WithdrawalRequestEntity(
            id = "wdr_${UUID.randomUUID().toString().take(8)}",
            platformName = platformName,
            receivingAccountId = account.id,
            receivingAccountMasked = account.maskedIdentifier,
            receivingProvider = account.providerType,
            grossAmountUsd = amountUsd,
            feeAmountUsd = fee,
            taxAmountUsd = tax,
            netAmountUsd = netUsd,
            exchangeRateToPkr = rateUsdToPkr,
            netAmountPkr = netPkr,
            status = initialStatus,
            requestReference = refCode,
            processingTimeEst = estProcessing,
            minRequirementUsd = minReq,
            receiptRef = "",
            failureReason = "",
            idempotencyKey = effectiveIdempotencyKey,
            approvedBy = "",
            approvalNotes = fraudReason,
            providerTransactionId = "",
            requestedAt = System.currentTimeMillis(),
            confirmedAt = null
        )

        dao.upsertWithdrawalRequest(request)
        dao.insertDoubleEntryLedger(FinancialManager.buildDoubleEntryForWithdrawal(request, "RESERVED"))

        // Strict human-in-the-loop: Every financial transfer requires owner confirmation
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = "apr_${request.id}",
                actionType = "FINANCIAL_TRANSACTION",
                title = "Authorize Withdrawal $${"%.2f".format(amountUsd)} -> ${account.providerType}",
                summary = "Net $${"%.2f".format(netUsd)} (~Rs. ${"%.0f".format(netPkr)} PKR) to ${account.accountLabel} (${account.maskedIdentifier}). Fee: $${"%.2f".format(fee)}, Tax: $${"%.2f".format(tax)}. ${if (fraudReason.isNotBlank()) "Review Flag: $fraudReason" else ""}",
                requestedByAgent = "mm_agent_treasury (Withdrawal Agent)",
                payloadPreview = "Ref: $refCode | Gross: $$amountUsd | Fee: $$fee | Tax: $$tax | Net: $$netUsd | Dest: ${account.maskedIdentifier}",
                status = "PENDING"
            )
        )

        FinancialNotificationHelper.emitAlert(
            dao = dao,
            context = context,
            alertType = if (requiresHighValueOrNewAccountReview) "SUSPICIOUS_ACTIVITY" else "WITHDRAWAL_REQUESTED",
            title = if (requiresHighValueOrNewAccountReview) "High-Value / Unverified Account Review: $refCode" else "Withdrawal Requested: $refCode",
            message = "$${"%.2f".format(amountUsd)} USD reserved for ${account.providerType} (${account.maskedIdentifier}). Status: $initialStatus.",
            severity = if (requiresHighValueOrNewAccountReview) "WARNING" else "INFO",
            relatedEntityId = request.id
        )

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_treasury",
                action = "WITHDRAWAL_REQUEST_RESERVED",
                target = refCode,
                policyResult = "REQUIRES_HUMAN_APPROVAL",
                details = "Reserved $${"%.2f".format(amountUsd)} for ${account.maskedIdentifier}. Status=$initialStatus. Key=$effectiveIdempotencyKey"
            )
        )

        return Result.success(request)
    }

    suspend fun transitionWithdrawalStatus(
        withdrawalId: String,
        newStatus: String,
        providerTransactionId: String = "",
        receiptRef: String = "",
        failureReason: String = "",
        approvedBy: String = "Human CEO",
        context: Context? = null
    ): Result<WithdrawalRequestEntity> {
        val current = dao.getWithdrawalRequestsOnce().firstOrNull { it.id == withdrawalId }
            ?: return Result.failure(IllegalArgumentException("Withdrawal record not found: $withdrawalId"))

        val target = newStatus.trim().uppercase()
        if (target !in FinancialManager.WITHDRAWAL_LIFECYCLE_STATUSES && target != "PAID") {
            return Result.failure(IllegalArgumentException("Unsupported withdrawal status: $target"))
        }

        // Guard: NEVER mark a withdrawal COMPLETED or PAID without actual provider confirmation / receipt ref
        if (target in setOf("COMPLETED", "PAID") && providerTransactionId.isBlank() && receiptRef.isBlank() && current.providerTransactionId.isBlank() && current.receiptRef.isBlank()) {
            return Result.failure(
                IllegalStateException("Cannot mark withdrawal $target without an actual provider transaction ID or verified receipt reference.")
            )
        }

        val now = System.currentTimeMillis()
        val confirmedAt = if (target in setOf("COMPLETED", "PAID", "RECONCILED")) now else current.confirmedAt
        val updated = current.copy(
            status = target,
            providerTransactionId = providerTransactionId.ifBlank { current.providerTransactionId },
            receiptRef = receiptRef.ifBlank { current.receiptRef },
            failureReason = failureReason.ifBlank { current.failureReason },
            approvedBy = if (target == "APPROVED" || target == "PROCESSING" || target == "COMPLETED") approvedBy else current.approvedBy,
            confirmedAt = confirmedAt,
            updatedAt = now
        )
        dao.upsertWithdrawalRequest(updated)

        when (target) {
            "COMPLETED", "PAID" -> {
                dao.insertDoubleEntryLedger(FinancialManager.buildDoubleEntryForWithdrawal(updated, "COMPLETED"))
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = "WITHDRAWAL_COMPLETED",
                    title = "Withdrawal Completed: ${updated.requestReference}",
                    message = "Confirmed $${"%.2f".format(updated.netAmountUsd)} USD (~Rs. ${"%.0f".format(updated.netAmountPkr)}) settled via ${updated.receivingProvider}. Tx: ${updated.providerTransactionId.ifBlank { updated.receiptRef }}",
                    severity = "SUCCESS",
                    relatedEntityId = updated.id
                )
            }
            "FAILED", "REJECTED", "CANCELLED" -> {
                if (current.status.uppercase() !in setOf("FAILED", "REJECTED", "CANCELLED", "COMPLETED", "PAID")) {
                    dao.insertDoubleEntryLedger(FinancialManager.buildDoubleEntryForWithdrawal(updated, target))
                }
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = "WITHDRAWAL_FAILED",
                    title = "Withdrawal $target: ${updated.requestReference}",
                    message = "Reserved $${"%.2f".format(updated.grossAmountUsd)} USD safely released back to withdrawable balance. Reason: ${updated.failureReason.ifBlank { target }}",
                    severity = if (target == "FAILED") "CRITICAL" else "WARNING",
                    relatedEntityId = updated.id
                )
            }
            "APPROVED" -> {
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = "WITHDRAWAL_APPROVED",
                    title = "Withdrawal Approved: ${updated.requestReference}",
                    message = "Authorized by $approvedBy for $${"%.2f".format(updated.netAmountUsd)} USD to ${updated.receivingAccountMasked}.",
                    severity = "INFO",
                    relatedEntityId = updated.id
                )
            }
            "PROCESSING" -> {
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = "WITHDRAWAL_PROCESSING",
                    title = "Withdrawal Processing: ${updated.requestReference}",
                    message = "Submitted to ${updated.receivingProvider}. Provider Ref: ${updated.providerTransactionId.ifBlank { "Pending webhook" }}.",
                    severity = "INFO",
                    relatedEntityId = updated.id
                )
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = approvedBy,
                action = "WITHDRAWAL_STATUS_$target",
                target = updated.requestReference,
                policyResult = "ALLOWED",
                details = "Transitioned ${current.status} -> $target | ProviderTx=${updated.providerTransactionId} | Receipt=${updated.receiptRef}"
            )
        )

        return Result.success(updated)
    }

    suspend fun runAutonomousFinancialSweep(
        apiCostUsd: Double = 0.0,
        context: Context? = null
    ): FinancialAuditReport {
        val earnings = dao.getEarningRecordsOnce()
        val receipts = dao.getPaymentReceiptsOnce()
        var newlyVerified = 0

        // Payment Verification Agent (mm_agent_compliance): promote verified receipts to VERIFIED/SETTLED
        for (e in earnings) {
            val matchingReceipt = receipts.firstOrNull {
                it.earningId == e.id || (e.transactionId.isNotBlank() && it.transactionRef.equals(e.transactionId, ignoreCase = true))
            }
            if (matchingReceipt != null && e.verificationStatus != "VERIFIED") {
                val updated = e.copy(
                    verificationStatus = "VERIFIED",
                    verificationDate = System.currentTimeMillis(),
                    settlementStatus = if (e.status.uppercase() in setOf("PAID", "SETTLED", "WITHDRAWABLE")) "SETTLED" else "VERIFIED",
                    status = if (e.status.uppercase() in setOf("PENDING", "PENDING_PAYOUT", "SUBMITTED")) "SETTLED" else e.status,
                    receiptOrEvidence = e.receiptOrEvidence.ifBlank { "${matchingReceipt.receiptType}: ${matchingReceipt.fileName}" },
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertEarningRecord(updated)
                FinancialManager.buildDoubleEntryPairsForEarning(updated).forEach {
                    dao.insertDoubleEntryLedger(it)
                }
                FinancialNotificationHelper.emitAlert(
                    dao = dao,
                    context = context,
                    alertType = "PAYMENT_SETTLED",
                    title = "Payment Verified & Settled: ${updated.platformName}",
                    message = "Verified $${"%.2f".format(updated.netAmount)} ${updated.currency} (${updated.transactionId}) against ${matchingReceipt.fileName}.",
                    severity = "SUCCESS",
                    relatedEntityId = updated.id
                )
                newlyVerified++
            }
        }

        // Log A2A coordination across existing specialist financial agents (no duplicate agents created)
        dao.insertAgentMessage(
            AgentMessageEntity(
                id = "a2a_${UUID.randomUUID().toString().take(8)}",
                fromAgent = "mm_agent_scout (Payment Monitoring)",
                toAgent = "mm_agent_profit_intelligence (Reconciliation & Auditor)",
                protocol = "A2A",
                messageType = "FINANCIAL_SWEEP_REPORT",
                payload = "Swept ${earnings.size} earnings ($newlyVerified newly settled); executing strict double-entry reconciliation.",
                permissionChecked = true,
                allowed = true,
                supervisedByCeo = true
            )
        )

        return runFinancialAudit(apiCostUsd = apiCostUsd, context = context)
    }
}
