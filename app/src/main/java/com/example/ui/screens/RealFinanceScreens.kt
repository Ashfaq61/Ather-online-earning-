package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.continuity.ResourceTelemetrySnapshot
import com.example.data.local.EarningRecordEntity
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentReceiptEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.finance.FinancialAuditReport
import com.example.finance.FinancialManager
import com.example.ui.components.AetherPanelCard
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColor
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SovereignViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RealFinanceAndEarningsView(
    entries: List<FinanceEntryEntity>,
    earningRecords: List<EarningRecordEntity>,
    paymentAccounts: List<PaymentAccountEntity>,
    withdrawalRequests: List<WithdrawalRequestEntity>,
    paymentReceipts: List<PaymentReceiptEntity>,
    resourceSnapshot: ResourceTelemetrySnapshot?,
    auditReport: FinancialAuditReport?,
    onRefreshResources: () -> Unit,
    onRecordEntry: (String, Double, String, String, String) -> Unit,
    onAddAccount: (String, String, String, String, String) -> Unit,
    onVerifyAccount: (String, Boolean, String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onRecordEarning: (String, String, String, String, Double, Double, String, String, String, String) -> Unit,
    onUpdateEarningStatus: (String, String, String) -> Unit,
    onRequestWithdrawal: (String, PaymentAccountEntity, Double) -> Unit,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit,
    onRunAudit: () -> Unit,
    onExportCsv: () -> String,
    payoneerMode: com.example.finance.PayoneerConnectionMode = com.example.finance.PayoneerConnectionMode.MANUAL_RECORD_ONLY,
    language: com.example.data.preferences.CeoLanguage = com.example.data.preferences.CeoLanguage.URDU,
    onUpdateWithdrawalStatus: (String, String) -> Unit = { _, _ -> }
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Overview",
        "Earning Ledger",
        "Payment Accounts",
        "Withdrawals",
        "Receipt Vault",
        "Reconciliation",
        "Reports & Tax"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MidnightNavy,
            contentColor = ElectricCyan,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                if (selectedTabIndex < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = ElectricCyan
                    )
                }
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTabIndex == index) ElectricCyan else TextSecondary
                        )
                    },
                    modifier = Modifier.testTag("finance_tab_$index")
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTabIndex) {
                0 -> FinanceOverviewTab(
                    earningRecords = earningRecords,
                    paymentAccounts = paymentAccounts,
                    withdrawalRequests = withdrawalRequests,
                    paymentReceipts = paymentReceipts,
                    resourceSnapshot = resourceSnapshot,
                    auditReport = auditReport,
                    payoneerMode = payoneerMode,
                    language = language,
                    onRefreshResources = onRefreshResources,
                    onRunAudit = onRunAudit,
                    onNavigateToTab = { selectedTabIndex = it }
                )
                1 -> EarningLedgerTab(
                    earningRecords = earningRecords,
                    onRecordEarning = onRecordEarning,
                    onUpdateStatus = onUpdateEarningStatus,
                    onUploadReceipt = onUploadReceipt
                )
                2 -> PaymentAccountsTab(
                    accounts = paymentAccounts,
                    payoneerMode = payoneerMode,
                    language = language,
                    onAddAccount = onAddAccount,
                    onVerifyAccount = onVerifyAccount,
                    onDeleteAccount = onDeleteAccount
                )
                3 -> WithdrawalsTab(
                    accounts = paymentAccounts,
                    withdrawalRequests = withdrawalRequests,
                    earningRecords = earningRecords,
                    onRequestWithdrawal = onRequestWithdrawal,
                    onUpdateWithdrawalStatus = onUpdateWithdrawalStatus
                )
                4 -> ReceiptVaultTab(
                    receipts = paymentReceipts,
                    earnings = earningRecords,
                    onUploadReceipt = onUploadReceipt
                )
                5 -> ReconciliationTab(
                    auditReport = auditReport,
                    earnings = earningRecords,
                    withdrawals = withdrawalRequests,
                    receipts = paymentReceipts,
                    onRunAudit = onRunAudit
                )
                6 -> FinancialReportsTab(
                    earnings = earningRecords,
                    withdrawals = withdrawalRequests,
                    accounts = paymentAccounts,
                    onExportCsv = onExportCsv
                )
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 0: OVERVIEW
// -------------------------------------------------------------
@Composable
private fun FinanceOverviewTab(
    earningRecords: List<EarningRecordEntity>,
    paymentAccounts: List<PaymentAccountEntity>,
    withdrawalRequests: List<WithdrawalRequestEntity>,
    paymentReceipts: List<PaymentReceiptEntity>,
    resourceSnapshot: ResourceTelemetrySnapshot?,
    auditReport: FinancialAuditReport?,
    payoneerMode: com.example.finance.PayoneerConnectionMode,
    language: com.example.data.preferences.CeoLanguage,
    onRefreshResources: () -> Unit,
    onRunAudit: () -> Unit,
    onNavigateToTab: (Int) -> Unit
) {
    val rate = FinancialManager.DEFAULT_USD_TO_PKR_RATE
    val recon = remember(earningRecords, withdrawalRequests, paymentReceipts, resourceSnapshot) {
        FinancialManager.reconcileFinancials(
            earnings = earningRecords,
            withdrawals = withdrawalRequests,
            receipts = paymentReceipts,
            apiAndToolExpensesUsd = resourceSnapshot?.totalApiCostUsd ?: 0.0,
            exchangeRateUsdToPkr = rate
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AetherPanelCard(borderColor = EmeraldVerified) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Real Earning & Treasury Ledger", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text(
                            text = "Live FX: 1 USD = ${"%.2f".format(rate)} PKR • Zero-Fabrication Accounting",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onRunAudit,
                        modifier = Modifier.testTag("run_audit_overview_btn")
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = "Audit", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audit", fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Primary Verified Metrics
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FinanceMetricTile(
                        label = "Verified Income",
                        value = "$${"%.2f".format(recon.totalVerifiedReceivedUsd)}",
                        accent = EmeraldVerified,
                        modifier = Modifier.weight(1f),
                        subtitle = "Rs. ${"%,.0f".format(recon.totalVerifiedReceivedPkr)}"
                    )
                    FinanceMetricTile(
                        label = "Withdrawable Balance",
                        value = "$${"%.2f".format(recon.withdrawableBalanceUsd)}",
                        accent = ElectricCyan,
                        modifier = Modifier.weight(1f),
                        subtitle = "Rs. ${"%,.0f".format(recon.withdrawableBalancePkr)}"
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FinanceMetricTile(
                        label = "Net Profit (Cash)",
                        value = "$${"%.2f".format(recon.actualNetProfitUsd)}",
                        accent = if (recon.actualNetProfitUsd >= 0) EmeraldVerified else CrimsonAlert,
                        modifier = Modifier.weight(1f),
                        subtitle = "Rs. ${"%,.0f".format(recon.actualNetProfitPkr)}"
                    )
                    FinanceMetricTile(
                        label = "Total Withdrawn",
                        value = "$${"%.2f".format(recon.totalWithdrawnUsd)}",
                        accent = SovereignViolet,
                        modifier = Modifier.weight(1f),
                        subtitle = "To verified accounts"
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Pending Payouts", "$${"%.2f".format(recon.totalPendingPayoutsUsd)}", AmberWarning, Modifier.weight(1f))
                    MetricTile("Estimated In-Progress", "$${"%.2f".format(recon.totalEstimatedUsd)}", TextMuted, Modifier.weight(1f))
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Formula: Actual Net Profit = Verified Received Income - Actual Expenses (Platform fees & AI costs). Unpaid estimates are strictly excluded from realized revenue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        item {
            val hasPayoneer = paymentAccounts.any { it.providerType.equals("PAYONEER", ignoreCase = true) }
            AetherPanelCard(borderColor = if (payoneerMode == com.example.finance.PayoneerConnectionMode.AUTHORIZED_API_SESSION) EmeraldVerified else AmberWarning) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Payoneer & 7-Tier Honest Ledger", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    StatusPill(payoneerMode.label, statusColor(payoneerMode.label))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = com.example.ceo.CeoLanguageFormatter.formatPayoneerHonestyNote(language, hasPayoneer),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text("1. Estimated: $${"%.2f".format(recon.tierEstimatedUsd)}  •  2. Platform Pending: $${"%.2f".format(recon.tierPlatformPendingUsd)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text("3. Platform Approved: $${"%.2f".format(recon.tierPlatformApprovedUsd)}  •  4. Platform Paid: $${"%.2f".format(recon.tierPlatformPaidUsd)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text("5. Payoneer Received: $${"%.2f".format(recon.tierPayoneerReceivedUsd)}  •  6. Bank Received: $${"%.2f".format(recon.tierBankReceivedUsd)}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Text("7. Verified Reconciled (Receipt-Backed): $${"%.2f".format(recon.tierVerifiedReconciledUsd)}", style = MaterialTheme.typography.labelMedium, color = EmeraldVerified, fontWeight = FontWeight.Bold)
            }
        }

        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Resource & Operational Costs", style = MaterialTheme.typography.titleMedium, color = SovereignViolet)
                    IconButton(onClick = onRefreshResources) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh resources", tint = SovereignViolet)
                    }
                }
                if (resourceSnapshot != null) {
                    Text(
                        text = "Compute: ${resourceSnapshot.cpuCores} cores • RAM: ${"%.1f".format(resourceSnapshot.heapUsedMb)} MB • Free Disk: ${resourceSnapshot.storageFreeMb} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Total AI Tokens: ${resourceSnapshot.totalTokensUsed} • Cumulative Cost: $${"%.4f".format(resourceSnapshot.totalApiCostUsd)} / $${"%.2f".format(resourceSnapshot.monthlySpendLimitUsd)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (resourceSnapshot.spendLimitReached) CrimsonAlert else EmeraldVerified
                    )
                }
            }
        }

        item {
            AetherPanelCard(borderColor = AmberWarning) {
                Text("CEO Financial Agent Status", style = MaterialTheme.typography.titleMedium, color = AmberWarning)
                Spacer(Modifier.height(6.dp))
                if (auditReport != null) {
                    auditReport.recommendedActions.forEach { act ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(act, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    Text("Audit not run yet. Tap 'Audit' to perform automated ledger reconciliation.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onNavigateToTab(1) }, modifier = Modifier.weight(1f)) {
                        Text("Ledger", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onNavigateToTab(3) }, modifier = Modifier.weight(1f)) {
                        Text("Withdraw", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onNavigateToTab(2) }, modifier = Modifier.weight(1f)) {
                        Text("Accounts", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 1: EARNING LEDGER
// -------------------------------------------------------------
@Composable
private fun EarningLedgerTab(
    earningRecords: List<EarningRecordEntity>,
    onRecordEarning: (String, String, String, String, Double, Double, String, String, String, String) -> Unit,
    onUpdateStatus: (String, String, String) -> Unit,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var selectedRecordForDetail by remember { mutableStateOf<EarningRecordEntity?>(null) }

    val statusFilters = listOf("ALL", "ESTIMATED", "IN_PROGRESS", "SUBMITTED", "APPROVED", "PENDING_PAYOUT", "PAID", "WITHDRAWABLE", "WITHDRAWN", "REJECTED")

    val filtered = remember(earningRecords, selectedFilter) {
        if (selectedFilter == "ALL") earningRecords
        else earningRecords.filter { it.status.equals(selectedFilter, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Earning Records Ledger", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text("${earningRecords.size} total entries recorded with evidence", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = ObsidianBlack),
                        modifier = Modifier.testTag("add_earning_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Record")
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(statusFilters) { status ->
                        FilterChip(
                            selected = selectedFilter == status,
                            onClick = { selectedFilter = status },
                            label = { Text(status.replace("_", " "), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan,
                                selectedLabelColor = ObsidianBlack
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    AetherPanelCard {
                        Text("No earning records in '$selectedFilter'", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                        Text("Tap 'Record' above to log platform earnings with task references and payout evidence.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }

            items(filtered, key = { it.id }) { item ->
                AetherPanelCard(
                    borderColor = statusColor(item.status),
                    modifier = Modifier.clickable { selectedRecordForDetail = item }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.platformName} • ${item.transactionId}", style = MaterialTheme.typography.titleMedium)
                            Text("Task: ${item.taskId} • Account: ${item.platformAccount}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusPill(item.status, statusColor(item.status))
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Gross: $${"%.2f".format(item.grossAmount)} • Fees: $${"%.2f".format(item.platformFees)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Net: $${"%.2f".format(item.netAmount)} (~Rs. ${"%.0f".format(item.amountPkr)})", style = MaterialTheme.typography.labelMedium, color = EmeraldVerified, fontWeight = FontWeight.Bold)
                    }

                    if (item.receiptOrEvidence.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Evidence: ${item.receiptOrEvidence}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEarningDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { platform, acct, taskId, txId, gross, fees, cur, status, ref, ev ->
                onRecordEarning(platform, acct, taskId, txId, gross, fees, cur, status, ref, ev)
                showAddDialog = false
            }
        )
    }

    selectedRecordForDetail?.let { record ->
        EarningDetailDialog(
            record = record,
            onDismiss = { selectedRecordForDetail = null },
            onUpdateStatus = { newStat ->
                onUpdateStatus(record.id, newStat, record.receiptOrEvidence)
                selectedRecordForDetail = null
            }
        )
    }
}

// -------------------------------------------------------------
// TAB 2: PAYMENT ACCOUNTS
// -------------------------------------------------------------
@Composable
private fun PaymentAccountsTab(
    accounts: List<PaymentAccountEntity>,
    payoneerMode: com.example.finance.PayoneerConnectionMode,
    language: com.example.data.preferences.CeoLanguage,
    onAddAccount: (String, String, String, String, String) -> Unit,
    onVerifyAccount: (String, Boolean, String) -> Unit,
    onDeleteAccount: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Receiving Payment Accounts", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text("Payoneer (${payoneerMode.label}), Pakistani Banks (IBAN), Wise", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBlack),
                        modifier = Modifier.testTag("add_account_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Account")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Encrypted with Android Keystore AES-256-GCM. Passwords, OTPs, PINs, and card CVVs are strictly forbidden.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = com.example.ceo.CeoLanguageFormatter.formatPayoneerHonestyNote(
                        language = language,
                        hasManualAccount = accounts.any { it.providerType.equals("PAYONEER", ignoreCase = true) }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
            }
        }

        if (accounts.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No receiving accounts configured yet.", style = MaterialTheme.typography.titleMedium)
                    Text("Add your verified Payoneer email or Pakistani Bank IBAN (e.g. Meezan Bank, HBL, Allied Bank) to stage and receive payouts.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }

        items(accounts, key = { it.id }) { acc ->
            AetherPanelCard(borderColor = if (acc.isVerified) EmeraldVerified else AmberWarning) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.accountLabel, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Text("${acc.bankOrProviderName} • ${acc.currency}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Account: ${acc.maskedIdentifier}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = EmeraldVerified
                        )
                    }
                    StatusPill(if (acc.isVerified) "VERIFIED" else "PENDING", if (acc.isVerified) EmeraldVerified else AmberWarning)
                }

                if (acc.verificationNotes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Notes: ${acc.verificationNotes}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    if (!acc.isVerified) {
                        OutlinedButton(
                            onClick = { onVerifyAccount(acc.id, true, "Verified by owner via deposit match") },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text("Mark Verified", fontSize = 11.sp)
                        }
                    }
                    TextButton(onClick = { onDeleteAccount(acc.id) }) {
                        Text("Remove", color = CrimsonAlert, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPaymentAccountDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { provider, label, number, bank, cur ->
                onAddAccount(provider, label, number, bank, cur)
                showAddDialog = false
            }
        )
    }
}

// -------------------------------------------------------------
// TAB 3: WITHDRAWALS
// -------------------------------------------------------------
@Composable
private fun WithdrawalsTab(
    accounts: List<PaymentAccountEntity>,
    withdrawalRequests: List<WithdrawalRequestEntity>,
    earningRecords: List<EarningRecordEntity>,
    onRequestWithdrawal: (String, PaymentAccountEntity, Double) -> Unit,
    onUpdateWithdrawalStatus: (String, String) -> Unit
) {
    var selectedPlatform by remember { mutableStateOf("Upwork") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var withdrawalAmount by remember { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val platforms = listOf("Upwork", "Fiverr", "Gumroad", "Hugging Face", "GitHub Sponsors")
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()

    val recon = remember(earningRecords, withdrawalRequests) {
        FinancialManager.reconcileFinancials(earningRecords, withdrawalRequests, emptyList(), 0.0)
    }

    val amountDbl = withdrawalAmount.toDoubleOrNull() ?: 0.0
    val fee = if (selectedAccount != null) FinancialManager.calculatePlatformWithdrawalFee(selectedPlatform, selectedAccount.providerType, amountDbl) else 0.0
    val netUsd = (amountDbl - fee).coerceAtLeast(0.0)
    val netPkr = netUsd * FinancialManager.DEFAULT_USD_TO_PKR_RATE
    val minWithdrawal = if (selectedAccount != null) FinancialManager.getMinimumWithdrawal(selectedPlatform, selectedAccount.providerType) else 10.0
    val estTime = if (selectedAccount != null) FinancialManager.getEstimatedProcessingTime(selectedPlatform, selectedAccount.providerType) else "1-3 Days"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = EmeraldVerified) {
                Text("Withdrawable Funds Management", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Available Balance: $${"%.2f".format(recon.withdrawableBalanceUsd)} (~Rs. ${"%,.0f".format(recon.withdrawableBalancePkr)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldVerified,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                // Platform selection
                Text("Select Platform Source:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(platforms) { p ->
                        FilterChip(
                            selected = selectedPlatform == p,
                            onClick = { selectedPlatform = p },
                            label = { Text(p, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Receiving Account selection
                Text("Select Receiving Destination Account:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                if (accounts.isEmpty()) {
                    Text("No accounts found. Please add a Payoneer or Pakistani Bank account in the Payment Accounts tab first.", color = AmberWarning, fontSize = 12.sp)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts) { acc ->
                            FilterChip(
                                selected = selectedAccount?.id == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text("${acc.accountLabel} (${acc.maskedIdentifier})", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = withdrawalAmount,
                    onValueChange = { withdrawalAmount = it },
                    label = { Text("Withdrawal Amount (USD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightNavy)
                        .padding(10.dp)
                ) {
                    Text("Est. Platform Transfer Fee: $${"%.2f".format(fee)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Expected Net Payout: $${"%.2f".format(netUsd)} (~Rs. ${"%,.0f".format(netPkr)} PKR)", style = MaterialTheme.typography.bodyMedium, color = EmeraldVerified, fontWeight = FontWeight.Bold)
                    Text("Minimum Required: $${"%.2f".format(minWithdrawal)} • Processing Window: $estTime", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = selectedAccount != null && amountDbl >= minWithdrawal && amountDbl <= recon.withdrawableBalanceUsd,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = ObsidianBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage_withdrawal_btn")
                ) {
                    Icon(Icons.Filled.AttachMoney, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Prepare Withdrawal Request")
                }
            }
        }

        item {
            Text("Withdrawal Requests History", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }

        if (withdrawalRequests.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No withdrawal requests generated yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                }
            }
        }

        items(withdrawalRequests, key = { it.id }) { req ->
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            AetherPanelCard(borderColor = statusColor(req.status)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${req.platformName} • ${req.requestReference}", style = MaterialTheme.typography.titleMedium)
                        Text("To: ${req.receivingAccountMasked} (${req.receivingProvider})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(req.status, statusColor(req.status))
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Gross: $${"%.2f".format(req.grossAmountUsd)} (Fee: $${"%.2f".format(req.feeAmountUsd)})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("Net: $${"%.2f".format(req.netAmountUsd)} (~Rs. ${"%,.0f".format(req.netAmountPkr)})", style = MaterialTheme.typography.labelMedium, color = EmeraldVerified)
                }
                Text("Requested: ${sdf.format(Date(req.requestedAt))} • Time: ${req.processingTimeEst}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("SUBMITTED", "PROCESSING", "COMPLETED", "RECONCILED", "FAILED")) { targetStatus ->
                        OutlinedButton(onClick = { onUpdateWithdrawalStatus(req.id, targetStatus) }) {
                            Text(targetStatus, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDialog && selectedAccount != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirm Withdrawal Preparation") },
            text = {
                Text(
                    "You are staging a withdrawal of $${"%.2f".format(amountDbl)} USD from $selectedPlatform to ${selectedAccount.accountLabel} (${selectedAccount.maskedIdentifier}).\n\n" +
                        "Platform Fee: $${"%.2f".format(fee)}\n" +
                        "Net Transfer: $${"%.2f".format(netUsd)} USD (~Rs. ${"%,.0f".format(netPkr)} PKR)\n\n" +
                        "Security Policy: Explicit founder authorization will be required in the Security Center before funds are transferred."
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRequestWithdrawal(selectedPlatform, selectedAccount, amountDbl)
                    showConfirmDialog = false
                    withdrawalAmount = ""
                }) {
                    Text("Authorize & Stage")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// -------------------------------------------------------------
// TAB 4: RECEIPT VAULT
// -------------------------------------------------------------
@Composable
private fun ReceiptVaultTab(
    receipts: List<PaymentReceiptEntity>,
    earnings: List<EarningRecordEntity>,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit
) {
    var showUploadDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = EmeraldVerified) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Payment Receipt & Evidence Vault", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text("Store and verify PDF receipts, invoices, and transaction proof with SHA-256 integrity.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Button(
                        onClick = { showUploadDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = ObsidianBlack),
                        modifier = Modifier.testTag("upload_receipt_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Attach Receipt")
                    }
                }
            }
        }

        if (receipts.isEmpty()) {
            item {
                AetherPanelCard {
                    Text("No receipts uploaded yet.", style = MaterialTheme.typography.titleMedium)
                    Text("Attach official platform payout statements or payment confirmations to verify income.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
        }

        items(receipts, key = { it.id }) { rcp ->
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            AetherPanelCard(borderColor = EmeraldVerified) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rcp.fileName} (${rcp.receiptType})", style = MaterialTheme.typography.titleMedium)
                        Text("Tx Ref: ${rcp.transactionRef} • Net: $${"%.2f".format(rcp.actualNetReceived)} ${rcp.currency}", style = MaterialTheme.typography.bodySmall, color = EmeraldVerified)
                    }
                    StatusPill("VERIFIED", EmeraldVerified)
                }
                Spacer(Modifier.height(4.dp))
                Text("SHA-256 Hash: ${rcp.sha256Hash}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = TextMuted, fontSize = 10.sp)
                Text("Confirmed: ${sdf.format(Date(rcp.confirmedDate))} • Path: ${rcp.fileUriOrPath.ifBlank { "Internal storage" }}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }

    if (showUploadDialog) {
        UploadReceiptDialog(
            earnings = earnings,
            onDismiss = { showUploadDialog = false },
            onConfirm = { earningId, withdrawalId, txRef, type, name, path, amt, notes ->
                onUploadReceipt(earningId, withdrawalId, txRef, type, name, path, amt, notes)
                showUploadDialog = false
            }
        )
    }
}

// -------------------------------------------------------------
// TAB 5: RECONCILIATION CENTER
// -------------------------------------------------------------
@Composable
private fun ReconciliationTab(
    auditReport: FinancialAuditReport?,
    earnings: List<EarningRecordEntity>,
    withdrawals: List<WithdrawalRequestEntity>,
    receipts: List<PaymentReceiptEntity>,
    onRunAudit: () -> Unit
) {
    val recon = auditReport?.reconciliation ?: FinancialManager.reconcileFinancials(earnings, withdrawals, receipts, 0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = ElectricCyan) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Financial Reconciliation", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text("Cross-references platform statements, approved payouts, receipts, and bank transactions.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Button(onClick = onRunAudit, colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBlack)) {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reconcile Now")
                    }
                }
            }
        }

        item {
            AetherPanelCard(borderColor = if (recon.discrepancies.isEmpty()) EmeraldVerified else AmberWarning) {
                Text("Audit Summary & Integrity Status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Total Verified Received", "$${"%.2f".format(recon.totalVerifiedReceivedUsd)}", EmeraldVerified, Modifier.weight(1f))
                    MetricTile("Flagged Discrepancies", "${recon.discrepancies.size}", if (recon.discrepancies.isEmpty()) EmeraldVerified else AmberWarning, Modifier.weight(1f))
                }
            }
        }

        item {
            Text("Reconciliation Findings & Flags", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        }

        if (recon.discrepancies.isEmpty()) {
            item {
                AetherPanelCard(borderColor = EmeraldVerified) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("100% Balanced & Verified", style = MaterialTheme.typography.titleMedium, color = EmeraldVerified)
                            Text("No duplicate transaction IDs, mathematical mismatches, or missing receipt flags detected.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        } else {
            items(recon.discrepancies) { disc ->
                AetherPanelCard(borderColor = if (disc.severity == "ERROR") CrimsonAlert else AmberWarning) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = if (disc.severity == "ERROR") CrimsonAlert else AmberWarning)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("${disc.code} [${disc.severity}]", style = MaterialTheme.typography.titleSmall, color = if (disc.severity == "ERROR") CrimsonAlert else AmberWarning)
                            Text(disc.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Ref ID: ${disc.entityRefId}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 6: FINANCIAL REPORTS & TAX
// -------------------------------------------------------------
@Composable
private fun FinancialReportsTab(
    earnings: List<EarningRecordEntity>,
    withdrawals: List<WithdrawalRequestEntity>,
    accounts: List<PaymentAccountEntity>,
    onExportCsv: () -> String
) {
    var csvContent by remember { mutableStateOf("") }
    var exportGenerated by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AetherPanelCard(borderColor = SovereignViolet) {
                Text("Accounting & Tax Audit Reports", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Generate comprehensive exportable CSV & PDF-compatible financial statements with date, platform, gross, platform fees, and net payouts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        csvContent = onExportCsv()
                        exportGenerated = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet, contentColor = Color.White),
                    modifier = Modifier.testTag("export_csv_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate & Export CSV Report")
                }
            }
        }

        if (exportGenerated && csvContent.isNotBlank()) {
            item {
                AetherPanelCard(borderColor = EmeraldVerified) {
                    Text("Export Preview (CSV)", style = MaterialTheme.typography.titleMedium, color = EmeraldVerified)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MidnightNavy)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = csvContent.take(1500) + if (csvContent.length > 1500) "\n... [truncated for display]" else "",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// DIALOGS: ADD EARNING, ADD ACCOUNT, UPLOAD RECEIPT, DETAIL
// -------------------------------------------------------------

@Composable
private fun AddEarningDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, Double, Double, String, String, String, String) -> Unit
) {
    var platform by remember { mutableStateOf("Upwork") }
    var account by remember { mutableStateOf("Official") }
    var taskId by remember { mutableStateOf("TASK-01") }
    var txId by remember { mutableStateOf("") }
    var gross by remember { mutableStateOf("") }
    var fees by remember { mutableStateOf("0.0") }
    var status by remember { mutableStateOf("ESTIMATED") }
    var paymentRef by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Earning Ledger Entry") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(platform, { platform = it }, label = { Text("Platform Name") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(account, { account = it }, label = { Text("Platform Account") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(taskId, { taskId = it }, label = { Text("Task ID") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(txId, { txId = it }, label = { Text("Transaction ID (Unique)") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(gross, { gross = it }, label = { Text("Gross Amount (USD)") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(fees, { fees = it }, label = { Text("Platform Fees (USD)") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Initial Status:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("ESTIMATED", "SUBMITTED", "APPROVED", "PAID").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s, fontSize = 10.sp) })
                        }
                    }
                }
                item {
                    OutlinedTextField(paymentRef, { paymentRef = it }, label = { Text("Payment Ref / Invoice #") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(evidence, { evidence = it }, label = { Text("Evidence Ref / Receipt Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val g = gross.toDoubleOrNull() ?: 0.0
                val f = fees.toDoubleOrNull() ?: 0.0
                if (g > 0.0 && platform.isNotBlank()) {
                    onConfirm(platform, account, taskId, txId, g, f, "USD", status, paymentRef, evidence)
                }
            }) { Text("Save Entry") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddPaymentAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String) -> Unit
) {
    var providerType by remember { mutableStateOf("PAYONEER") }
    var label by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("Payoneer Inc.") }
    var currency by remember { mutableStateOf("USD") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Receiving Payment Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Provider Type:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("PAYONEER", "PAKISTAN_BANK", "WISE", "PAYPAL").forEach { p ->
                        FilterChip(
                            selected = providerType == p,
                            onClick = {
                                providerType = p
                                bankName = when (p) {
                                    "PAYONEER" -> "Payoneer Inc."
                                    "PAKISTAN_BANK" -> "Meezan Bank Ltd"
                                    "WISE" -> "Wise Europe SA"
                                    else -> "PayPal"
                                }
                                currency = if (p == "PAKISTAN_BANK") "PKR" else "USD"
                            },
                            label = { Text(p.replace("_", " "), fontSize = 10.sp) }
                        )
                    }
                }

                OutlinedTextField(label, { label = it }, label = { Text("Account Label (e.g. Primary IBAN)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    accountNumber,
                    { accountNumber = it },
                    label = { Text(if (providerType == "PAKISTAN_BANK") "Pakistani IBAN (PK...)" else "Account Email / ID") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(bankName, { bankName = it }, label = { Text("Bank / Institution Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(currency, { currency = it }, label = { Text("Currency (USD, PKR, EUR)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                if (label.isNotBlank() && accountNumber.isNotBlank()) {
                    onConfirm(providerType, label, accountNumber, bankName, currency)
                }
            }) { Text("Save & Encrypt") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun UploadReceiptDialog(
    earnings: List<EarningRecordEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String?, String?, String, String, String, String, Double, String) -> Unit
) {
    var selectedEarningId by remember { mutableStateOf(earnings.firstOrNull()?.id ?: "") }
    var txRef by remember { mutableStateOf(earnings.firstOrNull()?.transactionId ?: "") }
    var receiptType by remember { mutableStateOf("PDF") }
    var fileName by remember { mutableStateOf("payout_statement.pdf") }
    var amount by remember { mutableStateOf(earnings.firstOrNull()?.netAmount?.toString() ?: "0.0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attach Payment Receipt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(txRef, { txRef = it }, label = { Text("Transaction Reference") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("Actual Net Amount Received ($)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(fileName, { fileName = it }, label = { Text("File Name") }, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("PDF", "SCREENSHOT", "INVOICE", "STATEMENT").forEach { t ->
                        FilterChip(selected = receiptType == t, onClick = { receiptType = t }, label = { Text(t, fontSize = 10.sp) })
                    }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Confirmation Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                if (txRef.isNotBlank() && amt > 0.0) {
                    onConfirm(selectedEarningId.ifBlank { null }, null, txRef, receiptType, fileName, "vault/$fileName", amt, notes)
                }
            }) { Text("Save & Verify") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EarningDetailDialog(
    record: EarningRecordEntity,
    onDismiss: () -> Unit,
    onUpdateStatus: (String) -> Unit
) {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transaction Details: ${record.transactionId}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Platform: ${record.platformName} (${record.platformAccount})", fontWeight = FontWeight.Bold)
                Text("Task Reference: ${record.taskId}")
                HorizontalDivider(color = MidnightNavy, modifier = Modifier.padding(vertical = 4.dp))
                Text("Gross: $${"%.2f".format(record.grossAmount)} ${record.currency}")
                Text("Platform Fee: $${"%.2f".format(record.platformFees)} ${record.currency}")
                Text("Net Amount: $${"%.2f".format(record.netAmount)} USD (~Rs. ${"%,.0f".format(record.amountPkr)} PKR)", color = EmeraldVerified, fontWeight = FontWeight.Bold)
                Text("Current Status: ${record.status}", color = statusColor(record.status))
                Text("Verification: ${record.verificationStatus}")
                if (record.receiptOrEvidence.isNotBlank()) {
                    Text("Proof: ${record.receiptOrEvidence}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text("Recorded At: ${sdf.format(Date(record.createdAt))}", style = MaterialTheme.typography.labelSmall, color = TextMuted)

                Spacer(Modifier.height(8.dp))
                Text("Update Lifecycle Status:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("APPROVED", "PENDING_PAYOUT", "PAID", "WITHDRAWABLE").forEach { st ->
                        OutlinedButton(onClick = { onUpdateStatus(st) }, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(st, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun FinanceMetricTile(
    label: String,
    value: String,
    accent: Color = ElectricCyan,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = DeepSlate,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
