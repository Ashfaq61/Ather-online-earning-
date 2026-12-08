package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DoubleEntryLedgerEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.PaymentProviderConfigEntity
import com.example.data.local.ReconciliationRecordEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.finance.FinancialManager
import com.example.finance.FinancialReconciliationSummary
import com.example.finance.PaymentProviderRegistry
import com.example.finance.ProviderDiagnosticResult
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

@Composable
internal fun PaymentEmpireAccountsTab(
    accounts: List<PaymentAccountEntity>,
    onAddAccount: (String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onEditAccount: (String, String, String, String, String, String) -> Unit,
    onVerifyAccount: (String, Boolean, String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onSetDefaultAccount: (String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PaymentAccountEntity?>(null) }

    Column(Modifier.fillMaxSize().testTag("mm_pay_accounts_tab")) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MidnightNavy),
            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Encrypted Vault (JazzCash, Easypaisa, Raast, Pakistani IBAN, Payoneer, Wise, PayPal). Never enter wallet PINs, MPINs, OTPs, or passwords.",
                    color = TextSecondary,
                    fontSize = 10.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { showAdd = true },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            modifier = Modifier.fillMaxWidth().testTag("btn_add_payout_account")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Saved Payment Account", color = ObsidianBlack, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (accounts.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No saved payout accounts yet. Add JazzCash, Easypaisa, Raast ID/IBAN, Bank IBAN, Payoneer, Wise, or PayPal.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(accounts, key = { it.id }) { acc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepSlate),
                        border = BorderStroke(1.dp, if (acc.isDefault) EmeraldVerified else BorderGlow),
                        modifier = Modifier.fillMaxWidth().testTag("payout_acc_${acc.id}")
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(acc.accountLabel, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (acc.isDefault) EmpirePill("DEFAULT", EmeraldVerified)
                                    EmpirePill(if (acc.isVerified) "VERIFIED" else "UNVERIFIED", if (acc.isVerified) EmeraldVerified else AmberWarning)
                                }
                            }
                            Text("${acc.providerType} (${acc.bankOrProviderName}) • ${acc.currency}", color = ElectricCyan, fontSize = 12.sp)
                            Text("Identifier: ${acc.maskedIdentifier}", color = TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            if (acc.accountHolderName.isNotBlank()) {
                                Text("Holder: ${acc.accountHolderName}", color = TextMuted, fontSize = 10.sp)
                            }
                            if (acc.raastId.isNotBlank()) {
                                Text("Raast ID: ${FinancialManager.maskAccountIdentifier(acc.raastId, "RAAST")}", color = TextMuted, fontSize = 10.sp)
                            }
                            if (acc.iban.isNotBlank()) {
                                Text("IBAN: ${FinancialManager.maskAccountIdentifier(acc.iban, "PAKISTAN_BANK")}", color = TextMuted, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!acc.isDefault) {
                                    OutlinedButton(onClick = { onSetDefaultAccount(acc.id) }) {
                                        Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Default", fontSize = 10.sp)
                                    }
                                }
                                OutlinedButton(onClick = { onVerifyAccount(acc.id, !acc.isVerified, if (!acc.isVerified) "Verified by owner" else "Marked unverified") }) {
                                    Text(if (acc.isVerified) "Unverify" else "Verify", fontSize = 10.sp)
                                }
                                IconButton(onClick = { editing = acc }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit account", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteAccount(acc.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete account", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddPayoutAccountDialog(
            onDismiss = { showAdd = false },
            onSave = { p, lbl, num, bank, cur, holder, raast, iban, def ->
                onAddAccount(p, lbl, num, bank, cur, holder, raast, iban, def)
                showAdd = false
            }
        )
    }

    editing?.let { target ->
        EditPayoutAccountDialog(
            account = target,
            onDismiss = { editing = null },
            onSave = { lbl, bank, holder, raast, iban ->
                onEditAccount(target.id, lbl, bank, holder, raast, iban)
                editing = null
            }
        )
    }
}

@Composable
private fun AddPayoutAccountDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Boolean) -> Unit
) {
    val providers = listOf("JAZZCASH", "EASYPAISA", "RAAST", "PAKISTAN_BANK", "PAYONEER", "WISE", "PAYPAL")
    var selectedProvider by remember { mutableStateOf("JAZZCASH") }
    var label by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("JazzCash") }
    var holderName by remember { mutableStateOf("") }
    var raastId by remember { mutableStateOf("") }
    var iban by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("PKR") }
    var setDefault by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedSurface,
        title = { Text("Add Payout Account", color = ElectricCyan, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    providers.forEach { p ->
                        FilterChip(
                            selected = selectedProvider == p,
                            onClick = {
                                selectedProvider = p
                                currency = if (p in setOf("JAZZCASH", "EASYPAISA", "RAAST", "PAKISTAN_BANK")) "PKR" else "USD"
                                bankName = when (p) {
                                    "JAZZCASH" -> "JazzCash"
                                    "EASYPAISA" -> "Easypaisa / Telenor Bank"
                                    "RAAST" -> "SBP Raast"
                                    "PAKISTAN_BANK" -> "Meezan Bank"
                                    else -> p
                                }
                            },
                            label = { Text(p, fontSize = 9.sp) }
                        )
                    }
                }
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Account Label (e.g. Primary JazzCash)") }, singleLine = true)
                OutlinedTextField(value = holderName, onValueChange = { holderName = it }, label = { Text("Account Holder Name") }, singleLine = true)
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank / Wallet Provider Name") }, singleLine = true)
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Mobile 03XXXXXXXXX / IBAN / Email (NO PIN/OTP)") }, singleLine = true)
                if (selectedProvider in setOf("RAAST", "PAKISTAN_BANK", "JAZZCASH", "EASYPAISA")) {
                    OutlinedTextField(value = raastId, onValueChange = { raastId = it }, label = { Text("Optional Raast ID") }, singleLine = true)
                    OutlinedTextField(value = iban, onValueChange = { iban = it }, label = { Text("Optional IBAN (PK...)") }, singleLine = true)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = setDefault, onCheckedChange = { setDefault = it })
                    Text("Set as Default Payout Account", color = TextSecondary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedProvider, label, accountNumber, bankName, currency, holderName, raastId, iban, setDefault) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
            ) {
                Text("Encrypt & Save", color = ObsidianBlack)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

@Composable
private fun EditPayoutAccountDialog(
    account: PaymentAccountEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var label by remember { mutableStateOf(account.accountLabel) }
    var bankName by remember { mutableStateOf(account.bankOrProviderName) }
    var holder by remember { mutableStateOf(account.accountHolderName) }
    var raastId by remember { mutableStateOf(account.raastId) }
    var iban by remember { mutableStateOf(account.iban) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedSurface,
        title = { Text("Edit Payout Account", color = ElectricCyan, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Account Label") }, singleLine = true)
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank / Wallet Name") }, singleLine = true)
                OutlinedTextField(value = holder, onValueChange = { holder = it }, label = { Text("Holder Name") }, singleLine = true)
                OutlinedTextField(value = raastId, onValueChange = { raastId = it }, label = { Text("Raast ID") }, singleLine = true)
                OutlinedTextField(value = iban, onValueChange = { iban = it }, label = { Text("IBAN") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, bankName, holder, raastId, iban) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
            ) {
                Text("Save Changes", color = ObsidianBlack)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

@Composable
internal fun PaymentEmpireWithdrawalsTab(
    summary: FinancialReconciliationSummary,
    accounts: List<PaymentAccountEntity>,
    withdrawals: List<WithdrawalRequestEntity>,
    onStageWithdrawal: (String, PaymentAccountEntity, Double) -> Unit,
    onUpdateWithdrawalStatus: (String, String, String, String, String) -> Unit,
    onExecuteWithdrawalViaProvider: (String) -> Unit,
    onUploadReceipt: (String?, String?, String, String, String, String, Double, String) -> Unit
) {
    val defaultAccount = remember(accounts) { accounts.firstOrNull { it.isDefault } ?: accounts.firstOrNull() }
    var selectedAccountId by remember(accounts) { mutableStateOf(defaultAccount?.id.orEmpty()) }
    val activeAccount = accounts.firstOrNull { it.id == selectedAccountId } ?: defaultAccount
    var platformSource by remember { mutableStateOf("Upwork") }
    var amountText by remember { mutableStateOf("25.00") }
    var completeTarget by remember { mutableStateOf<WithdrawalRequestEntity?>(null) }

    val requestedAmt = amountText.toDoubleOrNull() ?: 0.0
    val previewFee = activeAccount?.let { FinancialManager.calculatePlatformWithdrawalFee(platformSource, it.providerType, requestedAmt) } ?: 0.0
    val previewTax = activeAccount?.let { FinancialManager.calculateWithdrawalTaxUsd(it.providerType, requestedAmt) } ?: 0.0
    val previewNet = (requestedAmt - previewFee - previewTax).coerceAtLeast(0.0)
    val previewPkr = FinancialManager.convertUsdToPkr(previewNet, summary.exchangeRateUsdToPkr)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_pay_withdrawals_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Request Real Withdrawal (Manual Payout)", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("API is not required. After approval, you send the money yourself from JazzCash, Easypaisa, Raast or your bank. A request is never paid automatically.", color = TextSecondary, fontSize = 11.sp)
                    Text(
                        "Verified Withdrawable: $${"%.2f".format(summary.dashboardMetrics.verifiedWithdrawableBalanceUsd)} USD | Max Single Payout: $${FinancialManager.getMaximumWithdrawal()}",
                        color = EmeraldVerified,
                        fontSize = 12.sp
                    )
                    if (accounts.isEmpty()) {
                        Text("Add a payout account in the Accounts tab before requesting a withdrawal.", color = AmberWarning, fontSize = 12.sp)
                    } else {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            accounts.forEach { acc ->
                                FilterChip(
                                    selected = acc.id == activeAccount?.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text("${acc.providerType}: ${acc.maskedIdentifier}", fontSize = 10.sp) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = platformSource,
                            onValueChange = { platformSource = it },
                            label = { Text("Source Platform (Upwork, Fiverr, AdSense...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("Gross Withdrawal Amount (USD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Preview -> Fee: $${"%.2f".format(previewFee)} | Est. Tax: $${"%.2f".format(previewTax)} | Net: $${"%.2f".format(previewNet)} (~Rs. ${"%.0f".format(previewPkr)} PKR)",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = {
                                if (activeAccount != null && requestedAmt > 0.0) {
                                    onStageWithdrawal(platformSource, activeAccount, requestedAmt)
                                }
                            },
                            enabled = activeAccount != null && requestedAmt > 0.0,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified),
                            modifier = Modifier.fillMaxWidth().testTag("btn_stage_real_withdrawal")
                        ) {
                            Text("Reserve Funds & Request CEO Approval", color = ObsidianBlack, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text("Withdrawal Lifecycle History (${withdrawals.size})", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        if (withdrawals.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = DeepSlate), modifier = Modifier.fillMaxWidth()) {
                    Text("No withdrawals requested yet.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(withdrawals, key = { it.id }) { w ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlate),
                    border = BorderStroke(1.dp, BorderGlow),
                    modifier = Modifier.fillMaxWidth().testTag("withdrawal_card_${w.id}")
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${w.requestReference} • ${w.receivingProvider}", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            EmpirePill(w.status, statusColorFor(w.status))
                        }
                        Text("Account: ${w.receivingAccountMasked} | Source: ${w.platformName}", color = TextSecondary, fontSize = 11.sp)
                        Text(
                            "Gross $${"%.2f".format(w.grossAmountUsd)} | Fee $${"%.2f".format(w.feeAmountUsd)} | Tax $${"%.2f".format(w.taxAmountUsd)} | Net $${"%.2f".format(w.netAmountUsd)} (Rs. ${"%.0f".format(w.netAmountPkr)})",
                            color = EmeraldVerified,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (w.approvalNotes.isNotBlank()) {
                            Text("Risk / Review Note: ${w.approvalNotes}", color = AmberWarning, fontSize = 10.sp)
                        }
                        if (w.providerTransactionId.isNotBlank() || w.receiptRef.isNotBlank()) {
                            Text("Tx / Receipt Ref: ${w.providerTransactionId.ifBlank { w.receiptRef }}", color = ElectricCyan, fontSize = 10.sp)
                        }
                        if (w.failureReason.isNotBlank()) {
                            Text("Failure Reason: ${w.failureReason}", color = CrimsonAlert, fontSize = 10.sp)
                        }
                        if (w.status in setOf("REQUESTED", "UNDER_REVIEW", "APPROVED", "PROCESSING")) {
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (w.status in setOf("REQUESTED", "UNDER_REVIEW")) {
                                    OutlinedButton(onClick = { onUpdateWithdrawalStatus(w.id, "APPROVED", "", "", "") }) {
                                        Text("Approve", fontSize = 10.sp)
                                    }
                                }
                                if (w.status == "APPROVED") {
                                    Button(
                                        onClick = { onExecuteWithdrawalViaProvider(w.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet)
                                    ) {
                                        Text("Prepare Manual Payout", fontSize = 10.sp)
                                    }
                                }
                                OutlinedButton(onClick = { completeTarget = w }) {
                                    Text("Confirm Paid w/ Receipt", color = EmeraldVerified, fontSize = 10.sp)
                                }
                                OutlinedButton(onClick = { onUpdateWithdrawalStatus(w.id, "FAILED", "", "", "Marked failed — reserve released") }) {
                                    Text("Fail & Release", color = CrimsonAlert, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    completeTarget?.let { w ->
        var txRef by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("I confirm that I personally sent this transfer.") }
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            containerColor = ElevatedSurface,
            title = { Text("Confirm Your Manual Transfer", color = EmeraldVerified, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Only continue after you have personally sent the money. Enter the real JazzCash / Easypaisa / bank transaction reference. This records your confirmation; it does not verify an attached receipt file.", color = TextSecondary, fontSize = 11.sp)
                    OutlinedTextField(value = txRef, onValueChange = { txRef = it }, label = { Text("Actual transfer reference / Tx ID") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Receipt Verification Note") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (txRef.isNotBlank()) {
                            onUploadReceipt(null, w.id, txRef, "MANUAL_REFERENCE", "manual_payout_${w.requestReference}.txt", "manual-reference-only://no-file", w.netAmountUsd, notes)
                            completeTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                ) {
                    Text("I Sent It — Record Paid", color = ObsidianBlack)
                }
            },
            dismissButton = { TextButton(onClick = { completeTarget = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
internal fun PaymentEmpireReconciliationTab(
    summary: FinancialReconciliationSummary,
    reconciliationRecords: List<ReconciliationRecordEntity>,
    doubleEntryLedger: List<DoubleEntryLedgerEntity>,
    onRunAudit: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_pay_recon_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                border = BorderStroke(1.dp, BorderGlow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Reconciliation & Audit Center", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Button(
                            onClick = onRunAudit,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.testTag("btn_run_recon_audit")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Audit Now", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Discrepancies: ${summary.discrepancies.size} • Reconciled Records: ${reconciliationRecords.size} • Double-Entry Rows: ${doubleEntryLedger.size}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (summary.discrepancies.isNotEmpty()) {
            item { Text("Flagged Discrepancies", color = CrimsonAlert, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            items(summary.discrepancies) { d ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlate),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("${d.code} [${d.severity}]", color = CrimsonAlert, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(d.message, color = TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item { Text("Reconciliation Audit Table", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        val rows = reconciliationRecords.ifEmpty { summary.reconciliationRecords }
        items(rows, key = { it.id }) { rec ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = BorderStroke(1.dp, statusColorFor(rec.reconciliationStatus).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${rec.itemType}: ${rec.platformOrProvider}", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        EmpirePill(rec.reconciliationStatus, statusColorFor(rec.reconciliationStatus))
                    }
                    Text(
                        "Ref: ${rec.externalReference} | Reported: $${"%.2f".format(rec.reportedAmount)} | Actual: $${"%.2f".format(rec.actualReceivedAmount)} | Delta: $${"%.2f".format(rec.discrepancyAmount)}",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                    Text(rec.discrepancyReason, color = TextMuted, fontSize = 10.sp)
                }
            }
        }

        item { Text("Immutable Double-Entry Ledger (Recent)", color = SovereignViolet, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        items(doubleEntryLedger.take(20), key = { it.id }) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = ElevatedSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(8.dp)) {
                    Text("${row.debitAccount}  ->  ${row.creditAccount}", color = ElectricCyan, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("${"%.2f".format(row.amount)} ${row.currency} • ${row.description}", color = TextPrimary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
internal fun PaymentEmpireProvidersReportsTab(
    summary: FinancialReconciliationSummary,
    earnings: List<EarningRecordEntity>,
    withdrawals: List<WithdrawalRequestEntity>,
    providerConfigs: List<PaymentProviderConfigEntity>,
    lastDiagnostic: ProviderDiagnosticResult?,
    csvExportPreview: String?,
    pdfExportPath: String?,
    onSaveProviderConfig: (String, String, String, String, String, Boolean, Boolean) -> Unit,
    onRunDiagnostics: (String) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: (String) -> Unit
) {
    var editingProvider by remember { mutableStateOf<PaymentProviderConfigEntity?>(null) }
    var selectedReportType by remember { mutableStateOf("DAILY_SUMMARY") }
    val reportTypes = listOf("DAILY_SUMMARY", "WEEKLY_SUMMARY", "MONTHLY_SUMMARY", "PLATFORM_WISE", "PAYER_WISE", "AGENT_WISE", "DISCREPANCIES", "FEES_AND_TAXES")

    val activeConfigs = if (providerConfigs.isNotEmpty()) providerConfigs else PaymentProviderRegistry.DEFAULT_PROVIDER_CONFIGS

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("mm_pay_providers_reports_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Export & Reports Section (Module 9)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Financial Reports & Exports (CSV / Real Android PDF)", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reportTypes.forEach { r ->
                            FilterChip(selected = selectedReportType == r, onClick = { selectedReportType = r }, label = { Text(r, fontSize = 9.sp) })
                        }
                    }
                    Text(buildReportDigest(selectedReportType, summary, earnings, withdrawals), color = TextSecondary, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportCsv,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.weight(1f).testTag("btn_export_csv_empire")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export CSV", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onExportPdf(selectedReportType) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified),
                            modifier = Modifier.weight(1f).testTag("btn_export_pdf_empire")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export PDF", color = ObsidianBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!pdfExportPath.isNullOrBlank()) {
                        Text("Last PDF Saved: $pdfExportPath", color = EmeraldVerified, fontSize = 10.sp)
                    }
                    if (!csvExportPreview.isNullOrBlank()) {
                        Text(csvExportPreview.lines().take(5).joinToString("\n"), color = TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        item {
            Text("Payment Provider API Integrations & Diagnostics", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                "Honesty Notice: Personal JazzCash/Easypaisa/Raast accounts do not provide automated payout APIs. Merchant or corporate banking partner onboarding is required for live automatic payouts.",
                color = AmberWarning,
                fontSize = 10.sp
            )
        }

        if (lastDiagnostic != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedSurface),
                    border = BorderStroke(1.dp, statusColorFor(lastDiagnostic.status))
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Last Diagnostic (${lastDiagnostic.providerKey}): ${lastDiagnostic.status}", color = statusColorFor(lastDiagnostic.status), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(lastDiagnostic.message, color = TextPrimary, fontSize = 11.sp)
                        Text("Official Docs: ${lastDiagnostic.officialDocsUrl}", color = ElectricCyan, fontSize = 10.sp)
                    }
                }
            }
        }

        items(activeConfigs, key = { it.providerKey }) { cfg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepSlate),
                border = BorderStroke(1.dp, statusColorFor(cfg.connectionStatus).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("provider_cfg_${cfg.providerKey}")
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(cfg.displayName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        EmpirePill(cfg.connectionStatus, statusColorFor(cfg.connectionStatus))
                    }
                    Text("Mode: ${if (cfg.isSandboxMode) "SANDBOX" else "PRODUCTION"} • Merchant ID: ${cfg.merchantIdOrEmail.ifBlank { "Not configured" }}", color = ElectricCyan, fontSize = 11.sp)
                    Text(cfg.onboardingRequirements, color = TextMuted, fontSize = 10.sp)
                    if (cfg.lastDiagnosticsNote.isNotBlank()) {
                        Text("Note: ${cfg.lastDiagnosticsNote}", color = TextSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingProvider = cfg }, modifier = Modifier.weight(1f)) {
                            Text("Configure Credentials", fontSize = 10.sp)
                        }
                        Button(
                            onClick = { onRunDiagnostics(cfg.providerKey) },
                            colors = ButtonDefaults.buttonColors(containerColor = SovereignViolet),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Run Diagnostics", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    editingProvider?.let { cfg ->
        var merchantId by remember { mutableStateOf(cfg.merchantIdOrEmail) }
        var apiSecret by remember { mutableStateOf("") }
        var webhookSecret by remember { mutableStateOf("") }
        var endpoint by remember { mutableStateOf(cfg.endpointUrl) }
        var sandbox by remember { mutableStateOf(cfg.isSandboxMode) }
        var enabled by remember { mutableStateOf(cfg.isEnabled) }

        AlertDialog(
            onDismissRequest = { editingProvider = null },
            containerColor = ElevatedSurface,
            title = { Text("Configure ${cfg.displayName}", color = ElectricCyan, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(cfg.onboardingRequirements, color = AmberWarning, fontSize = 10.sp)
                    OutlinedTextField(value = merchantId, onValueChange = { merchantId = it }, label = { Text("Merchant / Store / Program ID") }, singleLine = true)
                    OutlinedTextField(value = apiSecret, onValueChange = { apiSecret = it }, label = { Text("API Password / Token (Encrypted in Keystore)") }, singleLine = true)
                    OutlinedTextField(value = webhookSecret, onValueChange = { webhookSecret = it }, label = { Text("HMAC Integrity Salt / Webhook Secret") }, singleLine = true)
                    OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Gateway Endpoint URL (Optional)") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sandbox Mode (Safe Testing)", color = TextSecondary, fontSize = 12.sp)
                        Switch(checked = sandbox, onCheckedChange = { sandbox = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Adapter Enabled", color = TextSecondary, fontSize = 12.sp)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveProviderConfig(cfg.providerKey, merchantId, apiSecret, webhookSecret, endpoint, sandbox, enabled)
                        editingProvider = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                ) {
                    Text("Save in Keystore", color = ObsidianBlack)
                }
            },
            dismissButton = { TextButton(onClick = { editingProvider = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

private fun buildReportDigest(
    reportType: String,
    summary: FinancialReconciliationSummary,
    earnings: List<EarningRecordEntity>,
    withdrawals: List<WithdrawalRequestEntity>
): String {
    val m = summary.dashboardMetrics
    return when (reportType) {
        "PLATFORM_WISE" -> {
            val grouped = earnings.groupBy { it.platformName }.entries.joinToString(" | ") { "${it.key}: $${"%.2f".format(it.value.sumOf { e -> e.netAmount })}" }
            if (grouped.isBlank()) "No platform earnings recorded." else grouped
        }
        "PAYER_WISE" -> {
            val grouped = earnings.groupBy { it.payerName.ifBlank { it.platformAccount.ifBlank { it.platformName } } }
                .entries.joinToString(" | ") { "${it.key}: $${"%.2f".format(it.value.sumOf { e -> e.netAmount })}" }
            if (grouped.isBlank()) "No payer attributions recorded." else grouped
        }
        "AGENT_WISE" -> {
            val grouped = earnings.groupBy { it.responsibleAgentId.ifBlank { "mm_agent_scout" } }
                .entries.joinToString(" | ") { "${it.key}: $${"%.2f".format(it.value.sumOf { e -> e.netAmount })}" }
            if (grouped.isBlank()) "No agent revenue recorded yet." else grouped
        }
        "DISCREPANCIES" -> "${summary.discrepancies.size} discrepancy alert(s) | Total Failed Withdrawals: $${"%.2f".format(m.failedPaymentsUsd)}"
        "FEES_AND_TAXES" -> "Platform Fees: $${"%.2f".format(m.totalPlatformFeesUsd)} | Withdrawal Taxes: $${"%.2f".format(m.totalTaxesUsd)} | Total Expenses: $${"%.2f".format(summary.totalExpensesUsd)}"
        else -> "$reportType -> Withdrawable: $${"%.2f".format(m.verifiedWithdrawableBalanceUsd)} | Pending: $${"%.2f".format(m.pendingPaymentsUsd)} | Paid: $${"%.2f".format(m.totalSuccessfullyPaidUsd)} | Requests: ${withdrawals.size}"
    }
}
