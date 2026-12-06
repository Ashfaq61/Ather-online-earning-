package com.example.ceo

import com.example.data.preferences.CeoLanguage

/**
 * Enforces AETHER AI CEO communication language rules:
 * - Urdu (اردو) by default for reports, summaries, explanations, and error notices.
 * - Switches automatically to Roman Urdu when the user writes in Roman Urdu.
 * - Preserves English technical terms, API names, platform names, and code identifiers.
 * - Supports explicit user override (URDU, ROMAN_URDU, ENGLISH).
 */
object CeoLanguageFormatter {

    private val urduScriptRegex = Regex("[\\u0600-\\u06FF]")

    private val romanUrduTokens = setOf(
        "kya", "hai", "hain", "karo", "karna", "karein", "batao", "bataiye", "kaise",
        "aap", "mujhe", "mera", "meri", "mere", "hum", "tum", "paise", "kamai",
        "samjhao", "samjhayen", "theek", "nahi", "nhi", "acha", "achha", "chahiye",
        "kyun", "kyu", "mein", "aur", "ke", "ka", "ki", "ko", "se", "par", "pe",
        "ho", "hoga", "hogi", "honge", "raha", "rahi", "rahe", "abhi", "yahan",
        "wahan", "sab", "kitna", "kitni", "kitne", "banao", "chalao", "dekho",
        "madad", "masla", "khata", "hisab", "kaam", "waqt", "zubaan", "jawab"
    )

    fun detectInputLanguage(userInput: String, preferred: CeoLanguage): CeoLanguage {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty()) return preferred
        if (urduScriptRegex.containsMatchIn(trimmed)) {
            return CeoLanguage.URDU
        }
        val words = trimmed.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val romanHits = words.count { it in romanUrduTokens }
        if (romanHits >= 2 || (words.size <= 4 && romanHits >= 1)) {
            return CeoLanguage.ROMAN_URDU
        }
        return preferred
    }

    fun containsUrduScript(text: String): Boolean = urduScriptRegex.containsMatchIn(text)

    fun buildSystemLanguageInstruction(language: CeoLanguage): String = when (language) {
        CeoLanguage.URDU ->
            "CRITICAL LANGUAGE RULE: Respond in natural, clear Urdu (اردو script) by default. " +
                "Keep technical terms, numbers, API names, code identifiers, and platform names (e.g., Upwork, Fiverr, Payoneer, GitHub, APK, SHA-1, Android Keystore) in English. " +
                "Do NOT use markdown tables or HTML tags in replies. Never use Hindi Devanagari script. Never fabricate earnings, builds, or external actions."
        CeoLanguage.ROMAN_URDU ->
            "CRITICAL LANGUAGE RULE: Respond in natural, clear Roman Urdu (Urdu written in English alphabets). " +
                "Keep technical terms, numbers, API names, code identifiers, and platform names in English. " +
                "Do NOT use markdown tables or HTML tags in replies. Never use Hindi Devanagari script. Never fabricate earnings, builds, or external actions."
        CeoLanguage.ENGLISH ->
            "Respond in clear, concise English with exact epistemic labels (VERIFIED_FACT, ESTIMATE, PREDICTION, UNKNOWN). Do NOT use markdown tables or HTML tags in replies. Never fabricate earnings, builds, or external actions."
    }

    fun formatConsultationBanner(
        language: CeoLanguage,
        tasksCreated: Int,
        dispatched: Int,
        maxConcurrency: Int
    ): String = when (language) {
        CeoLanguage.URDU -> "مشاورت مکمل: $tasksCreated ٹاسک بنائے گئے، $dispatched شروع کیے گئے (حد: $maxConcurrency بیک وقت)۔"
        CeoLanguage.ROMAN_URDU -> "Consultation mukammal: $tasksCreated tasks banaye gaye, $dispatched dispatch hue (max $maxConcurrency concurrent)."
        CeoLanguage.ENGLISH -> "Consultation finished: $tasksCreated tasks created, $dispatched dispatched (max $maxConcurrency concurrent)."
    }

    fun formatHealingReport(
        language: CeoLanguage,
        component: String,
        errorMessage: String,
        recovered: Boolean,
        attempts: Int
    ): String = when (language) {
        CeoLanguage.URDU -> if (recovered) {
            "$component کی خرابی ($errorMessage) $attempts کوششوں کے بعد Self-Healing health check کے ذریعے تصدیق شدہ طور پر ٹھیک ہو گئی ہے۔"
        } else {
            "$component میں خرابی برقرار ہے ($errorMessage)؛ $attempts کوششیں ناکام رہیں، انسانی جائزہ درکار ہے۔"
        }
        CeoLanguage.ROMAN_URDU -> if (recovered) {
            "$component ka error ($errorMessage) $attempts retries aur verified health check ke baad resolve ho gaya hai."
        } else {
            "$component abhi recover nahi hua ($errorMessage); $attempts attempts ke baad human review zaroori hai."
        }
        CeoLanguage.ENGLISH -> if (recovered) {
            "$component recovered from '$errorMessage' after $attempts attempt(s) with verified health check."
        } else {
            "$component recovery failed for '$errorMessage' after $attempts attempt(s); escalated for operator review."
        }
    }

    fun formatCompatibilityReport(
        language: CeoLanguage,
        compatible: Boolean,
        reason: String
    ): String = when (language) {
        CeoLanguage.URDU -> if (compatible) {
            "اپ ڈیٹ محفوظ ہے: موجودہ APK اور نئی ریلیز کی SHA-1/SHA-256 signing key اور package ID مطابقت رکھتی ہے، ایپ uninstall کیے بغیر اپ ڈیٹ ہو سکتی ہے۔ ($reason)"
        } else {
            "خبردار — Uninstall کے بغیر اپ ڈیٹ ممکن نہیں: $reason"
        }
        CeoLanguage.ROMAN_URDU -> if (compatible) {
            "Update safe hai: installed APK aur nayi release ki SHA-1/SHA-256 signing key aur package ID match karti hain; bina uninstall kiye update ho sakti hai. ($reason)"
        } else {
            "Warning — Bina uninstall update fail hogi: $reason"
        }
        CeoLanguage.ENGLISH -> if (compatible) {
            "Update compatible without uninstall: package ID, signing SHA-1/SHA-256, and versionCode checks passed. ($reason)"
        } else {
            "Update incompatible without uninstall: $reason"
        }
    }

    fun formatPayoneerHonestyNote(language: CeoLanguage, hasManualAccount: Boolean): String = when (language) {
        CeoLanguage.URDU -> if (hasManualAccount) {
            "Payoneer اکاؤنٹ صرف مقامی محفوظ ریکارڈ (MANUAL_RECORD_ONLY) کے طور پر درج ہے۔ براہِ راست Payoneer API کنکشن فعال نہیں ہے، اس لیے خودکار بیلنس یا ٹرانسفر کا دعویٰ نہیں کیا جاتا۔"
        } else {
            "ابھی کوئی Payoneer اکاؤنٹ شامل نہیں کیا گیا۔ براہِ کرم Payment Accounts ٹیب میں اپنا Payoneer ای میل درج کریں۔"
        }
        CeoLanguage.ROMAN_URDU -> if (hasManualAccount) {
            "Payoneer account sirf local MANUAL_RECORD_ONLY ke tor par save hai. Live Payoneer API connected nahi hai, is liye auto-balance ya transfer ka jhoota dawa nahi kiya jata."
        } else {
            "Abhi koi Payoneer account save nahi hai. Payment Accounts tab mein apna Payoneer email add karein."
        }
        CeoLanguage.ENGLISH -> if (hasManualAccount) {
            "Payoneer is stored as MANUAL_RECORD_ONLY (AES-256 encrypted locally). Live Payoneer API/OAuth is not connected; balances and transfers require verified receipts."
        } else {
            "No Payoneer account configured yet. Add your Payoneer email in Payment Accounts."
        }
    }
}
