package com.example.finance

import com.example.core.security.SecretStore
import com.example.data.local.PaymentProviderConfigEntity
import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProviderDiagnosticResult(
    val providerKey: String,
    val status: String, // UNCONFIGURED, CONFIG_SAVED, SANDBOX_READY, LIVE_VERIFIED, ERROR
    val isSandbox: Boolean,
    val message: String,
    val officialDocsUrl: String
)

data class ProviderPayoutDispatchResult(
    val accepted: Boolean,
    val targetStatus: String, // PROCESSING, COMPLETED, FAILED, MANUAL_REQUIRED
    val providerTransactionId: String,
    val message: String
)

object PaymentProviderRegistry {

    val DEFAULT_PROVIDER_CONFIGS: List<PaymentProviderConfigEntity> = listOf(
        PaymentProviderConfigEntity(
            providerKey = "JAZZCASH",
            displayName = "JazzCash Merchant API",
            isEnabled = false,
            isSandboxMode = true,
            apiKeyOrPasswordAlias = "provider_jazzcash_creds",
            webhookSecretAlias = "provider_jazzcash_integrity_salt",
            endpointUrl = "https://sandbox.jazzcash.com.pk/ApplicationAPI/API/Payment/DoTransaction",
            connectionStatus = "UNCONFIGURED",
            onboardingRequirements = "Requires registered Pakistani business / SECP or NTN, JazzCash Corporate Merchant Portal approval, Merchant ID, Password, and Integrity Salt for HMAC-SHA256. Personal JazzCash wallets do NOT grant automated payout API access."
        ),
        PaymentProviderConfigEntity(
            providerKey = "EASYPAISA",
            displayName = "Easypaisa / Telenor Bank API",
            isEnabled = false,
            isSandboxMode = true,
            apiKeyOrPasswordAlias = "provider_easypaisa_creds",
            webhookSecretAlias = "provider_easypaisa_hash_key",
            endpointUrl = "https://easypaystg.easypaisa.com.pk/easypay-service/rest/v4/initiate-ma-transaction",
            connectionStatus = "UNCONFIGURED",
            onboardingRequirements = "Requires Easypaisa Business / Merchant Store ID, RSA/HMAC credentials, and whitelisted IP through Telenor Microfinance Bank. Personal Easypaisa accounts only support manual transfers."
        ),
        PaymentProviderConfigEntity(
            providerKey = "RAAST",
            displayName = "SBP Raast (Bank / EMI Partner API)",
            isEnabled = false,
            isSandboxMode = true,
            apiKeyOrPasswordAlias = "provider_raast_client_secret",
            webhookSecretAlias = "provider_raast_webhook_secret",
            endpointUrl = "",
            connectionStatus = "UNCONFIGURED",
            onboardingRequirements = "Personal Raast IDs do NOT provide an open API. Automated Raast disbursements require an authorized Pakistani Bank Corporate Host-to-Host / Open Banking API or SBP-licensed EMI (e.g., PayFast, Nayapay Business, Safepay) with mTLS/OAuth2."
        ),
        PaymentProviderConfigEntity(
            providerKey = "PAYONEER",
            displayName = "Payoneer Partner / Mass Payouts API",
            isEnabled = false,
            isSandboxMode = true,
            apiKeyOrPasswordAlias = FinancialManager.PAYONEER_API_TOKEN_ALIAS,
            webhookSecretAlias = "provider_payoneer_webhook_secret",
            endpointUrl = "https://api.sandbox.payoneer.com/v4/programs",
            connectionStatus = "UNCONFIGURED",
            onboardingRequirements = "Requires Payoneer Enterprise/Mass Payout partner approval, Program ID, and OAuth2 client credentials. Individual Payoneer accounts operate in MANUAL_RECORD_ONLY mode with verified receipt tracking."
        ),
        PaymentProviderConfigEntity(
            providerKey = "PAKISTAN_BANK",
            displayName = "Pakistani Bank IBAN Corporate / IBFT",
            isEnabled = false,
            isSandboxMode = true,
            apiKeyOrPasswordAlias = "provider_pk_bank_api_token",
            webhookSecretAlias = "provider_pk_bank_webhook_secret",
            endpointUrl = "",
            connectionStatus = "UNCONFIGURED",
            onboardingRequirements = "Requires Pakistani corporate bank account (Meezan, HBL, UBL, Alfalah, Sadapay Business) with IBFT/PRISM CMS API agreement; otherwise withdrawals route cleanly to Manual Payout with receipt verification."
        )
    )

    fun officialDocsUrl(providerKey: String): String = when (providerKey.uppercase()) {
        "JAZZCASH" -> "https://sandbox.jazzcash.com.pk/"
        "EASYPAISA" -> "https://easypaisa.com.pk/business/"
        "RAAST" -> "https://www.sbp.org.pk/dfs/Raast.html"
        "PAYONEER" -> "https://developer.payoneer.com/"
        "PAKISTAN_BANK" -> "https://www.sbp.org.pk/ps/IBFT.htm"
        else -> "https://www.sbp.org.pk/"
    }

    fun verifyWebhookHmacSha256(payload: String, signatureHex: String, secret: String): Boolean {
        if (payload.isBlank() || signatureHex.isBlank() || secret.isBlank()) return false
        return runCatching {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
            val computed = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            MessageDigestEqualsConstantTime.equals(
                computed.lowercase(),
                signatureHex.trim().removePrefix("sha256=").lowercase()
            )
        }.getOrDefault(false)
    }

    private object MessageDigestEqualsConstantTime {
        fun equals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) {
                diff = diff or (a[i].code xor b[i].code)
            }
            return diff == 0
        }
    }
}

class PaymentProviderClient(
    private val secretStore: SecretStore
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun runConnectionDiagnostics(
        config: PaymentProviderConfigEntity,
        backendBaseUrl: String,
        adminToken: String
    ): ProviderDiagnosticResult {
        val docs = PaymentProviderRegistry.officialDocsUrl(config.providerKey)
        val hasLocalSecret = config.apiKeyOrPasswordAlias.isNotBlank() && secretStore.hasSecret(config.apiKeyOrPasswordAlias)
        val hasMerchantId = config.merchantIdOrEmail.isNotBlank()

        if (!hasMerchantId && !hasLocalSecret) {
            return ProviderDiagnosticResult(
                providerKey = config.providerKey,
                status = "UNCONFIGURED",
                isSandbox = config.isSandboxMode,
                message = "Missing merchant/program credentials. Operating in Manual Payout & Receipt mode. ${config.onboardingRequirements}",
                officialDocsUrl = docs
            )
        }

        if (backendBaseUrl.isBlank() || adminToken.isBlank()) {
            val localStatus = if (hasMerchantId && hasLocalSecret) {
                if (config.isSandboxMode) "SANDBOX_READY" else "CONFIG_SAVED"
            } else {
                "CONFIG_SAVED"
            }
            return ProviderDiagnosticResult(
                providerKey = config.providerKey,
                status = localStatus,
                isSandbox = config.isSandboxMode,
                message = "Local provider profile saved (${if (config.isSandboxMode) "SANDBOX" else "PRODUCTION"}). Connect Aether Cloud Engine backend URL & token to run live server-side adapter handshake.",
                officialDocsUrl = docs
            )
        }

        return runCatching {
            val url = "${backendBaseUrl.trimEnd('/')}/api/finance/providers/${config.providerKey.lowercase()}/diagnostics"
            val body = JSONObject()
                .put("sandboxMode", config.isSandboxMode)
                .put("merchantIdOrEmail", config.merchantIdOrEmail)
                .put("endpointUrl", config.endpointUrl)
                .toString()
                .toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $adminToken")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { JSONObject(raw) }.getOrNull()
                if (resp.isSuccessful && parsed != null) {
                    val status = parsed.optString("connectionStatus", "CONFIG_SAVED")
                    val msg = parsed.optString("message", "Server diagnostics completed.")
                    ProviderDiagnosticResult(config.providerKey, status, config.isSandboxMode, msg, docs)
                } else {
                    ProviderDiagnosticResult(
                        config.providerKey,
                        "ERROR",
                        config.isSandboxMode,
                        "Backend returned HTTP ${resp.code}: ${parsed?.optString("error") ?: raw.take(140)}",
                        docs
                    )
                }
            }
        }.getOrElse { err ->
            ProviderDiagnosticResult(
                providerKey = config.providerKey,
                status = "ERROR",
                isSandbox = config.isSandboxMode,
                message = "Diagnostics unreachable: ${err.message ?: "network error"}",
                officialDocsUrl = docs
            )
        }
    }

    fun dispatchWithdrawalViaBackend(
        providerKey: String,
        withdrawalId: String,
        idempotencyKey: String,
        amountUsd: Double,
        amountPkr: Double,
        maskedDestination: String,
        isSandboxMode: Boolean,
        backendBaseUrl: String,
        adminToken: String
    ): ProviderPayoutDispatchResult {
        if (backendBaseUrl.isBlank() || adminToken.isBlank()) {
            return ProviderPayoutDispatchResult(
                accepted = false,
                targetStatus = "APPROVED",
                providerTransactionId = "",
                message = "Backend payout bridge not configured. Approved for Manual Payout execution with receipt upload."
            )
        }

        return runCatching {
            val url = "${backendBaseUrl.trimEnd('/')}/api/finance/providers/${providerKey.lowercase()}/payout"
            val payload = JSONObject()
                .put("withdrawalId", withdrawalId)
                .put("idempotencyKey", idempotencyKey)
                .put("amountUsd", amountUsd)
                .put("amountPkr", amountPkr)
                .put("maskedDestination", maskedDestination)
                .put("sandboxMode", isSandboxMode)
                .toString()
                .toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $adminToken")
                .addHeader("Idempotency-Key", idempotencyKey)
                .post(payload)
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (resp.isSuccessful && json != null) {
                    ProviderPayoutDispatchResult(
                        accepted = json.optBoolean("accepted", false),
                        targetStatus = json.optString("status", "PROCESSING"),
                        providerTransactionId = json.optString("providerTransactionId", ""),
                        message = json.optString("message", "Submitted to provider adapter.")
                    )
                } else {
                    ProviderPayoutDispatchResult(
                        accepted = false,
                        targetStatus = "FAILED",
                        providerTransactionId = "",
                        message = "Provider adapter error (${resp.code}): ${json?.optString("error") ?: raw.take(160)}"
                    )
                }
            }
        }.getOrElse { err ->
            ProviderPayoutDispatchResult(
                accepted = false,
                targetStatus = "FAILED",
                providerTransactionId = "",
                message = "Provider dispatch failed: ${err.message ?: "Network timeout"}"
            )
        }
    }
}
