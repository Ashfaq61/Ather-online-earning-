package com.example.upgrade

import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.HealingIncidentEntity
import com.example.data.local.ReleaseHistoryEntity
import com.example.data.local.TrustedSigningIdentityEntity
import com.example.data.preferences.CeoLanguage
import org.json.JSONObject
import java.util.UUID

data class ReleaseInfoMetadata(
    val applicationId: String,
    val versionName: String,
    val versionCode: Long,
    val commitSha: String,
    val sha1Normalized: String,
    val sha256Normalized: String,
    val sha1Colon: String,
    val sha256Colon: String,
    val buildResult: String,
    val verified: Boolean,
    val workflowName: String,
    val runId: Long,
    val generatedAt: String,
    val artifactLink: String = "",
    val rawJson: String = ""
)

data class CiArtifactVerificationResult(
    val passed: Boolean,
    val failureReason: String,
    val expectedSha1Normalized: String,
    val expectedSha256Normalized: String,
    val actualSha1Normalized: String,
    val actualSha256Normalized: String,
    val gradleApplicationId: String,
    val apkApplicationId: String
)

enum class FingerprintComparisonStatus {
    MATCH,
    MISMATCH,
    UNAVAILABLE
}

data class RuntimeReleaseComparisonResult(
    val status: FingerprintComparisonStatus,
    val runtimeSha1Normalized: String,
    val runtimeSha256Normalized: String,
    val releaseSha1Normalized: String,
    val releaseSha256Normalized: String,
    val trustedChangeDetected: Boolean,
    val releaseBlocked: Boolean,
    val localizedWarning: String,
    val recordedRelease: ReleaseHistoryEntity? = null
)

object SigningFingerprintVerifier {

    fun normalizeFingerprint(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val clean = raw.trim()
            .replace(":", "")
            .replace(" ", "")
            .replace("-", "")
            .uppercase()
        return if (clean.matches(Regex("^[0-9A-F]{40}$|^[0-9A-F]{64}$"))) clean else ""
    }

    fun formatFingerprintWithColons(raw: String?): String {
        val norm = normalizeFingerprint(raw)
        if (norm.isEmpty()) return raw?.trim().orEmpty()
        return norm.chunked(2).joinToString(":")
    }

    fun parseReleaseInfoJson(jsonString: String, artifactLink: String = ""): ReleaseInfoMetadata? {
        return runCatching {
            val obj = JSONObject(jsonString)
            val sha1Raw = obj.optString("sha1", obj.optString("sha1Colon", ""))
            val sha256Raw = obj.optString("sha256", obj.optString("sha256Colon", ""))
            val sha1Norm = normalizeFingerprint(sha1Raw)
            val sha256Norm = normalizeFingerprint(sha256Raw)
            val applicationId = obj.optString("applicationId", "").trim()
            val versionName = obj.optString("versionName", "").trim()
            val versionCode = obj.optLong("versionCode", 0L)
            val commitSha = obj.optString("commitSha", "").trim()
            val buildResult = obj.optString("buildResult", "").trim()
            val verified = obj.optBoolean("verified", false)
            val permanentIdentity = obj.optBoolean("isPermanentReleaseIdentity", false)

            // Fail closed: a debug artifact or incomplete/legacy metadata must never qualify
            // as an installable release, even if it happens to use the same certificate.
            if (sha1Norm.isEmpty() || sha256Norm.isEmpty() ||
                applicationId.isEmpty() || versionName.isEmpty() || versionCode <= 0L ||
                commitSha.isEmpty() || buildResult != "VERIFIED_SUCCESS" ||
                !verified || !permanentIdentity
            ) return null

            ReleaseInfoMetadata(
                applicationId = applicationId,
                versionName = versionName,
                versionCode = versionCode,
                commitSha = commitSha,
                sha1Normalized = sha1Norm,
                sha256Normalized = sha256Norm,
                sha1Colon = formatFingerprintWithColons(sha1Norm),
                sha256Colon = formatFingerprintWithColons(sha256Norm),
                buildResult = buildResult,
                verified = verified,
                workflowName = obj.optString("workflowName", ""),
                runId = obj.optLong("runId", 0L),
                generatedAt = obj.optString("generatedAt", ""),
                artifactLink = artifactLink,
                rawJson = jsonString
            )
        }.getOrNull()
    }

    fun verifyCiBuildArtifacts(
        keystorePresent: Boolean,
        signingEnvComplete: Boolean,
        expectedKeystoreSha1: String,
        expectedKeystoreSha256: String,
        apkSha1: String,
        apkSha256: String,
        gradleApplicationId: String,
        apkApplicationId: String
    ): CiArtifactVerificationResult {
        val expSha1 = normalizeFingerprint(expectedKeystoreSha1)
        val expSha256 = normalizeFingerprint(expectedKeystoreSha256)
        val actSha1 = normalizeFingerprint(apkSha1)
        val actSha256 = normalizeFingerprint(apkSha256)
        val gradleApp = gradleApplicationId.trim()
        val apkApp = apkApplicationId.trim()

        val failure = when {
            !keystorePresent -> "Missing restored keystore (app/aether.keystore)."
            !signingEnvComplete -> "Missing CI signing environment variables (KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD)."
            expSha1.isEmpty() || expSha256.isEmpty() -> "Expected keystore SHA-1/SHA-256 could not be extracted."
            actSha1.isEmpty() || actSha256.isEmpty() -> "APK is unsigned or SHA-1/SHA-256 fingerprint invalid."
            actSha1 != expSha1 -> "APK SHA-1 mismatch: expected $expSha1 vs APK $actSha1."
            actSha256 != expSha256 -> "APK SHA-256 mismatch: expected $expSha256 vs APK $actSha256."
            gradleApp.isEmpty() || apkApp.isEmpty() -> "Missing applicationId in build.gradle.kts or APK badging."
            gradleApp != apkApp -> "Application ID mismatch: Gradle '$gradleApp' vs APK '$apkApp'."
            else -> ""
        }

        return CiArtifactVerificationResult(
            passed = failure.isEmpty(),
            failureReason = failure,
            expectedSha1Normalized = expSha1,
            expectedSha256Normalized = expSha256,
            actualSha1Normalized = actSha1,
            actualSha256Normalized = actSha256,
            gradleApplicationId = gradleApp,
            apkApplicationId = apkApp
        )
    }

    /**
     * Remembers the first verified fingerprint as the trusted identity in Room.
     * If a later build/check shows a different fingerprint, raises a CRITICAL security incident,
     * creates a Type-C approval gate, logs to audit_logs, and blocks release actions until approved.
     */
    suspend fun verifyAndRecordTrustedIdentity(
        dao: AetherDao,
        applicationId: String,
        sha1Raw: String,
        sha256Raw: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): TrustedSigningIdentityEntity? {
        val sha1Norm = normalizeFingerprint(sha1Raw)
        val sha256Norm = normalizeFingerprint(sha256Raw)
        if (sha1Norm.isEmpty() || sha256Norm.isEmpty()) return null

        val now = System.currentTimeMillis()
        val existing = dao.getTrustedSigningIdentityOnce()
        if (existing == null) {
            val created = TrustedSigningIdentityEntity(
                id = "primary_app_signer",
                applicationId = applicationId,
                sha1Normalized = sha1Norm,
                sha256Normalized = sha256Norm,
                firstVerifiedAt = now,
                lastVerifiedAt = now,
                releaseBlocked = false,
                lastStatusMessage = "First verified signing fingerprint locked as trusted identity."
            )
            dao.upsertTrustedSigningIdentity(created)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actor = "SigningFingerprintVerifier",
                    action = "TRUSTED_SIGNING_IDENTITY_LOCKED",
                    target = applicationId,
                    policyResult = "ALLOWED",
                    policyTier = "B_CONTROLLED",
                    details = "Locked trusted SHA-1=${sha1Norm.take(12)}... SHA-256=${sha256Norm.take(12)}..."
                )
            )
            return created
        }

        val matchesTrusted = existing.sha1Normalized == sha1Norm && existing.sha256Normalized == sha256Norm
        if (matchesTrusted) {
            val updated = existing.copy(
                lastVerifiedAt = now,
                lastStatusMessage = "Signing fingerprint matches trusted identity."
            )
            dao.upsertTrustedSigningIdentity(updated)
            return updated
        }

        val localizedAlert = when (language) {
            CeoLanguage.URDU -> "انتباہ! ایپ کی signing کلید (SHA-1/SHA-256) تبدیل ہو گئی ہے۔ تمام release actions آپ کی منظوری تک بلاک کر دیے گئے ہیں۔"
            CeoLanguage.ROMAN_URDU -> "Security Alert! App ki signing fingerprint badal gayi hai. Release actions human approval tak block kar diye gaye hain."
            CeoLanguage.ENGLISH -> "SECURITY ALERT: Installed/candidate signing fingerprint changed from trusted identity. Release actions blocked pending human approval."
        }

        val flagged = existing.copy(
            lastVerifiedAt = now,
            releaseBlocked = true,
            pendingCandidateSha1 = sha1Norm,
            pendingCandidateSha256 = sha256Norm,
            lastStatusMessage = localizedAlert
        )
        dao.upsertTrustedSigningIdentity(flagged)
        dao.upsertHealingIncident(
            HealingIncidentEntity(
                id = "inc_fp_${sha1Norm.take(10)}",
                component = "SigningIdentityGuard",
                category = "SECURITY_SIGNING_MISMATCH",
                severity = "CRITICAL",
                errorMessage = "Trusted SHA-1 (${existing.sha1Normalized.take(12)}...) changed to ${sha1Norm.take(12)}...",
                diagnosticDetails = "Trusted SHA-256=${existing.sha256Normalized} vs Observed SHA-256=$sha256Norm",
                status = "DETECTED",
                recoveryAction = "Release actions blocked pending human review in Security Center",
                healthCheckVerified = false,
                localizedReport = localizedAlert
            )
        )
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = "apr_trusted_fp_${sha1Norm.take(8)}",
                actionType = "SENSITIVE_ACCOUNT_CHANGE",
                title = "Approve Changed Signing Fingerprint?",
                summary = localizedAlert,
                requestedByAgent = "SigningIdentityGuard",
                payloadPreview = "Trusted SHA1=${formatFingerprintWithColons(existing.sha1Normalized)} | New SHA1=${formatFingerprintWithColons(sha1Norm)}",
                status = "PENDING"
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "SigningIdentityGuard",
                action = "TRUSTED_FINGERPRINT_MISMATCH",
                target = applicationId,
                policyResult = "BLOCKED",
                policyTier = "C_FINANCIAL_IRREVERSIBLE",
                details = "Release actions blocked: SHA-1/SHA-256 changed without prior approval."
            )
        )
        return flagged
    }

    suspend fun approveChangedTrustedFingerprint(dao: AetherDao, newSha1Raw: String, newSha256Raw: String): TrustedSigningIdentityEntity? {
        val sha1Norm = normalizeFingerprint(newSha1Raw)
        val sha256Norm = normalizeFingerprint(newSha256Raw)
        val existing = dao.getTrustedSigningIdentityOnce() ?: return null
        if (sha1Norm.isEmpty() || sha256Norm.isEmpty()) return existing
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            sha1Normalized = sha1Norm,
            sha256Normalized = sha256Norm,
            lastVerifiedAt = now,
            releaseBlocked = false,
            pendingCandidateSha1 = "",
            pendingCandidateSha256 = "",
            lastStatusMessage = "Human operator explicitly approved updated trusted signing fingerprint."
        )
        dao.upsertTrustedSigningIdentity(updated)
        dao.getApprovalsOnce()
            .filter { it.id.startsWith("apr_trusted_fp_") && it.status == "PENDING" }
            .forEach { req ->
                dao.upsertApproval(req.copy(status = "APPROVED", resolvedAt = now))
            }
        dao.getHealingIncidentsOnce()
            .filter { it.id.startsWith("inc_fp_") && it.status != "RESOLVED" }
            .forEach { inc ->
                dao.upsertHealingIncident(
                    inc.copy(
                        status = "RESOLVED",
                        healthCheckVerified = true,
                        recoveryAction = "Human operator approved updated signing fingerprint.",
                        resolvedAt = now
                    )
                )
            }
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Human Operator",
                action = "TRUSTED_FINGERPRINT_ROTATION_APPROVED",
                target = existing.applicationId,
                policyResult = "ALLOWED",
                policyTier = "C_FINANCIAL_IRREVERSIBLE",
                details = "Approved new trusted SHA-1=${sha1Norm.take(12)}..."
            )
        )
        return updated
    }

    suspend fun compareReleaseInfoWithRuntime(
        dao: AetherDao,
        installed: InstalledApkInfo,
        releaseInfo: ReleaseInfoMetadata,
        language: CeoLanguage = CeoLanguage.URDU
    ): RuntimeReleaseComparisonResult {
        val runtimeSha1Norm = normalizeFingerprint(installed.sha1)
        val runtimeSha256Norm = normalizeFingerprint(installed.sha256)
        val relSha1Norm = releaseInfo.sha1Normalized
        val relSha256Norm = releaseInfo.sha256Normalized

        val runtimeTrusted = verifyAndRecordTrustedIdentity(
            dao = dao,
            applicationId = installed.packageName,
            sha1Raw = runtimeSha1Norm,
            sha256Raw = runtimeSha256Norm,
            language = language
        )
        val candidateCheck = verifyAndRecordTrustedIdentity(
            dao = dao,
            applicationId = releaseInfo.applicationId.ifBlank { installed.packageName },
            sha1Raw = relSha1Norm,
            sha256Raw = relSha256Norm,
            language = language
        )

        val status = when {
            runtimeSha1Norm.isEmpty() || runtimeSha256Norm.isEmpty() -> FingerprintComparisonStatus.UNAVAILABLE
            runtimeSha1Norm == relSha1Norm && runtimeSha256Norm == relSha256Norm &&
                (releaseInfo.applicationId.isBlank() || releaseInfo.applicationId == installed.packageName) ->
                FingerprintComparisonStatus.MATCH
            else -> FingerprintComparisonStatus.MISMATCH
        }

        val urduMismatchWarning = "انتباہ MISMATCH! انسٹال شدہ ایپ کی signing کلید اور تازہ ترین Actions APK کی کلید مختلف ہے — uninstall کے بغیر اپڈیٹ ناکام ہو گا اور release actions بلاک کر دیے گئے ہیں۔"
        val localizedWarning = when (status) {
            FingerprintComparisonStatus.MATCH -> when (language) {
                CeoLanguage.URDU -> "MATCH: انسٹال شدہ ایپ اور تازہ ترین Actions release کی signing کلید (SHA-1 اور SHA-256) بالکل مطابق ہیں۔"
                CeoLanguage.ROMAN_URDU -> "MATCH: Installed app aur latest Actions release ki SHA-1 / SHA-256 bilkul match karti hai."
                CeoLanguage.ENGLISH -> "MATCH: Installed runtime signing fingerprint matches latest verified GitHub Actions release-info.json."
            }
            FingerprintComparisonStatus.MISMATCH -> when (language) {
                CeoLanguage.URDU -> urduMismatchWarning
                CeoLanguage.ROMAN_URDU -> "Warning MISMATCH! Installed app aur latest Actions build ki SHA-1/SHA-256 mukhtalif hai — release actions block hain.\n$urduMismatchWarning"
                CeoLanguage.ENGLISH -> "MISMATCH WARNING: Runtime APK fingerprint differs from latest Actions release-info.json! Release actions blocked.\n$urduMismatchWarning"
            }
            FingerprintComparisonStatus.UNAVAILABLE -> when (language) {
                CeoLanguage.URDU -> "موجودہ ڈیوائس پر runtime signing certificate دستیاب نہیں ہو سکا۔"
                CeoLanguage.ROMAN_URDU -> "Runtime signing certificate is waqt read nahi ho saka."
                CeoLanguage.ENGLISH -> "Runtime signing certificate unavailable on current environment."
            }
        }

        val releaseRecord = ReleaseHistoryEntity(
            id = "rel_${releaseInfo.runId}_${releaseInfo.commitSha.take(10)}",
            runId = releaseInfo.runId,
            versionName = releaseInfo.versionName,
            versionCode = releaseInfo.versionCode,
            releaseDateMs = System.currentTimeMillis(),
            releaseDateIso = releaseInfo.generatedAt,
            commitSha = releaseInfo.commitSha,
            applicationId = releaseInfo.applicationId,
            sha1 = releaseInfo.sha1Colon,
            sha256 = releaseInfo.sha256Colon,
            buildResult = if (status == FingerprintComparisonStatus.MISMATCH) "MISMATCH_BLOCKED" else releaseInfo.buildResult,
            artifactLink = releaseInfo.artifactLink,
            fingerprintMatchesRuntime = status == FingerprintComparisonStatus.MATCH,
            sourceJson = releaseInfo.rawJson
        )
        dao.upsertReleaseHistory(releaseRecord)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "SigningFingerprintVerifier",
                action = "RELEASE_INFO_VERIFIED",
                target = "v${releaseInfo.versionName} (${releaseInfo.versionCode})",
                policyResult = if (status == FingerprintComparisonStatus.MISMATCH) "BLOCKED" else "ALLOWED",
                policyTier = "B_CONTROLLED",
                details = "Comparison status=${status.name} | runId=${releaseInfo.runId} | commit=${releaseInfo.commitSha.take(8)}"
            )
        )

        val blocked = candidateCheck?.releaseBlocked == true || runtimeTrusted?.releaseBlocked == true || status == FingerprintComparisonStatus.MISMATCH
        return RuntimeReleaseComparisonResult(
            status = status,
            runtimeSha1Normalized = runtimeSha1Norm,
            runtimeSha256Normalized = runtimeSha256Norm,
            releaseSha1Normalized = relSha1Norm,
            releaseSha256Normalized = relSha256Norm,
            trustedChangeDetected = candidateCheck?.releaseBlocked == true,
            releaseBlocked = blocked,
            localizedWarning = localizedWarning,
            recordedRelease = releaseRecord
        )
    }
}
