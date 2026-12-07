package com.example.moneymatrix.engine

import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.moneymatrix.data.MoneyMatrixAccountEntity
import java.util.UUID

/**
 * 7. Autonomous Account Management:
 * Manages user accounts for approved earning platforms.
 * All credentials are encrypted in KeystoreVault.
 * Crucial operations (KYC/identity submission and withdrawal requests)
 * strictly require human approval via ApprovalRequestEntity.
 */
class MoneyMatrixAccountManager(
    private val dao: AetherDao,
    private val keystoreVault: KeystoreVault
) {

    /**
     * Seeds initial account representations if empty.
     */
    suspend fun seedInitialAccountsIfEmpty() {
        if (dao.getMoneyMatrixAccountsOnce().isEmpty()) {
            val initial = listOf(
                MoneyMatrixAccountEntity(
                    id = "mm_acc_tamasha",
                    platformId = "gp_tamasha",
                    platformName = "Tamasha TV Rewards",
                    accountEmail = "user.tamasha@pakistan.me",
                    maskedUsername = "tamasha_pk_user",
                    credentialSecretAlias = "mm_acc_tamasha_secret",
                    registrationStatus = "ACTIVE_VERIFIED",
                    verificationLevel = "PHONE_VERIFIED",
                    genuineCountry = "Pakistan",
                    accountRestrictionsNote = "Verified Pakistani mobile number. JazzCash connected.",
                    requiresUserApprovalForTx = true
                ),
                MoneyMatrixAccountEntity(
                    id = "mm_acc_freecash",
                    platformId = "gp_freecash",
                    platformName = "Freecash Global Rewards",
                    accountEmail = "user.freecash@gmail.com",
                    maskedUsername = "freecash_global_user",
                    credentialSecretAlias = "mm_acc_freecash_secret",
                    registrationStatus = "ACTIVE_VERIFIED",
                    verificationLevel = "EMAIL_VERIFIED",
                    genuineCountry = "Pakistan",
                    accountRestrictionsNote = "Primary IP whitelist active. Zero VPN policy compliant.",
                    requiresUserApprovalForTx = true
                )
            )
            // Store dummy encrypted secrets in KeystoreVault for demonstration
            keystoreVault.saveSecret("mm_acc_tamasha_secret", "enc_tamasha_session_token_xyz")
            keystoreVault.saveSecret("mm_acc_freecash_secret", "enc_freecash_api_key_abc")
            dao.upsertMoneyMatrixAccounts(initial)
        }
    }

    /**
     * Registers a new earning platform account with encrypted secret credentials.
     */
    suspend fun registerAccount(
        platformId: String,
        platformName: String,
        accountEmail: String,
        username: String,
        rawPasswordOrSecret: String,
        country: String = "Pakistan"
    ): MoneyMatrixAccountEntity {
        val accountId = "mm_acc_${UUID.randomUUID().toString().take(8)}"
        val secretAlias = "${accountId}_secret"

        if (rawPasswordOrSecret.isNotBlank()) {
            keystoreVault.saveSecret(secretAlias, rawPasswordOrSecret)
        }

        val entity = MoneyMatrixAccountEntity(
            id = accountId,
            platformId = platformId,
            platformName = platformName,
            accountEmail = accountEmail,
            maskedUsername = maskUsername(username),
            credentialSecretAlias = secretAlias,
            registrationStatus = "REGISTRATION_ASSISTED",
            verificationLevel = "UNVERIFIED",
            genuineCountry = country,
            requiresUserApprovalForTx = true
        )
        dao.upsertMoneyMatrixAccount(entity)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "AccountComplianceAgent",
                action = "ACCOUNT_REGISTERED",
                target = platformName,
                policyResult = "ALLOWED",
                details = "Registered account for $platformName ($accountEmail). Secret encrypted in KeystoreVault under alias $secretAlias."
            )
        )
        return entity
    }

    /**
     * Submits a KYC / Identity verification request to the human approval queue.
     * Autonomous agents are prohibited from submitting national identity documents without human review.
     */
    suspend fun requestKycVerificationApproval(
        accountId: String,
        documentType: String,
        justification: String
    ): ApprovalRequestEntity? {
        val account = dao.getMoneyMatrixAccountByIdOnce(accountId) ?: return null
        val approval = ApprovalRequestEntity(
            id = UUID.randomUUID().toString(),
            actionType = "KYC_IDENTITY_VERIFICATION",
            title = "KYC Approval: ${account.platformName}",
            summary = "Platform '${account.platformName}' requests identity verification ($documentType) to unlock withdrawals. Justification: $justification",
            requestedByAgent = "AccountComplianceAgent",
            payloadPreview = "Account: ${account.accountEmail} | Country: ${account.genuineCountry} | Document: $documentType",
            status = "PENDING"
        )
        dao.upsertApproval(approval)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "AccountComplianceAgent",
                action = "KYC_APPROVAL_REQUESTED",
                target = account.platformName,
                policyResult = "APPROVAL_REQUIRED",
                details = "Enqueued KYC request (${approval.id}) for human CEO approval."
            )
        )
        return approval
    }

    /**
     * Submits a financial withdrawal request to the human approval queue.
     */
    suspend fun requestWithdrawalApproval(
        accountId: String,
        amountUsd: Double,
        payoutMethod: String,
        destinationDetails: String
    ): ApprovalRequestEntity? {
        val account = dao.getMoneyMatrixAccountByIdOnce(accountId) ?: return null
        val approval = ApprovalRequestEntity(
            id = UUID.randomUUID().toString(),
            actionType = "FINANCIAL_TRANSACTION_WITHDRAWAL",
            title = "Withdrawal Approval: $${String.format("%.2f", amountUsd)} from ${account.platformName}",
            summary = "Withdrawal of $${String.format("%.2f", amountUsd)} requested via $payoutMethod to destination ($destinationDetails).",
            requestedByAgent = "PaymentTreasuryAgent",
            payloadPreview = "Platform: ${account.platformName} | Amount: $${String.format("%.2f", amountUsd)} | Method: $payoutMethod | Destination: $destinationDetails",
            status = "PENDING"
        )
        dao.upsertApproval(approval)

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "PaymentTreasuryAgent",
                action = "WITHDRAWAL_APPROVAL_REQUESTED",
                target = account.platformName,
                policyResult = "APPROVAL_REQUIRED",
                details = "Enqueued withdrawal approval (${approval.id}) for $${String.format("%.2f", amountUsd)} to $payoutMethod."
            )
        )
        return approval
    }

    /**
     * Updates account verification level once human approval or email link is completed.
     */
    suspend fun updateVerificationLevel(
        accountId: String,
        newLevel: String
    ): MoneyMatrixAccountEntity? {
        val account = dao.getMoneyMatrixAccountByIdOnce(accountId) ?: return null
        val newRegStatus = if (newLevel == "KYC_VERIFIED" || newLevel == "PHONE_VERIFIED") {
            "ACTIVE_VERIFIED"
        } else {
            account.registrationStatus
        }
        val updated = account.copy(
            verificationLevel = newLevel,
            registrationStatus = newRegStatus,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertMoneyMatrixAccount(updated)
        return updated
    }

    private fun maskUsername(raw: String): String {
        if (raw.length <= 4) return raw
        return "${raw.take(2)}***${raw.takeLast(2)}"
    }

    /**
     * Module 5: Prepares genuine registration package, profile bio, and document checklist
     * while strictly blocking fabricated addresses, fake identities, proxies, or duplicate accounts.
     */
    suspend fun prepareAccountRegistrationPackage(
        platformName: String,
        genuineCountry: String,
        legalFullName: String,
        desiredUsername: String,
        primarySkills: String
    ): Result<AccountOnboardingPackage> {
        val lowerCheck = "$platformName $genuineCountry $legalFullName $desiredUsername".lowercase()
        val bannedKeywords = listOf("fake", "spoof", "proxy", "vpn bypass", "burner", "duplicate account")
        if (bannedKeywords.any { it in lowerCheck }) {
            return Result.failure(IllegalArgumentException("Compliance Block: Fake identities, fabricated addresses, proxies, or duplicate accounts are strictly prohibited."))
        }
        val cleanCountry = genuineCountry.trim().ifBlank { "Pakistan" }
        val existingOnSamePlatform = dao.getMoneyMatrixAccountsOnce().any {
            it.platformName.equals(platformName.trim(), ignoreCase = true)
        }
        if (existingOnSamePlatform) {
            return Result.failure(IllegalArgumentException("Single-account policy: An account for $platformName already exists in Account Vault."))
        }

        val bioDraft = "$legalFullName — Verified specialist based in $cleanCountry focusing on $primarySkills. Committed to authentic deliverables, clear documentation, and platform Terms compliance."
        val checklist = listOf(
            "Valid Government ID (CNIC / Passport matching $cleanCountry residence)",
            "Real residential address & phone number verification ($cleanCountry)",
            "Matching beneficiary bank IBAN / Payoneer / JazzCash legal name",
            "Tax residency form (W-8BEN / NTN) when prompted by platform"
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_compliance",
                action = "ONBOARDING_PACKAGE_PREPARED",
                target = platformName,
                policyResult = "APPROVAL_REQUIRED",
                details = "Prepared honest registration package & KYC checklist for $cleanCountry. Human approval required before account creation."
            )
        )
        return Result.success(
            AccountOnboardingPackage(
                platformName = platformName.trim(),
                genuineCountry = cleanCountry,
                suggestedUsername = desiredUsername.trim().lowercase().replace(Regex("[^a-z0-9._-]"), ""),
                usernameRuleValid = desiredUsername.trim().length in 4..24,
                profileBioDraft = bioDraft,
                requiredDocuments = checklist,
                requiresHumanApprovalToCreate = true
            )
        )
    }

    data class AccountOnboardingPackage(
        val platformName: String,
        val genuineCountry: String,
        val suggestedUsername: String,
        val usernameRuleValid: Boolean,
        val profileBioDraft: String,
        val requiredDocuments: List<String>,
        val requiresHumanApprovalToCreate: Boolean
    )
}
