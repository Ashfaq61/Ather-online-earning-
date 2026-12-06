package com.example.moneymatrix.engine

import java.text.DecimalFormat

/**
 * 8. Global Country Engine:
 * Manages country eligibility, zero-VPN anti-spoofing policy,
 * and multi-currency conversions across USD, PKR, GBP, EUR, AED, and SAR.
 */
class GlobalCountryEngine {

    companion object {
        const val DEFAULT_USER_COUNTRY = "PK" // Pakistan primary market
        const val USD_TO_PKR_RATE = 278.50
        const val GBP_TO_USD_RATE = 1.275
        const val EUR_TO_USD_RATE = 1.085
        const val AED_TO_USD_RATE = 0.272
        const val SAR_TO_USD_RATE = 0.266
    }

    data class SupportedCountry(
        val code: String,
        val name: String,
        val primaryCurrency: String,
        val primaryPayoutWallets: List<String>
    )

    val supportedCountries = listOf(
        SupportedCountry("PK", "Pakistan", "PKR", listOf("JazzCash", "Easypaisa", "Pakistani Bank (Raast/IBAN)", "Payoneer")),
        SupportedCountry("US", "United States", "USD", listOf("PayPal", "Direct Deposit (ACH)", "Venmo", "Amazon Gift Cards")),
        SupportedCountry("UK", "United Kingdom", "GBP", listOf("PayPal", "BACS Bank Transfer", "Revolut", "Gift Cards")),
        SupportedCountry("CA", "Canada", "CAD", listOf("PayPal", "Interac e-Transfer", "Direct Bank Transfer")),
        SupportedCountry("AU", "Australia", "AUD", listOf("PayPal", "PayID", "Direct Bank Transfer")),
        SupportedCountry("DE", "Germany", "EUR", listOf("SEPA Bank Transfer", "PayPal", "Wise")),
        SupportedCountry("FR", "France", "EUR", listOf("SEPA Bank Transfer", "PayPal", "Wise")),
        SupportedCountry("AE", "United Arab Emirates", "AED", listOf("Direct Bank Transfer", "PayPal", "Payoneer")),
        SupportedCountry("SA", "Saudi Arabia", "SAR", listOf("STC Pay", "Bank Transfer (SAR)", "PayPal"))
    )

    /**
     * Converts any supported currency to USD.
     */
    fun convertToUsd(amount: Double, fromCurrency: String): Double {
        return when (fromCurrency.uppercase().trim()) {
            "USD" -> amount
            "PKR" -> amount / USD_TO_PKR_RATE
            "GBP" -> amount * GBP_TO_USD_RATE
            "EUR" -> amount * EUR_TO_USD_RATE
            "AED" -> amount * AED_TO_USD_RATE
            "SAR" -> amount * SAR_TO_USD_RATE
            "CAD" -> amount * 0.74
            "AUD" -> amount * 0.65
            else -> amount // Default 1:1 if unrecognized
        }
    }

    /**
     * Converts any supported currency to Pakistani Rupee (PKR).
     */
    fun convertToPkr(amount: Double, fromCurrency: String): Double {
        val inUsd = convertToUsd(amount, fromCurrency)
        return inUsd * USD_TO_PKR_RATE
    }

    /**
     * Checks if a platform is eligible in a specific country.
     * Respects honest location without VPN spoofing.
     */
    fun isEligibleInCountry(countryAvailabilityCsv: String, countryCode: String): Boolean {
        val targets = countryAvailabilityCsv.split(",").map { it.trim().uppercase() }
        val checkCode = countryCode.trim().uppercase()
        return targets.contains("GLOBAL") || targets.contains(checkCode)
    }

    /**
     * Verifies that the connection is honest and zero-VPN compliant.
     * Spoofing location via VPN causes immediate account bans and forfeiture on reward sites.
     */
    fun validateZeroVpnCompliance(isVpnOrProxyActive: Boolean): VpnComplianceResult {
        return if (isVpnOrProxyActive) {
            VpnComplianceResult(
                isCompliant = false,
                warningUrdu = "انتباہ: وی پی این (VPN) یا پراکسی کا استعمال ممنوع ہے! اس سے اکاؤنٹ بند اور کمائی ضائع ہو سکتی ہے۔",
                warningEnglish = "Warning: VPN/Proxy detected. Platforms will ban accounts and confiscate earnings for location spoofing."
            )
        } else {
            VpnComplianceResult(
                isCompliant = true,
                warningUrdu = "مقام کی تصدیق درست ہے (اصلی کنکشن)۔",
                warningEnglish = "Connection verified honest. Legitimate regional eligibility maintained."
            )
        }
    }

    /**
     * Formats currency amounts cleanly.
     */
    fun formatCurrency(amount: Double, currency: String): String {
        val df = DecimalFormat("#,##0.00")
        return when (currency.uppercase().trim()) {
            "PKR" -> "Rs. ${df.format(amount)}"
            "USD" -> "$${df.format(amount)}"
            "GBP" -> "£${df.format(amount)}"
            "EUR" -> "€${df.format(amount)}"
            "AED" -> "${df.format(amount)} AED"
            "SAR" -> "${df.format(amount)} SAR"
            else -> "${df.format(amount)} $currency"
        }
    }
}

data class VpnComplianceResult(
    val isCompliant: Boolean,
    val warningUrdu: String,
    val warningEnglish: String
)
