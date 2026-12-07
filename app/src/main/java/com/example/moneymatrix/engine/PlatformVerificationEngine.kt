package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.PlatformVerificationProfileEntity
import java.util.UUID

/**
 * 3 & 4. Platform Verification Engine + Country & Payment Intelligence:
 * Enforces the 14-point verification audit and strict confidence rules.
 * Never labels a platform VERIFIED_OFFICIAL merely because it appears in a search result.
 * Never assumes every platform supports every payment method.
 */
class PlatformVerificationEngine(
    private val dao: AetherDao,
    private val researchClient: OpenSourceResearchClient
) {
    companion object {
        const val CONF_VERIFIED_OFFICIAL = "VERIFIED_OFFICIAL"
        const val CONF_OFFICIAL_INFO = "OFFICIAL_INFORMATION_AVAILABLE"
        const val CONF_ELIGIBILITY_CHECK = "ELIGIBILITY_REQUIRES_CHECK"
        const val CONF_UNVERIFIED = "UNVERIFIED"
        const val CONF_SUSPICIOUS = "SUSPICIOUS"
        const val CONF_REJECTED = "REJECTED"

        val PAKISTAN_RAILS = listOf(
            "JAZZCASH",
            "EASYPAISA",
            "RAAST",
            "PAKISTAN_BANK_IBAN",
            "PAYONEER",
            "DIRECT_BANK_TRANSFER"
        )

        val GLOBAL_RAILS = listOf(
            "PAYONEER",
            "WISE",
            "STRIPE_CONNECT",
            "DIRECT_BANK_TRANSFER",
            "PAYPAL"
        )
    }

    data class VerificationChecklistInput(
        val platformId: String,
        val platformName: String,
        val officialUrl: String,
        val selectedCountryCode: String,
        val isGenuineEntity: Boolean,
        val acceptsSelectedCountry: Boolean,
        val registrationOpen: Boolean,
        val availableWork: String,
        val requiredSkills: String,
        val actualPaymentMethods: List<String>,
        val minPayoutUsd: Double,
        val feesDescription: String,
        val paymentSchedule: String,
        val countryRestrictions: String,
        val requiresIdVerification: Boolean,
        val permitsAiAssistedWork: String,
        val permitsAutomation: String,
        val termsSummary: String,
        val supportedCountries: List<String>,
        val supportedCurrencies: List<String>,
        val taxDocumentation: String,
        val hasVerifiedOfficialUrl: Boolean,
        val hasOfficialDocsAndTos: Boolean,
        val suspiciousSignals: List<String> = emptyList(),
        val upfrontFeeRequired: Boolean = false
    )

    /**
     * Evaluates the 14-question verification matrix and determines strict confidence level.
     */
    fun evaluateConfidenceLevel(input: VerificationChecklistInput): String {
        if (input.upfrontFeeRequired || !input.isGenuineEntity) {
            return CONF_REJECTED
        }
        if (input.suspiciousSignals.isNotEmpty() || input.actualPaymentMethods.isEmpty()) {
            return CONF_SUSPICIOUS
        }
        val missingCritical = input.availableWork.isBlank() ||
            input.requiredSkills.isBlank() ||
            input.termsSummary.isBlank() ||
            input.paymentSchedule.isBlank()

        return when {
            !input.hasVerifiedOfficialUrl && !input.hasOfficialDocsAndTos -> CONF_UNVERIFIED
            !input.acceptsSelectedCountry || missingCritical -> CONF_ELIGIBILITY_CHECK
            input.hasVerifiedOfficialUrl && input.hasOfficialDocsAndTos && input.registrationOpen ->
                CONF_VERIFIED_OFFICIAL
            input.hasOfficialDocsAndTos -> CONF_OFFICIAL_INFO
            else -> CONF_UNVERIFIED
        }
    }

    /**
     * Resolves genuine Pakistan payout rails ONLY where explicitly supported by the platform.
     * Never assumes JazzCash or Easypaisa works on platforms that don't support them.
     */
    fun filterSupportedPakistanRails(platformPaymentMethods: List<String>): List<String> {
        val normalized = platformPaymentMethods.map { it.trim().uppercase() }.toSet()
        val supported = mutableListOf<String>()
        if ("JAZZCASH" in normalized) supported.add("JazzCash (direct where supported)")
        if ("EASYPAISA" in normalized) supported.add("Easypaisa (direct where supported)")
        if ("RAAST" in normalized || "PAKISTAN_BANK_IBAN" in normalized || "PAKISTAN_BANK" in normalized) {
            supported.add("Raast / Pakistani Bank IBAN (authorized partner/IBFT)")
        }
        if ("PAYONEER" in normalized) {
            supported.add("Payoneer (links to Pakistani Bank IBAN / JazzCash)")
        }
        if ("DIRECT_BANK_TRANSFER" in normalized || "WIRE" in normalized) {
            supported.add("Direct International Wire / Bank Transfer")
        }
        return if (supported.isEmpty()) listOf("NO_DIRECT_PAKISTAN_RAIL_VERIFIED") else supported
    }

    fun filterSupportedGlobalRails(platformPaymentMethods: List<String>, countryCode: String): List<String> {
        val normalized = platformPaymentMethods.map { it.trim().uppercase() }.toSet()
        val cc = countryCode.trim().uppercase()
        val supported = mutableListOf<String>()
        if ("PAYONEER" in normalized) supported.add("Payoneer Global")
        if ("DIRECT_BANK_TRANSFER" in normalized || "ACH" in normalized || "SEPA" in normalized || "BACS" in normalized) {
            supported.add("Direct Bank Transfer ($cc)")
        }
        if ("WISE" in normalized && cc !in setOf("AF", "BY", "KP")) {
            supported.add("Wise (where available)")
        }
        if ("STRIPE_CONNECT" in normalized && cc in setOf("US", "UK", "CA", "AU", "DE", "FR", "AE", "SG")) {
            supported.add("Stripe Connect (country eligible)")
        }
        if ("PAYPAL" in normalized && cc != "PK") {
            supported.add("PayPal (non-PK eligible regions)")
        }
        return if (supported.isEmpty()) listOf("VERIFY_OFFICIAL_PAYOUT_PARTNERS") else supported
    }

    /**
     * Probes the platform's official HTTPS endpoint (when network is available) and persists verified profile.
     */
    suspend fun verifyAndPersistPlatform(
        input: VerificationChecklistInput,
        performLiveHttpProbe: Boolean = true
    ): PlatformVerificationProfileEntity {
        val probe = if (performLiveHttpProbe && input.officialUrl.startsWith("https://")) {
            researchClient.verifyOfficialPlatformUrl(input.officialUrl)
        } else {
            null
        }
        val urlVerified = input.hasVerifiedOfficialUrl && (probe == null || probe.reachable || !input.officialUrl.startsWith("http"))
        val adjustedInput = input.copy(hasVerifiedOfficialUrl = urlVerified)
        val confidence = evaluateConfidenceLevel(adjustedInput)
        val pkRails = filterSupportedPakistanRails(input.actualPaymentMethods)
        val globalRails = filterSupportedGlobalRails(input.actualPaymentMethods, input.selectedCountryCode)

        val profile = PlatformVerificationProfileEntity(
            platformId = input.platformId,
            platformName = input.platformName,
            officialUrl = input.officialUrl,
            isGenuine = input.isGenuineEntity && !input.upfrontFeeRequired,
            acceptsSelectedCountry = input.acceptsSelectedCountry,
            registrationOpen = input.registrationOpen,
            availableWork = input.availableWork,
            requiredSkills = input.requiredSkills,
            actualPaymentMethodsCsv = input.actualPaymentMethods.joinToString(","),
            minPayoutUsd = input.minPayoutUsd,
            feesDescription = input.feesDescription,
            paymentSchedule = input.paymentSchedule,
            countryRestrictions = input.countryRestrictions,
            requiresIdVerification = input.requiresIdVerification,
            permitsAiAssistedWork = input.permitsAiAssistedWork,
            permitsAutomation = input.permitsAutomation,
            termsAndConditionsSummary = input.termsSummary,
            supportedCountriesCsv = input.supportedCountries.joinToString(","),
            supportedCurrenciesCsv = input.supportedCurrencies.joinToString(","),
            pakistanPaymentRailsCsv = pkRails.joinToString(" | "),
            globalPaymentRailsCsv = globalRails.joinToString(" | "),
            localBankSupport = input.actualPaymentMethods.any {
                it.uppercase() in setOf("PAKISTAN_BANK_IBAN", "PAKISTAN_BANK", "DIRECT_BANK_TRANSFER", "RAAST")
            },
            taxDocumentation = input.taxDocumentation,
            confidenceLevel = confidence,
            verificationNotes = buildString {
                append("14-point check: confidence=$confidence.")
                if (probe != null) append(" HTTPS probe: ${probe.details}.")
                if (input.upfrontFeeRequired) append(" REJECTED: upfront payment demanded.")
            },
            lastVerifiedAt = System.currentTimeMillis()
        )
        dao.upsertPlatformVerification(profile)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_scam_investigator",
                action = "PLATFORM_14PT_VERIFICATION",
                target = profile.platformName,
                policyResult = if (confidence == CONF_REJECTED || confidence == CONF_SUSPICIOUS) "BLOCKED" else "ALLOWED",
                details = "Confidence=$confidence, accepts=${input.selectedCountryCode}:${input.acceptsSelectedCountry}, rails=${pkRails.joinToString()}."
            )
        )
        return profile
    }
}
