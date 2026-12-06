package com.example.finance

import com.example.core.security.SecretStore
import com.example.data.local.EarningRecordEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentReceiptEntity
import com.example.data.local.WithdrawalRequestEntity
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PayoneerConnectionMode(val label: String) {
    UNCONFIGURED("UNCONFIGURED"),
    MANUAL_RECORD_ONLY("MANUAL_RECORD_ONLY"),
    AUTHORIZED_API_SESSION("AUTHORIZED_API_SESSION")
}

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
    val tierVerifiedReconciledUsd: Double = 0.0
)

data class ReconciliationDiscrepancy(
    val code: String,
    val severity: String, // WARNING, ERROR, NOTICE
    val message: String,
    val entityRefId: String
)

object FinancialManager {

    const val DEFAULT_USD_TO_PKR_RATE = 278.50
    const val PAYONEER_API_TOKEN_ALIAS = "payoneer_oauth_token"

    val WITHDRAWAL_LIFECYCLE_STATUSES = listOf(
        "PREPARED",
        "AWAITING_USER_APPROVAL",
        "SUBMITTED",
        "PROCESSING",
        "COMPLETED",
        "FAILED",
        "RECONCILED"
    )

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
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Account number or email is required."))

        // Reject passwords, PINs, OTPs, passcodes, or card CVVs
        val lower = "$trimmed $label".lowercase()
        if (lower.contains("password") || lower.contains("secret") || lower.contains("pin") ||
            lower.contains("cvv") || lower.contains("otp") || lower.contains("passcode")
        ) {
            return Result.failure(SecurityException("Security violation: Never enter passwords, OTPs, PINs, or card CVVs."))
        }

        return when (providerType.uppercase()) {
            "PAYONEER", "PAYPAL", "WISE" -> {
                if (!trimmed.contains("@") && trimmed.length < 5) {
                    Result.failure(IllegalArgumentException("Please enter a valid $providerType email or account ID."))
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

    fun getMinimumWithdrawal(platformName: String, providerType: String): Double {
        val p = platformName.lowercase()
        return when {
            p.contains("upwork") -> 10.00
            p.contains("fiverr") -> 20.00
            p.contains("gumroad") -> 10.00
            p.contains("hugging") -> 10.00
            p.contains("github") -> 100.00
            else -> 10.00
        }
    }

    fun getEstimatedProcessingTime(platformName: String, providerType: String): String {
        val prov = providerType.lowercase()
        return when {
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
        var withdrawableGrossUsd = 0.0
        var platformFeesUsd = 0.0
        var verifiedReconciledUsd = 0.0

        val discrepancies = mutableListOf<ReconciliationDiscrepancy>()

        val seenTxIds = mutableSetOf<String>()
        earnings.forEach { e ->
            if (e.transactionId.isNotBlank()) {
                if (!seenTxIds.add(e.transactionId)) {
                    discrepancies.add(
                        ReconciliationDiscrepancy(
                            code = "DUPLICATE_TXN_ID",
                            severity = "ERROR",
                            message = "Duplicate transaction ID detected: ${e.transactionId}",
                            entityRefId = e.id
                        )
                    )
                }
            }

            platformFeesUsd += e.platformFees

            val expectedNet = (e.grossAmount - e.platformFees).coerceAtLeast(0.0)
            if (kotlin.math.abs(expectedNet - e.netAmount) > 0.05) {
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        code = "FEE_MATH_MISMATCH",
                        severity = "WARNING",
                        message = "Net amount ($${e.netAmount}) does not equal Gross ($${e.grossAmount}) - Fees ($${e.platformFees})",
                        entityRefId = e.id
                    )
                )
            }

            val matchingReceipt = receipts.firstOrNull {
                it.earningId == e.id || (e.transactionId.isNotBlank() && it.transactionRef == e.transactionId)
            }

            when (e.status.uppercase()) {
                "ESTIMATED", "IN_PROGRESS", "SUBMITTED" -> estimatedUsd += e.netAmount
                "APPROVED" -> approvedUsd += e.netAmount
                "PENDING_PAYOUT" -> pendingPayoutsUsd += e.netAmount
                "PAID" -> {
                    verifiedReceivedUsd += e.netAmount
                    if (matchingReceipt != null) {
                        verifiedReconciledUsd += matchingReceipt.actualNetReceived
                    } else if (e.receiptOrEvidence.isBlank()) {
                        discrepancies.add(
                            ReconciliationDiscrepancy(
                                code = "PAID_WITHOUT_RECEIPT",
                                severity = "WARNING",
                                message = "Earning marked PAID without attached receipt proof: ${e.platformName} ($${e.netAmount})",
                                entityRefId = e.id
                            )
                        )
                    }
                }
                "WITHDRAWABLE" -> {
                    verifiedReceivedUsd += e.netAmount
                    withdrawableGrossUsd += e.netAmount
                    if (matchingReceipt != null) {
                        verifiedReconciledUsd += matchingReceipt.actualNetReceived
                    }
                }
                "WITHDRAWN", "RECONCILED" -> {
                    verifiedReceivedUsd += e.netAmount
                    if (matchingReceipt != null) {
                        verifiedReconciledUsd += matchingReceipt.actualNetReceived
                    } else if (e.status.equals("RECONCILED", ignoreCase = true) && e.receiptOrEvidence.isNotBlank()) {
                        verifiedReconciledUsd += e.netAmount
                    }
                }
            }
        }

        // Compute withdrawals across all honest lifecycle stages + Payoneer vs Bank tiers
        var totalWithdrawnUsd = 0.0
        var activePendingWithdrawalsUsd = 0.0
        var payoneerReceivedUsd = 0.0
        var bankReceivedUsd = 0.0

        withdrawals.forEach { w ->
            val st = w.status.uppercase()
            when (st) {
                "PAID", "COMPLETED", "RECONCILED" -> {
                    totalWithdrawnUsd += w.grossAmountUsd
                    if (w.receivingProvider.contains("PAYONEER", ignoreCase = true)) {
                        payoneerReceivedUsd += w.netAmountUsd
                    } else if (w.receivingProvider.contains("BANK", ignoreCase = true)) {
                        bankReceivedUsd += w.netAmountUsd
                    }
                    if (st == "RECONCILED") {
                        val linkedReceipt = receipts.firstOrNull {
                            it.withdrawalId == w.id || (w.receiptRef.isNotBlank() && it.transactionRef == w.receiptRef)
                        }
                        if (linkedReceipt != null) {
                            verifiedReconciledUsd = maxOf(verifiedReconciledUsd, linkedReceipt.actualNetReceived)
                        }
                    }
                }
                "REQUESTED", "PREPARED", "AWAITING_USER_APPROVAL", "SUBMITTED", "PROCESSING", "APPROVED" -> {
                    activePendingWithdrawalsUsd += w.grossAmountUsd
                }
            }
        }

        val withdrawableBalanceUsd = (withdrawableGrossUsd - activePendingWithdrawalsUsd - totalWithdrawnUsd).coerceAtLeast(0.0)
        val totalExpensesUsd = apiAndToolExpensesUsd + platformFeesUsd
        val actualNetProfitUsd = verifiedReceivedUsd - totalExpensesUsd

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
            tierVerifiedReconciledUsd = verifiedReconciledUsd
        )
    }

    fun exportToCsv(
        earnings: List<EarningRecordEntity>,
        withdrawals: List<WithdrawalRequestEntity>,
        accounts: List<PaymentAccountEntity>
    ): String {
        val sb = StringBuilder()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val accountMap = accounts.associateBy { it.id }

        sb.append("AETHER AI — OFFICIAL FINANCIAL LEDGER & TAX AUDIT EXPORT\n")
        sb.append("Exported At: ${sdf.format(Date())}\n")
        sb.append("Currency Basis: USD & PKR\n\n")

        sb.append("--- SECTION 1: EARNINGS LEDGER ---\n")
        sb.append("Date,Platform,Platform Account,Task ID,Transaction ID,Gross USD,Fees USD,Net USD,Status,Payment Ref,Evidence,PKR Amount\n")
        earnings.forEach { e ->
            val dateStr = sdf.format(Date(e.createdAt))
            sb.append("\"$dateStr\",")
            sb.append("\"${e.platformName}\",")
            sb.append("\"${e.platformAccount}\",")
            sb.append("\"${e.taskId}\",")
            sb.append("\"${e.transactionId}\",")
            sb.append("${"%.2f".format(e.grossAmount)},")
            sb.append("${"%.2f".format(e.platformFees)},")
            sb.append("${"%.2f".format(e.netAmount)},")
            sb.append("\"${e.status}\",")
            sb.append("\"${e.paymentReference}\",")
            sb.append("\"${e.receiptOrEvidence}\",")
            sb.append("${"%.2f".format(e.amountPkr)}\n")
        }

        sb.append("\n--- SECTION 2: WITHDRAWAL REQUESTS ---\n")
        sb.append("Date,Platform,Receiving Account,Provider,Gross USD,Fee USD,Net USD,Status,Ref Code,Est Processing,Net PKR\n")
        withdrawals.forEach { w ->
            val dateStr = sdf.format(Date(w.requestedAt))
            val acc = accountMap[w.receivingAccountId]
            val accLabel = acc?.accountLabel ?: w.receivingAccountMasked
            sb.append("\"$dateStr\",")
            sb.append("\"${w.platformName}\",")
            sb.append("\"$accLabel\",")
            sb.append("\"${w.receivingProvider}\",")
            sb.append("${"%.2f".format(w.grossAmountUsd)},")
            sb.append("${"%.2f".format(w.feeAmountUsd)},")
            sb.append("${"%.2f".format(w.netAmountUsd)},")
            sb.append("\"${w.status}\",")
            sb.append("\"${w.requestReference}\",")
            sb.append("\"${w.processingTimeEst}\",")
            sb.append("${"%.2f".format(w.netAmountPkr)}\n")
        }

        return sb.toString()
    }
}
