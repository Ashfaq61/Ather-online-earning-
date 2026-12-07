package com.example.finance

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.core.security.SecretStore
import com.example.data.local.DoubleEntryLedgerEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentReceiptEntity
import com.example.data.local.ReconciliationRecordEntity
import com.example.data.local.WithdrawalRequestEntity
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class PayoneerConnectionMode(val label: String) {
    UNCONFIGURED("UNCONFIGURED"),
    MANUAL_RECORD_ONLY("MANUAL_RECORD_ONLY"),
    AUTHORIZED_API_SESSION("AUTHORIZED_API_SESSION")
}

data class RealFinancialDashboardMetrics(
    val verifiedWithdrawableBalanceUsd: Double,
    val verifiedWithdrawableBalancePkr: Double,
    val pendingPaymentsUsd: Double,
    val processingPaymentsUsd: Double,
    val totalSuccessfullyPaidUsd: Double,
    val lifetimeEarningsUsd: Double,
    val reservedFundsUsd: Double,
    val failedPaymentsUsd: Double,
    val reversedTransactionsUsd: Double,
    val totalWithdrawalHistoryUsd: Double,
    val totalWithdrawalCount: Int,
    val totalPlatformFeesUsd: Double,
    val totalTaxesUsd: Double,
    val verifiedEarningsUsd: Double,
    val settledEarningsUsd: Double,
    val exchangeRateUsdToPkr: Double
)

data class FinancialReconciliationSummary(
    val totalEstimatedUsd: Double,
    val totalApprovedUsd: Double,
    val totalPendingPayoutsUsd: Double,
    val totalVerifiedReceivedUsd: Double,
    val withdrawableBalanceUsd: Double,
    val totalWithdrawnUsd: Double,
    val totalExpensesUsd: Double,
    val totalPlatformFeesUsd: Double,
    val actualNetProfitUsd: Double,
    val totalVerifiedReceivedPkr: Double,
    val withdrawableBalancePkr: Double,
    val actualNetProfitPkr: Double,
    val exchangeRateUsdToPkr: Double,
    val rateTimestamp: Long,
    val discrepancies: List<ReconciliationDiscrepancy>,
    // 7-Tier Honest Revenue Separation
    val tierEstimatedUsd: Double = totalEstimatedUsd,
    val tierPlatformPendingUsd: Double = totalPendingPayoutsUsd,
    val tierPlatformApprovedUsd: Double = totalApprovedUsd,
    val tierPlatformPaidUsd: Double = totalVerifiedReceivedUsd,
    val tierPayoneerReceivedUsd: Double = 0.0,
    val tierBankReceivedUsd: Double = 0.0,
    val tierVerifiedReconciledUsd: Double = 0.0,
    // Real Payment Empire Dashboard Metrics (Module 1)
    val dashboardMetrics: RealFinancialDashboardMetrics = RealFinancialDashboardMetrics(
        verifiedWithdrawableBalanceUsd = withdrawableBalanceUsd,
        verifiedWithdrawableBalancePkr = withdrawableBalancePkr,
        pendingPaymentsUsd = totalEstimatedUsd + totalApprovedUsd + totalPendingPayoutsUsd,
        processingPaymentsUsd = 0.0,
        totalSuccessfullyPaidUsd = totalWithdrawnUsd,
        lifetimeEarningsUsd = totalVerifiedReceivedUsd,
        reservedFundsUsd = 0.0,
        failedPaymentsUsd = 0.0,
        reversedTransactionsUsd = 0.0,
        totalWithdrawalHistoryUsd = totalWithdrawnUsd,
        totalWithdrawalCount = 0,
        totalPlatformFeesUsd = totalPlatformFeesUsd,
        totalTaxesUsd = 0.0,
        verifiedEarningsUsd = totalVerifiedReceivedUsd,
        settledEarningsUsd = totalVerifiedReceivedUsd,
        exchangeRateUsdToPkr = exchangeRateUsdToPkr
    ),
    val reconciliationRecords: List<ReconciliationRecordEntity> = emptyList()
)

data class ReconciliationDiscrepancy(
    val code: String,
    val severity: String, // WARNING, ERROR, NOTICE
    val message: String,
    val entityRefId: String
)

object FinancialManager {

    const val DEFAULT_USD_TO_PKR_RATE = 278.50
    const val MAX_SINGLE_WITHDRAWAL_USD = 2500.00
    const val HIGH_VALUE_APPROVAL_THRESHOLD_USD = 250.00
    const val PAYONEER_API_TOKEN_ALIAS = "payoneer_oauth_token"

    val SUPPORTED_EARNING_SOURCES = listOf(
        "YouTube / Google AdSense",
        "Advertising Network",
        "Affiliate Marketing",
        "Freelancing",
        "Survey & Reward Platform",
        "AI Software Sales",
        "Digital Product Sales",
        "Client Payment",
        "Usability & App Testing"
    )

    val WITHDRAWAL_LIFECYCLE_STATUSES = listOf(
        "REQUESTED",
        "UNDER_REVIEW",
        "APPROVED",
        "PROCESSING",
        "COMPLETED",
        "FAILED",
        "REJECTED",
        "CANCELLED",
        "REVERSED"
    )

    val SUPPORTED_FX_TO_USD = mapOf(
        "USD" to 1.0,
        "PKR" to (1.0 / DEFAULT_USD_TO_PKR_RATE),
        "EUR" to 1.08,
        "GBP" to 1.27,
        "AED" to 0.2723,
        "SAR" to 0.2666
    )

    fun convertToUsd(amount: Double, currency: String): Double {
        val factor = SUPPORTED_FX_TO_USD[currency.trim().uppercase()] ?: 1.0
        return amount * factor
    }

    fun convertUsdToPkr(amountUsd: Double, rateUsdToPkr: Double = DEFAULT_USD_TO_PKR_RATE): Double {
        return amountUsd * rateUsdToPkr
    }

    fun resolvePayoneerConnectionMode(
        accounts: List<PaymentAccountEntity>,
        secretStore: SecretStore? = null
    ): PayoneerConnectionMode {
        val hasApiToken = secretStore?.hasSecret(PAYONEER_API_TOKEN_ALIAS) == true
        if (hasApiToken) return PayoneerConnectionMode.AUTHORIZED_API_SESSION
        val hasPayoneerAccount = accounts.any { it.providerType.equals("PAYONEER", ignoreCase = true) }
        return if (hasPayoneerAccount) PayoneerConnectionMode.MANUAL_RECORD_ONLY else PayoneerConnectionMode.UNCONFIGURED
    }

    fun maskAccountIdentifier(raw: String, providerType: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Not configured"
        return when (providerType.uppercase()) {
            "PAYONEER", "WISE", "PAYPAL" -> {
                if (trimmed.contains("@")) {
                    val parts = trimmed.split("@")
                    val user = parts[0]
                    val domain = parts.getOrNull(1) ?: ""
                    val maskedUser = if (user.length <= 3) "${user.first()}***" else "${user.take(3)}***"
                    "$maskedUser@$domain"
                } else {
                    if (trimmed.length <= 6) "••••${trimmed.takeLast(2)}"
                    else "${trimmed.take(2)}••••${trimmed.takeLast(4)}"
                }
            }
            "JAZZCASH", "EASYPAISA" -> {
                val digits = trimmed.replace(Regex("[^0-9+]"), "")
                if (digits.length >= 7) "${digits.take(4)}••••${digits.takeLast(3)}"
                else "••••${digits.takeLast(3)}"
            }
            "RAAST" -> {
                val clean = trimmed.replace(" ", "").uppercase()
                if (clean.startsWith("PK") && clean.length >= 16) {
                    "${clean.take(4)} •••• •••• ${clean.takeLast(4)}"
                } else if (clean.length >= 7) {
                    "${clean.take(4)}••••${clean.takeLast(3)}"
                } else {
                    "••••${clean.takeLast(3)}"
                }
            }
            "PAKISTAN_BANK" -> {
                val clean = trimmed.replace(" ", "").uppercase()
                if (clean.length >= 16) {
                    val prefix = clean.take(4)
                    val suffix = clean.takeLast(4)
                    "$prefix •••• •••• •••• $suffix"
                } else {
                    "•••• ${clean.takeLast(4)}"
                }
            }
            else -> {
                if (trimmed.length <= 6) "••••${trimmed.takeLast(2)}"
                else "${trimmed.take(2)}••••${trimmed.takeLast(4)}"
            }
        }
    }

    fun validateAccountDetails(providerType: String, identifier: String, label: String): Result<Unit> {
        val trimmed = identifier.trim()
        if (label.isBlank()) return Result.failure(IllegalArgumentException("Account label is required."))
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Account number, IBAN, or email is required."))

        // Strictly reject wallet PINs, OTPs, MPINs, passwords, or CVVs
        val lower = "$trimmed $label".lowercase()
        val forbiddenTerms = listOf("password", "secret", "mpin", "pin", "cvv", "otp", "passcode")
        if (forbiddenTerms.any { lower.contains(it) }) {
            return Result.failure(
                SecurityException("Security violation: Never enter wallet PINs, MPINs, OTPs, passwords, or card CVVs.")
            )
        }

        return when (providerType.uppercase()) {
            "PAYONEER", "PAYPAL", "WISE" -> {
                if (!trimmed.contains("@") && trimmed.length < 5) {
                    Result.failure(IllegalArgumentException("Please enter a valid $providerType email or account ID."))
                } else {
                    Result.success(Unit)
                }
            }
            "JAZZCASH", "EASYPAISA" -> {
                val digits = trimmed.replace(Regex("[\\s-]"), "")
                val validPkMobile = Regex("^(\\+923|923|03)[0-9]{9}$").matches(digits)
                if (!validPkMobile) {
                    Result.failure(IllegalArgumentException("$providerType account must be a valid Pakistani mobile number (e.g. 03001234567)."))
                } else {
                    Result.success(Unit)
                }
            }
            "RAAST" -> {
                val clean = trimmed.replace(Regex("[\\s-]"), "").uppercase()
                val validPkMobile = Regex("^(\\+923|923|03)[0-9]{9}$").matches(clean)
                val validIban = clean.startsWith("PK") && clean.length in 20..28
                if (!validPkMobile && !validIban) {
                    Result.failure(IllegalArgumentException("Raast ID must be a registered Pakistani mobile number (03XXXXXXXXX) or 24-char IBAN (PK...)."))
                } else {
                    Result.success(Unit)
                }
            }
            "PAKISTAN_BANK" -> {
                val clean = trimmed.replace(" ", "").uppercase()
                if (clean.startsWith("PK") && clean.length in 20..28) {
                    Result.success(Unit)
                } else if (clean.length in 10..24 && clean.all { it.isDigit() || it.isLetter() }) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalArgumentException("Pakistani bank account must be a valid 24-character IBAN (e.g. PK36MEZN...) or account number."))
                }
            }
            else -> Result.success(Unit)
        }
    }

    fun calculatePlatformWithdrawalFee(platformName: String, providerType: String, amountUsd: Double): Double {
        if (amountUsd <= 0.0) return 0.0
        val p = platformName.lowercase()
        val prov = providerType.lowercase()

        return when {
            prov.contains("raast") -> 0.0 // Raast P2P/local instant rail has zero SBP fee
            prov.contains("jazzcash") || prov.contains("easypaisa") -> (amountUsd * 0.005).coerceAtLeast(0.25)
            p.contains("upwork") && prov.contains("payoneer") -> 2.00
            p.contains("upwork") && prov.contains("bank") -> 0.99
            p.contains("fiverr") && prov.contains("payoneer") -> 3.00
            p.contains("fiverr") && prov.contains("bank") -> 1.00
            p.contains("gumroad") -> (amountUsd * 0.035) + 0.30
            prov.contains("payoneer") -> 1.50
            prov.contains("wise") -> 0.39 + (amountUsd * 0.0045)
            else -> (amountUsd * 0.015).coerceAtLeast(1.0)
        }
    }

    fun calculateWithdrawalTaxUsd(providerType: String, amountUsd: Double): Double {
        if (amountUsd <= 0.0) return 0.0
        return when (providerType.uppercase()) {
            "JAZZCASH", "EASYPAISA" -> (amountUsd * 0.006) // Estimated telecom/WHT settlement fee slice
            "PAKISTAN_BANK", "RAAST" -> (amountUsd * 0.0025) // Pakistan IT remittance / withholding slice
            else -> 0.0
        }
    }

    fun getMinimumWithdrawal(platformName: String, providerType: String): Double {
        val p = platformName.lowercase()
        val prov = providerType.lowercase()
        return when {
            prov.contains("jazzcash") || prov.contains("easypaisa") || prov.contains("raast") -> 5.00
            p.contains("upwork") -> 10.00
            p.contains("fiverr") -> 20.00
            p.contains("gumroad") -> 10.00
            p.contains("hugging") -> 10.00
            p.contains("github") -> 100.00
            else -> 10.00
        }
    }

    fun getMaximumWithdrawal(): Double = MAX_SINGLE_WITHDRAWAL_USD

    fun getEstimatedProcessingTime(platformName: String, providerType: String): String {
        val prov = providerType.lowercase()
        return when {
            prov.contains("raast") -> "Instant (SBP Raast) when provider active"
            prov.contains("jazzcash") || prov.contains("easypaisa") -> "Instant to 30 Mins (Merchant API / Manual)"
            prov.contains("payoneer") -> "Instant to 2 Hours"
            prov.contains("wise") -> "1 Business Day"
            prov.contains("bank") -> "1 to 3 Business Days"
            else -> "2 to 5 Business Days"
        }
    }

    fun computeSha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(content.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun isEarningSettledAndEligible(e: EarningRecordEntity): Boolean {
        val st = e.status.uppercase()
        val settle = e.settlementStatus.uppercase()
        return st in setOf("SETTLED", "WITHDRAWABLE", "PAID", "RECONCILED") ||
            settle in setOf("SETTLED", "WITHDRAWABLE")
    }

    fun reconcileFinancials(
        earnings: List<EarningRecordEntity>,
        withdrawals: List<WithdrawalRequestEntity>,
        receipts: List<PaymentReceiptEntity>,
        apiAndToolExpensesUsd: Double,
        exchangeRateUsdToPkr: Double = DEFAULT_USD_TO_PKR_RATE
    ): FinancialReconciliationSummary {
        var estimatedUsd = 0.0
        var approvedUsd = 0.0
        var pendingPayoutsUsd = 0.0
        var verifiedReceivedUsd = 0.0
        var verifiedOnlyUsd = 0.0
        var settledEligibleUsd = 0.0
        var reversedUsd = 0.0
        var platformFeesUsd = 0.0
        var verifiedReconciledUsd = 0.0

        val discrepancies = mutableListOf<ReconciliationDiscrepancy>()
        val reconRecords = mutableListOf<ReconciliationRecordEntity>()

        val seenTxIds = mutableSetOf<String>()
        val seenIdempotencyKeys = mutableSetOf<String>()

        earnings.forEach { e ->
            val st = e.status.uppercase()
            val settle = e.settlementStatus.uppercase()
            var hasDuplicate = false

            if (e.transactionId.isNotBlank() && !seenTxIds.add(e.transactionId.trim().uppercase())) {
                hasDuplicate = true
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "DUPLICATE_TXN_ID",
                        severity = "ERROR",
                        message = "Duplicate transaction ID detected: ${e.transactionId}",
                        entityRefId = e.id
                    )
                )
            }
            if (e.idempotencyKey.isNotBlank() && !seenIdempotencyKeys.add(e.idempotencyKey.trim())) {
                hasDuplicate = true
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "DUPLICATE_IDEMPOTENCY_KEY",
                        severity = "ERROR",
                        message = "Duplicate earning idempotency key detected: ${e.idempotencyKey}",
                        entityRefId = e.id
                    )
                )
            }

            if (st !in setOf("REJECTED", "REVERSED")) {
                platformFeesUsd += e.platformFees
            }

            val expectedNet = (e.grossAmount - e.platformFees).coerceAtLeast(0.0)
            val feeMismatch = abs(expectedNet - e.netAmount) > 0.05
            if (feeMismatch) {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "FEE_MATH_MISMATCH",
                        severity = "WARNING",
                        message = "Net amount ($${e.netAmount}) != Gross ($${e.grossAmount}) - Fees ($${e.platformFees})",
                        entityRefId = e.id
                    )
                )
            }

            val expectedPkr = e.netAmount * e.exchangeRateToPkr
            val fxMismatch = e.amountPkr > 0.0 && abs(expectedPkr - e.amountPkr) > 5.0
            if (fxMismatch) {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "FX_CONVERSION_MISMATCH",
                        severity = "WARNING",
                        message = "Currency FX mismatch on ${e.transactionId}: expected ~Rs. ${"%.2f".format(expectedPkr)}, stored Rs. ${"%.2f".format(e.amountPkr)}",
                        entityRefId = e.id
                    )
                )
            }

            val matchingReceipt = receipts.firstOrNull {
                it.earningId == e.id || (e.transactionId.isNotBlank() && it.transactionRef.equals(e.transactionId, ignoreCase = true))
            }

            val actualAmountFromReceipt = matchingReceipt?.actualNetReceived ?: if (e.receiptOrEvidence.isNotBlank()) e.netAmount else 0.0
            val amountDelta = if (matchingReceipt != null) matchingReceipt.actualNetReceived - e.netAmount else 0.0
            val reconStatus = when {
                hasDuplicate -> "DUPLICATE"
                st == "REVERSED" || settle == "REVERSED" || st == "DISPUTED" || settle == "DISPUTED" -> "DISPUTED"
                st in setOf("PAID", "SETTLED", "WITHDRAWABLE", "RECONCILED") && matchingReceipt == null && e.receiptOrEvidence.isBlank() -> "MISSING"
                matchingReceipt != null && abs(amountDelta) > 0.05 -> "PARTIALLY_MATCHED"
                feeMismatch || fxMismatch -> "REQUIRES_REVIEW"
                matchingReceipt != null && st == "RECONCILED" -> "SETTLED"
                matchingReceipt != null || (e.receiptOrEvidence.isNotBlank() && isEarningSettledAndEligible(e)) -> "MATCHED"
                else -> "REQUIRES_REVIEW"
            }

            val reason = when (reconStatus) {
                "DUPLICATE" -> "Duplicate transaction ID or idempotency key detected."
                "DISPUTED" -> "Transaction marked REVERSED or DISPUTED."
                "MISSING" -> "Marked paid/settled but missing receipt/bank confirmation evidence."
                "PARTIALLY_MATCHED" -> if (amountDelta < 0) "Underpaid by $${"%.2f".format(-amountDelta)} vs platform report." else "Overpaid by $${"%.2f".format(amountDelta)} vs platform report."
                "REQUIRES_REVIEW" -> if (feeMismatch) "Gross/Fees/Net calculation mismatch." else if (fxMismatch) "PKR FX conversion mismatch." else "Awaiting settlement verification."
                else -> "Matched with verified ledger and evidence."
            }

            if (reconStatus == "PARTIALLY_MATCHED") {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = if (amountDelta < 0) "UNDERPAID_TRANSACTION" else "OVERPAID_TRANSACTION",
                        severity = "ERROR",
                        message = "${e.platformName} (${e.transactionId}): $reason",
                        entityRefId = e.id
                    )
                )
            }

            reconRecords.add(
                ReconciliationRecordEntity(
                    id = "rec_ern_${e.id}",
                    itemType = "EARNING",
                    referenceId = e.id,
                    platformOrProvider = e.platformName,
                    externalReference = e.transactionId.ifBlank { e.paymentReference },
                    reportedAmount = e.netAmount,
                    actualReceivedAmount = actualAmountFromReceipt,
                    discrepancyAmount = e.netAmount - actualAmountFromReceipt,
                    currency = e.currency,
                    reconciliationStatus = reconStatus,
                    discrepancyReason = reason,
                    evidenceRef = matchingReceipt?.fileName ?: e.receiptOrEvidence,
                    auditedByAgent = e.responsibleAgentId.ifBlank { "mm_agent_profit_intelligence" }
                )
            )

            // Strict Balance Rules (Module 4) — Never credit duplicates, unmatched, or reversed funds
            if (!hasDuplicate) {
                when (st) {
                    "PENDING", "ESTIMATED", "IN_PROGRESS", "SUBMITTED" -> estimatedUsd += e.netAmount
                    "APPROVED" -> approvedUsd += e.netAmount
                    "PENDING_PAYOUT" -> pendingPayoutsUsd += e.netAmount
                    "VERIFIED" -> {
                        verifiedOnlyUsd += e.netAmount
                        approvedUsd += e.netAmount
                    }
                    "REVERSED", "DISPUTED" -> reversedUsd += e.netAmount
                    "PAID", "SETTLED" -> {
                        verifiedReceivedUsd += e.netAmount
                        val hasAuthenticatedProof = matchingReceipt != null || e.receiptOrEvidence.isNotBlank() || e.verificationStatus == "VERIFIED"
                        if (hasAuthenticatedProof) {
                            settledEligibleUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                            verifiedReconciledUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                        } else {
                            discrepancies.add(
                                ReconciliationDiscrepancy(
                                    code = "PAID_WITHOUT_RECEIPT",
                                    severity = "WARNING",
                                    message = "Earning ${e.transactionId} marked $st without authenticated receipt proof — withheld from withdrawable balance.",
                                    entityRefId = e.id
                                )
                            )
                        }
                    }
                    "WITHDRAWABLE" -> {
                        verifiedReceivedUsd += e.netAmount
                        settledEligibleUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                        if (matchingReceipt != null || e.receiptOrEvidence.isNotBlank()) {
                            verifiedReconciledUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                        }
                    }
                    "WITHDRAWN", "RECONCILED" -> {
                        verifiedReceivedUsd += e.netAmount
                        settledEligibleUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                        if (matchingReceipt != null || e.receiptOrEvidence.isNotBlank()) {
                            verifiedReconciledUsd += (matchingReceipt?.actualNetReceived ?: e.netAmount)
                        }
                    }
                }
            }
        }

        // Unmatched receipts check (Module 3 — Never automatically credit an unmatched receipt)
        receipts.forEach { r ->
            val linkedEarning = earnings.any { it.id == r.earningId || (it.transactionId.isNotBlank() && it.transactionId.equals(r.transactionRef, ignoreCase = true)) }
            val linkedWithdrawal = withdrawals.any { it.id == r.withdrawalId || it.requestReference.equals(r.transactionRef, ignoreCase = true) || it.receiptRef.equals(r.transactionRef, ignoreCase = true) }
            if (!linkedEarning && !linkedWithdrawal) {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "UNMATCHED_BANK_RECEIPT",
                        severity = "WARNING",
                        message = "Unmatched receipt '${r.transactionRef}' ($${"%.2f".format(r.actualNetReceived)}) — cannot auto-credit without source earning.",
                        entityRefId = r.id
                    )
                )
                reconRecords.add(
                    ReconciliationRecordEntity(
                        id = "rec_rcp_${r.id}",
                        itemType = "BANK_DEPOSIT",
                        referenceId = r.id,
                        platformOrProvider = r.receiptType,
                        externalReference = r.transactionRef,
                        reportedAmount = 0.0,
                        actualReceivedAmount = r.actualNetReceived,
                        discrepancyAmount = -r.actualNetReceived,
                        currency = r.currency,
                        reconciliationStatus = "REQUIRES_REVIEW",
                        discrepancyReason = "Unmatched deposit/receipt with no linked earning or withdrawal record.",
                        evidenceRef = r.fileName,
                        auditedByAgent = "mm_agent_profit_intelligence"
                    )
                )
            }
        }

        // Compute withdrawals across all honest lifecycle stages + Module 1 metrics
        var totalWithdrawnUsd = 0.0
        var reservedFundsUsd = 0.0
        var failedWithdrawalsUsd = 0.0
        var totalTaxesUsd = 0.0
        var totalWithdrawalHistoryUsd = 0.0
        var payoneerReceivedUsd = 0.0
        var bankReceivedUsd = 0.0
        val seenWithdrawalKeys = mutableSetOf<String>()

        withdrawals.forEach { w ->
            val st = w.status.uppercase()
            totalWithdrawalHistoryUsd += w.grossAmountUsd

            if (w.idempotencyKey.isNotBlank() && !seenWithdrawalKeys.add(w.idempotencyKey)) {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "DUPLICATE_WITHDRAWAL_KEY",
                        severity = "ERROR",
                        message = "Duplicate withdrawal idempotency key: ${w.idempotencyKey}",
                        entityRefId = w.id
                    )
                )
            }

            when (st) {
                "PAID", "COMPLETED", "RECONCILED" -> {
                    totalWithdrawnUsd += w.grossAmountUsd
                    totalTaxesUsd += w.taxAmountUsd
                    if (w.receivingProvider.contains("PAYONEER", ignoreCase = true)) {
                        payoneerReceivedUsd += w.netAmountUsd
                    } else if (w.receivingProvider.contains("BANK", ignoreCase = true) || w.receivingProvider.contains("RAAST", ignoreCase = true)) {
                        bankReceivedUsd += w.netAmountUsd
                    }
                    val linkedReceipt = receipts.firstOrNull {
                        it.withdrawalId == w.id || (w.receiptRef.isNotBlank() && it.transactionRef.equals(w.receiptRef, ignoreCase = true))
                    }
                    if (st == "RECONCILED" && linkedReceipt != null) {
                        verifiedReconciledUsd = maxOf(verifiedReconciledUsd, linkedReceipt.actualNetReceived)
                    }
                    reconRecords.add(
                        ReconciliationRecordEntity(
                            id = "rec_wdr_${w.id}",
                            itemType = "WITHDRAWAL",
                            referenceId = w.id,
                            platformOrProvider = w.receivingProvider,
                            externalReference = w.providerTransactionId.ifBlank { w.requestReference },
                            reportedAmount = w.netAmountUsd,
                            actualReceivedAmount = linkedReceipt?.actualNetReceived ?: w.netAmountUsd,
                            discrepancyAmount = 0.0,
                            currency = "USD",
                            reconciliationStatus = if (linkedReceipt != null || w.providerTransactionId.isNotBlank() || w.receiptRef.isNotBlank()) "SETTLED" else "MATCHED",
                            discrepancyReason = "Confirmed payout via ${w.receivingProvider}.",
                            evidenceRef = w.receiptRef.ifBlank { w.providerTransactionId },
                            auditedByAgent = "mm_agent_treasury"
                        )
                    )
                }
                "REQUESTED", "PREPARED", "UNDER_REVIEW", "AWAITING_USER_APPROVAL", "SUBMITTED", "PROCESSING", "APPROVED" -> {
                    reservedFundsUsd += w.grossAmountUsd
                }
                "FAILED", "REJECTED" -> {
                    failedWithdrawalsUsd += w.grossAmountUsd
                    reconRecords.add(
                        ReconciliationRecordEntity(
                            id = "rec_wdr_${w.id}",
                            itemType = "WITHDRAWAL",
                            referenceId = w.id,
                            platformOrProvider = w.receivingProvider,
                            externalReference = w.requestReference,
                            reportedAmount = w.grossAmountUsd,
                            actualReceivedAmount = 0.0,
                            discrepancyAmount = w.grossAmountUsd,
                            currency = "USD",
                            reconciliationStatus = "DISPUTED",
                            discrepancyReason = w.failureReason.ifBlank { "Withdrawal $st — reserved funds released safely." },
                            evidenceRef = w.requestReference,
                            auditedByAgent = "mm_agent_treasury"
                        )
                    )
                }
                "REVERSED" -> {
                    reversedUsd += w.grossAmountUsd
                }
            }
        }

        val withdrawableBalanceUsd = (settledEligibleUsd - reservedFundsUsd - totalWithdrawnUsd).coerceAtLeast(0.0)
        val totalExpensesUsd = apiAndToolExpensesUsd + platformFeesUsd + totalTaxesUsd
        val actualNetProfitUsd = verifiedReceivedUsd - totalExpensesUsd
        val totalPendingUsd = estimatedUsd + approvedUsd + pendingPayoutsUsd

        val metrics = RealFinancialDashboardMetrics(
            verifiedWithdrawableBalanceUsd = withdrawableBalanceUsd,
            verifiedWithdrawableBalancePkr = withdrawableBalanceUsd * exchangeRateUsdToPkr,
            pendingPaymentsUsd = totalPendingUsd,
            processingPaymentsUsd = reservedFundsUsd,
            totalSuccessfullyPaidUsd = totalWithdrawnUsd,
            lifetimeEarningsUsd = verifiedReceivedUsd + totalPendingUsd,
            reservedFundsUsd = reservedFundsUsd,
            failedPaymentsUsd = failedWithdrawalsUsd,
            reversedTransactionsUsd = reversedUsd,
            totalWithdrawalHistoryUsd = totalWithdrawalHistoryUsd,
            totalWithdrawalCount = withdrawals.size,
            totalPlatformFeesUsd = platformFeesUsd,
            totalTaxesUsd = totalTaxesUsd,
            verifiedEarningsUsd = verifiedOnlyUsd + verifiedReceivedUsd,
            settledEarningsUsd = settledEligibleUsd,
            exchangeRateUsdToPkr = exchangeRateUsdToPkr
        )

        return FinancialReconciliationSummary(
            totalEstimatedUsd = estimatedUsd,
            totalApprovedUsd = approvedUsd,
            totalPendingPayoutsUsd = pendingPayoutsUsd,
            totalVerifiedReceivedUsd = verifiedReceivedUsd,
            withdrawableBalanceUsd = withdrawableBalanceUsd,
            totalWithdrawnUsd = totalWithdrawnUsd,
            totalExpensesUsd = totalExpensesUsd,
            totalPlatformFeesUsd = platformFeesUsd,
            actualNetProfitUsd = actualNetProfitUsd,
            totalVerifiedReceivedPkr = verifiedReceivedUsd * exchangeRateUsdToPkr,
            withdrawableBalancePkr = withdrawableBalanceUsd * exchangeRateUsdToPkr,
            actualNetProfitPkr = actualNetProfitUsd * exchangeRateUsdToPkr,
            exchangeRateUsdToPkr = exchangeRateUsdToPkr,
            rateTimestamp = System.currentTimeMillis(),
            discrepancies = discrepancies,
            tierEstimatedUsd = estimatedUsd,
            tierPlatformPendingUsd = pendingPayoutsUsd,
            tierPlatformApprovedUsd = approvedUsd,
            tierPlatformPaidUsd = verifiedReceivedUsd,
            tierPayoneerReceivedUsd = payoneerReceivedUsd,
            tierBankReceivedUsd = bankReceivedUsd,
            tierVerifiedReconciledUsd = verifiedReconciledUsd,
            dashboardMetrics = metrics,
            reconciliationRecords = reconRecords
        )
    }

    fun exportToCsv(
        earnings: List<EarningRecordEntity>,
        withdrawals: List<WithdrawalRequestEntity>,
        accounts: List<PaymentAccountEntity>,
        reconciliations: List<ReconciliationRecordEntity> = emptyList()
    ): String {
        val sb = StringBuilder()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val accountMap = accounts.associateBy { it.id }

        sb.append("MONEY MATRIX EMPIRE — OFFICIAL FINANCIAL LEDGER, RECONCILIATION & TAX EXPORT\n")
        sb.append("Exported At: ${sdf.format(Date())}\n")
        sb.append("Currency Basis: USD & PKR\n\n")

        sb.append("--- SECTION 1: EARNINGS LEDGER (WITH SOURCE & AGENT ATTRIBUTION) ---\n")
        sb.append("Date,Platform,Payer,Category,Agent,Task ID,Transaction ID,Gross,Fees,Net,Currency,Status,Settlement,Verified At,Payment Ref,Evidence,PKR Amount\n")
        earnings.forEach { e ->
            val dateStr = sdf.format(Date(e.createdAt))
            val verStr = e.verificationDate?.let { sdf.format(Date(it)) } ?: "N/A"
            sb.append("\"$dateStr\",")
            sb.append("\"${e.platformName}\",")
            sb.append("\"${e.payerName.ifBlank { e.platformAccount }}\",")
            sb.append("\"${e.earningCategory.ifBlank { "General" }}\",")
            sb.append("\"${e.responsibleAgentId.ifBlank { "Unassigned" }}\",")
            sb.append("\"${e.taskId}\",")
            sb.append("\"${e.transactionId}\",")
            sb.append("${"%.2f".format(e.grossAmount)},")
            sb.append("${"%.2f".format(e.platformFees)},")
            sb.append("${"%.2f".format(e.netAmount)},")
            sb.append("\"${e.currency}\",")
            sb.append("\"${e.status}\",")
            sb.append("\"${e.settlementStatus}\",")
            sb.append("\"$verStr\",")
            sb.append("\"${e.paymentReference}\",")
            sb.append("\"${e.receiptOrEvidence}\",")
            sb.append("${"%.2f".format(e.amountPkr)}\n")
        }

        sb.append("\n--- SECTION 2: WITHDRAWAL REQUESTS ---\n")
        sb.append("Date,Platform,Receiving Account,Provider,Gross USD,Fee USD,Tax USD,Net USD,Status,Ref Code,Provider Tx ID,Approved By,Net PKR\n")
        withdrawals.forEach { w ->
            val dateStr = sdf.format(Date(w.requestedAt))
            val acc = accountMap[w.receivingAccountId]
            val accLabel = acc?.maskedIdentifier ?: w.receivingAccountMasked
            sb.append("\"$dateStr\",")
            sb.append("\"${w.platformName}\",")
            sb.append("\"$accLabel\",")
            sb.append("\"${w.receivingProvider}\",")
            sb.append("${"%.2f".format(w.grossAmountUsd)},")
            sb.append("${"%.2f".format(w.feeAmountUsd)},")
            sb.append("${"%.2f".format(w.taxAmountUsd)},")
            sb.append("${"%.2f".format(w.netAmountUsd)},")
            sb.append("\"${w.status}\",")
            sb.append("\"${w.requestReference}\",")
            sb.append("\"${w.providerTransactionId}\",")
            sb.append("\"${w.approvedBy}\",")
            sb.append("${"%.2f".format(w.netAmountPkr)}\n")
        }

        if (reconciliations.isNotEmpty()) {
            sb.append("\n--- SECTION 3: RECONCILIATION AUDIT ---\n")
            sb.append("Type,Platform/Provider,External Ref,Reported,Actual,Delta,Status,Reason\n")
            reconciliations.forEach { r ->
                sb.append("\"${r.itemType}\",\"${r.platformOrProvider}\",\"${r.externalReference}\",")
                sb.append("${"%.2f".format(r.reportedAmount)},${"%.2f".format(r.actualReceivedAmount)},${"%.2f".format(r.discrepancyAmount)},")
                sb.append("\"${r.reconciliationStatus}\",\"${r.discrepancyReason}\"\n")
            }
        }

        return sb.toString()
    }

    fun exportToPdfFile(
        context: Context,
        summary: FinancialReconciliationSummary,
        earnings: List<EarningRecordEntity>,
        withdrawals: List<WithdrawalRequestEntity>,
        filterSummary: String = "All Records"
    ): Result<File> {
        return runCatching {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas: Canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(0, 150, 200)
                textSize = 16f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 10f
            }

            var y = 40f
            fun ensureSpace(needed: Float) {
                if (y + needed > 800f) {
                    pdfDoc.finishPage(page)
                    page = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(595, 842, pdfDoc.pages.size + 1).create()
                    )
                    canvas = page.canvas
                    y = 40f
                }
            }

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            canvas.drawText("MONEY MATRIX EMPIRE — FINANCIAL & RECONCILIATION REPORT", 32f, y, titlePaint)
            y += 18f
            canvas.drawText("Generated: ${sdf.format(Date())} | Filter: $filterSummary", 32f, y, bodyPaint)
            y += 24f

            val m = summary.dashboardMetrics
            canvas.drawText("1. EXECUTIVE BALANCE METRICS", 32f, y, headerPaint)
            y += 16f
            val metricsLines = listOf(
                "Verified Withdrawable Balance: $${"%.2f".format(m.verifiedWithdrawableBalanceUsd)} USD (Rs. ${"%.0f".format(m.verifiedWithdrawableBalancePkr)} PKR)",
                "Pending Payments: $${"%.2f".format(m.pendingPaymentsUsd)} | Processing/Reserved: $${"%.2f".format(m.reservedFundsUsd)}",
                "Total Successfully Paid: $${"%.2f".format(m.totalSuccessfullyPaidUsd)} | Lifetime Earnings: $${"%.2f".format(m.lifetimeEarningsUsd)}",
                "Failed Payments: $${"%.2f".format(m.failedPaymentsUsd)} | Reversed: $${"%.2f".format(m.reversedTransactionsUsd)}",
                "Total Fees: $${"%.2f".format(m.totalPlatformFeesUsd)} | Taxes: $${"%.2f".format(m.totalTaxesUsd)} | Withdrawals: ${m.totalWithdrawalCount}"
            )
            metricsLines.forEach { line ->
                ensureSpace(16f)
                canvas.drawText(line, 36f, y, bodyPaint)
                y += 14f
            }

            y += 12f
            ensureSpace(24f)
            canvas.drawText("2. EARNINGS LEDGER (${earnings.size} records)", 32f, y, headerPaint)
            y += 16f
            earnings.take(40).forEach { e ->
                ensureSpace(16f)
                val line = "${e.platformName} | Payer: ${e.payerName.ifBlank { e.platformAccount }} | Net: $${"%.2f".format(e.netAmount)} ${e.currency} | ${e.status}/${e.settlementStatus} | Ref: ${e.transactionId}"
                canvas.drawText(line.take(96), 36f, y, bodyPaint)
                y += 13f
            }

            y += 12f
            ensureSpace(24f)
            canvas.drawText("3. WITHDRAWAL HISTORY (${withdrawals.size} requests)", 32f, y, headerPaint)
            y += 16f
            withdrawals.take(30).forEach { w ->
                ensureSpace(16f)
                val line = "${w.requestReference} -> ${w.receivingProvider} (${w.receivingAccountMasked}) | Net: $${"%.2f".format(w.netAmountUsd)} (Rs. ${"%.0f".format(w.netAmountPkr)}) | ${w.status}"
                canvas.drawText(line.take(96), 36f, y, bodyPaint)
                y += 13f
            }

            y += 12f
            ensureSpace(24f)
            canvas.drawText("4. RECONCILIATION DISCREPANCIES (${summary.discrepancies.size})", 32f, y, headerPaint)
            y += 16f
            if (summary.discrepancies.isEmpty()) {
                canvas.drawText("No discrepancies detected. All verified entries reconciled.", 36f, y, bodyPaint)
            } else {
                summary.discrepancies.take(25).forEach { d ->
                    ensureSpace(16f)
                    canvas.drawText("[${d.severity}] ${d.code}: ${d.message}".take(96), 36f, y, bodyPaint)
                    y += 13f
                }
            }

            pdfDoc.finishPage(page)

            val outDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "financial_reports")
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, "money_matrix_report_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
            pdfDoc.close()
            outFile
        }
    }

    fun buildDoubleEntryPairsForEarning(e: EarningRecordEntity): List<DoubleEntryLedgerEntity> {
        val ts = System.currentTimeMillis()
        val entries = mutableListOf<DoubleEntryLedgerEntity>()
        val categoryAccount = "REVENUE:${e.earningCategory.ifBlank { e.platformName }.uppercase().replace(" ", "_")}"
        val assetAccount = if (isEarningSettledAndEligible(e)) "ASSETS:WITHDRAWABLE_CASH" else "ASSETS:PENDING_RECEIVABLES"
        entries.add(
            DoubleEntryLedgerEntity(
                id = "de_${UUID.randomUUID().toString().take(8)}",
                transactionRef = e.transactionId,
                debitAccount = assetAccount,
                creditAccount = categoryAccount,
                amount = e.netAmount,
                currency = e.currency,
                description = "Earning from ${e.platformName} (${e.payerName.ifBlank { e.platformAccount }})",
                sourceId = e.id,
                timestamp = ts
            )
        )
        if (e.platformFees > 0.0) {
            entries.add(
                DoubleEntryLedgerEntity(
                    id = "de_${UUID.randomUUID().toString().take(8)}",
                    transactionRef = e.transactionId,
                    debitAccount = "EXPENSES:PLATFORM_FEES",
                    creditAccount = categoryAccount,
                    amount = e.platformFees,
                    currency = e.currency,
                    description = "Platform fee deduction on ${e.transactionId}",
                    sourceId = e.id,
                    timestamp = ts
                )
            )
        }
        return entries
    }

    fun buildDoubleEntryForWithdrawal(w: WithdrawalRequestEntity, stage: String): DoubleEntryLedgerEntity {
        val (debit, credit, desc) = when (stage.uppercase()) {
            "REQUESTED", "RESERVED" -> Triple(
                "ASSETS:RESERVED_WITHDRAWALS",
                "ASSETS:WITHDRAWABLE_CASH",
                "Reserved funds for withdrawal ${w.requestReference} via ${w.receivingProvider}"
            )
            "COMPLETED", "PAID" -> Triple(
                "LIABILITIES:PAYOUT_CLEARED",
                "ASSETS:RESERVED_WITHDRAWALS",
                "Confirmed settlement of ${w.requestReference} (${w.providerTransactionId.ifBlank { w.receiptRef }})"
            )
            else -> Triple(
                "ASSETS:WITHDRAWABLE_CASH",
                "ASSETS:RESERVED_WITHDRAWALS",
                "Released reserved funds after $stage on ${w.requestReference}"
            )
        }
        return DoubleEntryLedgerEntity(
            id = "de_${UUID.randomUUID().toString().take(8)}",
            transactionRef = w.requestReference,
            debitAccount = debit,
            creditAccount = credit,
            amount = w.grossAmountUsd,
            currency = "USD",
            description = desc,
            sourceId = w.id,
            timestamp = System.currentTimeMillis()
        )
    }
}
