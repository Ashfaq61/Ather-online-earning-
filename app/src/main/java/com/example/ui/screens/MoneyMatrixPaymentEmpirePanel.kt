package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DoubleEntryLedgerEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.local.FinancialAlertEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentProviderConfigEntity
import com.example.data.local.PaymentReceiptEntity
import com.example.data.local.ReconciliationRecordEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.finance.FinancialAuditReport
import com.example.finance.FinancialManager
import com.example.finance.ProviderDiagnosticResult
import com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator.MoneyMatrixAgentSpec
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoneyMatrixPaymentEmpirePanel(
    paymentAccounts: List<PaymentAccountEntity>,
    earningRecords: List<EarningRecordEntity>,
    withdrawalRequests: List<WithdrawalRequestEntity>,
    paymentReceipts: List<PaymentReceiptEntity>,
    reconciliationRecords: List<ReconciliationRecordEntity>,
    providerConfigs: List<PaymentProviderConfigEntity>,
    financialAlerts: List<FinancialAlertEntity>,
    doubleEntryLedger: List<DoubleEntryLedgerEntity>,
    specialists: List<MoneyMatrixAgentSpec>,
    auditReport: FinancialAuditReport?,
    lastProviderDiagnostic: ProviderDiagnosticResult?,
    csvExportPreview: String?,
    pdfExportPath: String?,
    onAddPaymentAccount: (String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onEditPaymentAccount: (String, String, String, String, String, String) -> Unit,
    onVerifyPaymentAccount: (String, Boolean, String) -> Unit,
    onDeletePaymentAccount: (String) -> Unit,
    onSetDefaultPaymentAccount: (String) -> Unit,
    onRecordEarning: (String, String, String, String, Double, Double, String, String, String, String, String, String, String) -> Unit,
    onUpdateEarningStatus: (String, String, String) -> Unit,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit,
    onStageWithdrawal: (String, PaymentAccountEntity, Double) -> Unit,
    onUpdateWithdrawalStatus: (String, String, String, String, String) -> Unit,
    onExecuteWithdrawalViaProvider: (String) -> Unit,
    onRunAudit: () -> Unit,
    onRunAutonomousSweep: () -> Unit,
    onSaveProviderConfig: (String, String, String, String, String, Boolean, Boolean) -> Unit,
    onRunProviderDiagnostics: (String) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: (String) -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onAskFinanceAgent: () -> Unit
) {
    val subTabs = listOf(
        "Overview",
        "Earnings",
        "Accounts",
        "Withdrawals",
        "Reconciliation",
        "Providers & Reports"
    )
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val summary = remember(earningRecords, withdrawalRequests, paymentReceipts, auditReport) {
        auditReport?.reconciliation ?: FinancialManager.reconcileFinancials(
            earnings = earningRecords,
            withdrawals = withdrawalRequests,
            receipts = paymentReceipts,
            apiAndToolExpensesUsd = 0.0
        )
    }
    val unreadAlerts = remember(financialAlerts) { financialAlerts.count { !it.isRead } }

    Column(modifier = Modifier.fillMaxSize().testTag("mm_payment_empire_root")) {
        // Sub-navigation chips inside Payments & Raast
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subTabs.forEachIndexed { idx, label ->
                val badgeText = if (idx == 0 && unreadAlerts > 0) " ($unreadAlerts)" else ""
                FilterChip(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    label = {
                        Text(
                            "$label$badgeText",
                            fontSize = 11.sp,
                            fontWeight = if (selectedSubTab == idx) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = DeepSlate,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("mm_pay_tab_${label.lowercase().replace(" ", "_").replace("&", "")}")
                )
            }
        }

        when (selectedSubTab) {
            0 -> PaymentEmpireOverviewTab(
                summary = summary,
                financialAlerts = financialAlerts,
                paymentAccounts = paymentAccounts,
                onRunAutonomousSweep = onRunAutonomousSweep,
                onAskFinanceAgent = onAskFinanceAgent,
                onMarkAlertRead = onMarkAlertRead,
                onMarkAllAlertsRead = onMarkAllAlertsRead,
                onGoWithdrawals = { selectedSubTab = 3 },
                onGoEarnings = { selectedSubTab = 1 }
            )
            1 -> PaymentEmpireEarningsTab(
                earningRecords = earningRecords,
                specialists = specialists,
                onRecordEarning = onRecordEarning,
                onUpdateEarningStatus = onUpdateEarningStatus,
                onUploadReceipt = onUploadReceipt
            )
            2 -> PaymentEmpireAccountsTab(
                accounts = paymentAccounts,
                onAddAccount = onAddPaymentAccount,
                onEditAccount = onEditPaymentAccount,
                onVerifyAccount = onVerifyPaymentAccount,
                onDeleteAccount = onDeletePaymentAccount,
                onSetDefaultAccount = onSetDefaultPaymentAccount
            )
            3 -> PaymentEmpireWithdrawalsTab(
                summary = summary,
                accounts = paymentAccounts,
                withdrawals = withdrawalRequests,
                onStageWithdrawal = onStageWithdrawal,
                onUpdateWithdrawalStatus = onUpdateWithdrawalStatus,
                onExecuteWithdrawalViaProvider = onExecuteWithdrawalViaProvider,
                onUploadReceipt = onUploadReceipt
            )
            4 -> PaymentEmpireReconciliationTab(
                summary = summary,
                reconciliationRecords = reconciliationRecords,
                doubleEntryLedger = doubleEntryLedger,
                onRunAudit = onRunAudit
            )
            else -> PaymentEmpireProvidersReportsTab(
                summary = summary,
                earnings = earningRecords,
                withdrawals = withdrawalRequests,
                providerConfigs = providerConfigs,
                lastDiagnostic = lastProviderDiagnostic,
                csvExportPreview = csvExportPreview,
                pdfExportPath = pdfExportPath,
                onSaveProviderConfig = onSaveProviderConfig,
                onRunDiagnostics = onRunProviderDiagnostics,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf
            )
        }
    }
}

@Composable
private fun PaymentEmpireOverviewTab(
    summary: com.example.finance.FinancialReconciliationSummary,
    financialAlerts: List<FinancialAlertEntity>,
    paymentAccounts: List<PaymentAccountEntity>,
    onRunAutonomousSweep: () -> Unit,
    onAskFinanceAgent: () -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onGoWithdrawals: () -> Unit,
    onGoEarnings: () -> Unit
) {
    val m = summary.dashboardMetrics
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_pay_overview_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Verified Withdrawable Balance Hero Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().testTag("card_verified_withdrawable")
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VERIFIED WITHDRAWABLE BALANCE", color = EmeraldVerified, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        EmpirePill(if (m.verifiedWithdrawableBalanceUsd > 0) "SETTLED & READY" else "NO UNVERIFIED CREDIT", EmeraldVerified)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$${"%.2f".format(m.verifiedWithdrawableBalanceUsd)} USD",
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp
                    )
                    Text(
                        "Rs. ${"%.0f".format(m.verifiedWithdrawableBalancePkr)} PKR  •  Rate: ${"%.2f".format(m.exchangeRateUsdToPkr)}",
                        color = ElectricCyan,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Strict Rule: Only settled, receipt-verified earnings minus reserved/paid withdrawals can ever enter withdrawable cash.",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunAutonomousSweep,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.weight(1f).testTag("btn_run_autonomous_sweep")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Autonomous Sweep", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onGoWithdrawals,
                            border = BorderStroke(1.dp, EmeraldVerified),
                            modifier = Modifier.weight(1f).testTag("btn_open_withdrawals_quick")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Withdraw Funds", color = EmeraldVerified, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 10 Live Financial Dashboard Metrics Grid (2-column rows)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmpireMetricCard("Pending Payments", "$${"%.2f".format(m.pendingPaymentsUsd)}", "Unsettled / Under Review", AmberWarning, Modifier.weight(1f))
                EmpireMetricCard("Processing Payments", "$${"%.2f".format(m.processingPaymentsUsd)}", "Reserved in Payout Pipeline", ElectricCyan, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmpireMetricCard("Total Successfully Paid", "$${"%.2f".format(m.totalSuccessfullyPaidUsd)}", "Confirmed Settlements", EmeraldVerified, Modifier.weight(1f))
                EmpireMetricCard("Lifetime Earnings", "$${"%.2f".format(m.lifetimeEarningsUsd)}", "Verified + Pending Ledger", SovereignViolet, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmpireMetricCard("Reserved Funds", "$${"%.2f".format(m.reservedFundsUsd)}", "Locked for Active Requests", AmberWarning, Modifier.weight(1f))
                EmpireMetricCard("Failed Payments", "$${"%.2f".format(m.failedPaymentsUsd)}", "Released Back Safely", CrimsonAlert, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmpireMetricCard("Reversed Transactions", "$${"%.2f".format(m.reversedTransactionsUsd)}", "Chargebacks / Disputed", CrimsonAlert, Modifier.weight(1f))
                EmpireMetricCard("Total Withdrawal History", "$${"%.2f".format(m.totalWithdrawalHistoryUsd)}", "${m.totalWithdrawalCount} payout request(s)", ElectricCyan, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmpireMetricCard("Total Platform Fees", "$${"%.2f".format(m.totalPlatformFeesUsd)}", "Taxes Deducted: $${"%.2f".format(m.totalTaxesUsd)}", AmberWarning, Modifier.weight(1f))
                EmpireMetricCard("Saved Payout Accounts", "${paymentAccounts.size}", "${paymentAccounts.count { it.isVerified }} verified", EmeraldVerified, Modifier.weight(1f))
            }
        }

        // Quick Actions Bar
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onGoEarnings,
                    modifier = Modifier.weight(1f).testTag("btn_quick_record_earning")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Record Income", color = ElectricCyan, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onAskFinanceAgent,
                    modifier = Modifier.weight(1f).testTag("btn_ask_finance_agent")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SovereignViolet, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ask Finance CEO", color = TextPrimary, fontSize = 11.sp)
                }
            }
        }

        // Alerts Feed (Module 10)
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Financial & Security Alerts (${financialAlerts.size})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (financialAlerts.any { !it.isRead }) {
                    TextButton(onClick = onMarkAllAlertsRead) {
                        Text("Mark All Read", fontSize = 11.sp, color = ElectricCyan)
                    }
                }
            }
        }

        if (financialAlerts.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No financial alerts yet. Alerts emit automatically on new earnings, discrepancies, approvals, and payout updates.",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else {
            items(financialAlerts.take(15), key = { it.id }) { alert ->
                val accent = when (alert.severity) {
                    "CRITICAL" -> CrimsonAlert
                    "WARNING" -> AmberWarning
                    "SUCCESS" -> EmeraldVerified
                    else -> ElectricCyan
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (alert.isRead) DeepSlate else ElevatedSurface),
                    border = BorderStroke(1.dp, accent.copy(alpha = if (alert.isRead) 0.3f else 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("fin_alert_${alert.id}")
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(alert.title, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(alert.message, color = TextPrimary, fontSize = 11.sp)
                        }
                        if (!alert.isRead) {
                            TextButton(onClick = { onMarkAlertRead(alert.id) }) {
                                Text("Ack", fontSize = 10.sp, color = ElectricCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentEmpireEarningsTab(
    earningRecords: List<EarningRecordEntity>,
    specialists: List<MoneyMatrixAgentSpec>,
    onRecordEarning: (String, String, String, String, Double, Double, String, String, String, String, String, String, String) -> Unit,
    onUpdateEarningStatus: (String, String, String) -> Unit,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var dateWindow by remember { mutableStateOf("ALL") } // ALL, 24H, 7D, 30D
    var showAddDialog by remember { mutableStateOf(false) }
    var evidenceTarget by remember { mutableStateOf<EarningRecordEntity?>(null) }

    val now = remember { System.currentTimeMillis() }
    val filtered = remember(earningRecords, searchQuery, statusFilter, dateWindow) {
        earningRecords.filter { e ->
            val matchesQuery = searchQuery.isBlank() ||
                e.platformName.contains(searchQuery, ignoreCase = true) ||
                e.payerName.contains(searchQuery, ignoreCase = true) ||
                e.transactionId.contains(searchQuery, ignoreCase = true) ||
                e.earningCategory.contains(searchQuery, ignoreCase = true)
            val matchesStatus = statusFilter == "ALL" || e.status.equals(statusFilter, ignoreCase = true) || e.settlementStatus.equals(statusFilter, ignoreCase = true)
            val matchesDate = when (dateWindow) {
                "24H" -> (now - e.createdAt) <= 24L * 3600_000L
                "7D" -> (now - e.createdAt) <= 7L * 86_400_000L
                "30D" -> (now - e.createdAt) <= 30L * 86_400_000L
                else -> true
            }
            matchesQuery && matchesStatus && matchesDate
        }
    }
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(Modifier.fillMaxSize().testTag("mm_pay_earnings_tab")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search platform, payer, tx ref...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified),
                modifier = Modifier.testTag("btn_open_add_earning_dialog")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", color = ObsidianBlack, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Date & Status filters
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "24H", "7D", "30D").forEach { w ->
                FilterChip(
                    selected = dateWindow == w,
                    onClick = { dateWindow = w },
                    label = { Text(w, fontSize = 10.sp) }
                )
            }
            listOf("ALL", "PENDING", "VERIFIED", "SETTLED", "WITHDRAWABLE", "REVERSED").forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st, fontSize = 10.sp) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No matching earning records. Record verified platform earnings with real transaction IDs and receipts.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { e ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSlate),
                        border = BorderStroke(1.dp, BorderGlow),
                        modifier = Modifier.fillMaxWidth().testTag("earning_card_${e.id}")
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(e.platformName, color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                EmpirePill("${e.status} / ${e.settlementStatus}", statusColorFor(e.settlementStatus))
                            }
                            Text(
                                "Payer: ${e.payerName.ifBlank { e.platformAccount.ifBlank { "Direct Platform" } }} • Category: ${e.earningCategory.ifBlank { "General" }}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                "Agent: ${e.responsibleAgentId.ifBlank { "mm_agent_scout" }} • Task: ${e.taskId.ifBlank { "N/A" }}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Gross: ${"%.2f".format(e.grossAmount)} | Fee: ${"%.2f".format(e.platformFees)} | Net: ${"%.2f".format(e.netAmount)} ${e.currency}",
                                    color = EmeraldVerified,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                "Tx ID: ${e.transactionId} • Recorded: ${sdf.format(Date(e.createdAt))}",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                            if (e.verificationDate != null) {
                                Text("Verified At: ${sdf.format(Date(e.verificationDate))}", color = EmeraldVerified, fontSize = 10.sp)
                            }
                            if (e.receiptOrEvidence.isNotBlank()) {
                                Text("Evidence: ${e.receiptOrEvidence}", color = ElectricCyan, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { evidenceTarget = e },
                                    modifier = Modifier.weight(1f).testTag("btn_verify_earning_${e.id}")
                                ) {
                                    Icon(Icons.Filled.Receipt, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach Proof / Verify", fontSize = 11.sp)
                                }
                                if (e.status != "REVERSED") {
                                    OutlinedButton(
                                        onClick = { onUpdateEarningStatus(e.id, "REVERSED", "") },
                                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f))
                                    ) {
                                        Text("Mark Reversed", color = CrimsonAlert, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        RecordEarningEmpireDialog(
            specialists = specialists,
            onDismiss = { showAddDialog = false },
            onSave = { plat, payer, cat, agent, task, tx, gross, fees, curr, status, ref, evidence ->
                onRecordEarning(plat, payer, task, tx, gross, fees, curr, status, ref, evidence, payer, cat, agent)
                showAddDialog = false
            }
        )
    }

    evidenceTarget?.let { target ->
        AttachProofAndVerifyEarningDialog(
            earning = target,
            onDismiss = { evidenceTarget = null },
            onAttachReceipt = { txRef, docType, fileName, receivedAmt, notes ->
                onUploadReceipt(target.id, null, txRef, docType, fileName, "local://receipts/$fileName", receivedAmt, notes)
                evidenceTarget = null
            }
        )
    }
}

@Composable
private fun RecordEarningEmpireDialog(
    specialists: List<MoneyMatrixAgentSpec>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Double, Double, String, String, String, String) -> Unit
) {
    var platform by remember { mutableStateOf("Upwork") }
    var payer by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FinancialManager.SUPPORTED_EARNING_SOURCES.first()) }
    var agentId by remember { mutableStateOf(specialists.firstOrNull()?.roleId ?: "mm_agent_freelance") }
    var taskId by remember { mutableStateOf("") }
    var txId by remember { mutableStateOf("") }
    var grossText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("0.00") }
    var currency by remember { mutableStateOf("USD") }
    var status by remember { mutableStateOf("PENDING") }
    var evidence by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedSurface,
        title = { Text("Record Real Platform Earning", color = ElectricCyan, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = platform, onValueChange = { platform = it }, label = { Text("Platform (Upwork, AdSense, Fiverr...)") }, singleLine = true)
                OutlinedTextField(value = payer, onValueChange = { payer = it }, label = { Text("Payer / Client / Network") }, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FinancialManager.SUPPORTED_EARNING_SOURCES.take(5).forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 9.sp) })
                    }
                }
                OutlinedTextField(value = taskId, onValueChange = { taskId = it }, label = { Text("Task / Job / Invoice ID") }, singleLine = true)
                OutlinedTextField(value = txId, onValueChange = { txId = it }, label = { Text("Transaction ID (Required for uniqueness)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = grossText, onValueChange = { grossText = it }, label = { Text("Gross") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = feeText, onValueChange = { feeText = it }, label = { Text("Fees") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = currency, onValueChange = { currency = it.uppercase() }, label = { Text("Cur") }, singleLine = true, modifier = Modifier.width(72.dp))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("PENDING", "VERIFIED", "SETTLED", "WITHDRAWABLE").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st, fontSize = 10.sp) })
                    }
                }
                OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Receipt Ref / Screenshot Proof (Required for Settled)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val g = grossText.toDoubleOrNull() ?: 0.0
                    val f = feeText.toDoubleOrNull() ?: 0.0
                    if (g > 0.0 && platform.isNotBlank()) {
                        onSave(platform, payer, category, agentId, taskId, txId, g, f, currency, status, txId, evidence)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
            ) {
                Text("Save Ledger Entry", color = ObsidianBlack)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun AttachProofAndVerifyEarningDialog(
    earning: EarningRecordEntity,
    onDismiss: () -> Unit,
    onAttachReceipt: (String, String, String, Double, String) -> Unit
) {
    var txRef by remember { mutableStateOf(earning.transactionId) }
    var docType by remember { mutableStateOf("STATEMENT") }
    var fileName by remember { mutableStateOf("proof_${earning.transactionId}.pdf") }
    var actualAmt by remember { mutableStateOf("%.2f".format(earning.netAmount)) }
    var notes by remember { mutableStateOf("Verified against provider statement") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedSurface,
        title = { Text("Attach Receipt & Settle Payment", color = ElectricCyan, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${earning.platformName} • Reported Net: $${"%.2f".format(earning.netAmount)}", color = TextSecondary, fontSize = 12.sp)
                OutlinedTextField(value = txRef, onValueChange = { txRef = it }, label = { Text("Transaction Ref") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("STATEMENT", "SCREENSHOT", "INVOICE", "PDF").forEach { t ->
                        FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t, fontSize = 9.sp) })
                    }
                }
                OutlinedTextField(value = fileName, onValueChange = { fileName = it }, label = { Text("Receipt File Name / Reference") }, singleLine = true)
                OutlinedTextField(value = actualAmt, onValueChange = { actualAmt = it }, label = { Text("Actual Received Net (USD)") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Audit Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = actualAmt.toDoubleOrNull() ?: 0.0
                    if (txRef.isNotBlank() && amt > 0.0) {
                        onAttachReceipt(txRef, docType, fileName, amt, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
            ) {
                Text("Verify & Settle", color = ObsidianBlack)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
internal fun EmpireMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DeepSlate),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(title, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(value, color = accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = TextMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun EmpirePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

internal fun statusColorFor(status: String): Color = when (status.uppercase()) {
    "COMPLETED", "PAID", "SETTLED", "MATCHED", "WITHDRAWABLE", "VERIFIED", "LIVE_VERIFIED", "SANDBOX_READY" -> EmeraldVerified
    "APPROVED", "PROCESSING", "REQUESTED", "UNDER_REVIEW", "CONFIG_SAVED" -> ElectricCyan
    "PENDING", "REQUIRES_REVIEW", "PARTIALLY_MATCHED", "UNCONFIGURED" -> AmberWarning
    "FAILED", "REJECTED", "REVERSED", "DUPLICATE", "DISPUTED", "MISSING", "ERROR" -> CrimsonAlert
    else -> TextSecondary
}
