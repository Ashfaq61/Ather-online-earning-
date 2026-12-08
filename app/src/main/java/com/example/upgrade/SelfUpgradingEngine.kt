package com.example.upgrade

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.ceo.CeoLanguageFormatter
import com.example.continuity.BackupRecoveryManager
import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.BackupRecordEntity
import com.example.data.preferences.CeoLanguage
import com.example.github.GitHubAutonomousClient
import com.example.github.GitHubCallStatus
import com.example.github.GitHubReleaseInfo
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class InstalledApkInfo(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val sha1: String,
    val sha256: String,
    val isDebuggable: Boolean,
    val matchesLockedReleaseIdentity: Boolean
) {
    val sha1Normalized: String
        get() = SigningFingerprintVerifier.normalizeFingerprint(sha1)
    val sha256Normalized: String
        get() = SigningFingerprintVerifier.normalizeFingerprint(sha256)
}

data class UpdateCompatibilityReport(
    val compatibleWithoutUninstall: Boolean,
    val failureCauses: List<String>,
    val localizedReport: String,
    val epistemicTag: String // VERIFIED_FACT, UNKNOWN
)

data class RemoteUpdateCheckResult(
    val updateAvailable: Boolean,
    val release: GitHubReleaseInfo?,
    val installed: InstalledApkInfo,
    val localizedSummary: String
)

/**
 * Self-Upgrading Engine with Permanent Signing Key Lock & No-Uninstall Diagnostics:
 * - Preserves applicationId = "com.aistudio.aetherai.qxrmvk" and locked SHA-1 / SHA-256
 * - Inspects actual installed PackageInfo certificates & versionCode via PackageManager
 * - Diagnoses exact causes of INSTALL_FAILED_UPDATE_INCOMPATIBLE before installing
 * - Delegates pre-update backups to real encrypted BackupRecoveryManager (no fake checksums)
 */
object SelfUpgradingEngine {

    const val EXPECTED_APPLICATION_ID = "com.aistudio.aetherai.qxrmvk"
    const val EXPECTED_SIGNING_SHA1 = "27:AF:74:06:C4:4C:A5:22:A7:C1:FB:7C:C2:DD:B7:CD:B0:93:2F:50"
    const val EXPECTED_SIGNING_SHA256 = "CC:BE:2B:FA:33:4C:48:F0:EC:64:C0:11:0C:96:3E:A7:3A:73:D4:79:DA:10:24:32:DC:F4:A5:60:93:E2:B4:63"
    const val KEYSTORE_ALIAS = "managed securely by CI"

    fun verifySigningIdentity(sha1: String, sha256: String): Boolean {
        val sha1Match = sha1.trim().equals(EXPECTED_SIGNING_SHA1, ignoreCase = true)
        val sha256Match = sha256.trim().equals(EXPECTED_SIGNING_SHA256, ignoreCase = true)
        return sha1Match && sha256Match
    }

    @Suppress("DEPRECATION")
    fun inspectInstalledApk(context: Context): InstalledApkInfo {
        val pm = context.packageManager
        val pkgName = context.packageName
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

        return runCatching {
            val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkgName, flags)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            val versionName = info.versionName ?: "1.0"
            val isDebug = ((info.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE) != 0

            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = info.signingInfo
                val signers = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory?.takeIf { it.isNotEmpty() }
                        ?: signingInfo?.apkContentsSigners
                }
                signers?.firstOrNull()?.toByteArray()
            } else {
                info.signatures?.firstOrNull()?.toByteArray()
            }

            val sha1 = certBytes?.let { formatDigest("SHA-1", it) } ?: "UNKNOWN"
            val sha256 = certBytes?.let { formatDigest("SHA-256", it) } ?: "UNKNOWN"

            InstalledApkInfo(
                packageName = pkgName,
                versionCode = versionCode,
                versionName = versionName,
                sha1 = sha1,
                sha256 = sha256,
                isDebuggable = isDebug,
                matchesLockedReleaseIdentity = verifySigningIdentity(sha1, sha256)
            )
        }.getOrElse {
            InstalledApkInfo(
                packageName = pkgName,
                versionCode = 0L,
                versionName = "UNKNOWN",
                sha1 = "UNKNOWN",
                sha256 = "UNKNOWN",
                isDebuggable = false,
                matchesLockedReleaseIdentity = false
            )
        }
    }

    fun diagnoseNoUninstallCompatibility(
        installed: InstalledApkInfo,
        candidatePackageId: String = EXPECTED_APPLICATION_ID,
        candidateSha1: String,
        candidateSha256: String,
        candidateVersionCode: Long,
        candidateIsDebug: Boolean,
        language: CeoLanguage = CeoLanguage.URDU
    ): UpdateCompatibilityReport {
        val causes = mutableListOf<String>()

        if (installed.packageName != candidatePackageId) {
            causes.add("Application ID mismatch: installed '${installed.packageName}' vs candidate '$candidatePackageId'.")
        }
        if (installed.sha1 == "UNKNOWN" || candidateSha1.isBlank() || candidateSha1 == "UNKNOWN") {
            causes.add("Signing certificate digest unavailable to verify safely.")
        } else {
            if (!installed.sha1.equals(candidateSha1, ignoreCase = true)) {
                causes.add("Signing SHA-1 mismatch (INSTALL_FAILED_UPDATE_INCOMPATIBLE): installed '${installed.sha1}' vs candidate '$candidateSha1'.")
            }
            if (candidateSha256.isNotBlank() && installed.sha256 != "UNKNOWN" &&
                !installed.sha256.equals(candidateSha256, ignoreCase = true)
            ) {
                causes.add("Signing SHA-256 mismatch: installed '${installed.sha256}' vs candidate '$candidateSha256'.")
            }
        }
        if (installed.isDebuggable != candidateIsDebug) {
            causes.add("Build variant mismatch (debug vs release): installing a Release APK over a Debug APK (or vice-versa) with different keys triggers INSTALL_FAILED_UPDATE_INCOMPATIBLE.")
        }
        if (installed.versionCode > 0L && candidateVersionCode < installed.versionCode) {
            causes.add("Version downgrade blocked (INSTALL_FAILED_VERSION_DOWNGRADE): candidate versionCode ($candidateVersionCode) < installed (${installed.versionCode}).")
        }

        val compatible = causes.isEmpty()
        val epistemic = if (installed.sha1 == "UNKNOWN" || candidateSha1 == "UNKNOWN") "UNKNOWN" else "VERIFIED_FACT"
        val summaryReason = if (compatible) {
            "SHA-1 ${installed.sha1.take(17)}... | vCode ${installed.versionCode} -> $candidateVersionCode"
        } else {
            causes.joinToString(" ")
        }

        return UpdateCompatibilityReport(
            compatibleWithoutUninstall = compatible,
            failureCauses = causes,
            localizedReport = CeoLanguageFormatter.formatCompatibilityReport(language, compatible, summaryReason),
            epistemicTag = epistemic
        )
    }

    suspend fun createPreUpdateBackup(
        backupManager: BackupRecoveryManager,
        dao: AetherDao
    ): BackupRecordEntity? {
        val res = backupManager.createEncryptedBackup(verifyAfterWrite = true)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Self-Upgrading Engine",
                action = "PRE_UPDATE_BACKUP_CREATED",
                target = res.record?.id ?: "none",
                policyResult = if (res.success) "VERIFIED_BACKUP" else "FAILED",
                details = res.message
            )
        )
        return res.record
    }

    suspend fun createPreUpdateBackup(context: Context, dao: AetherDao): BackupRecordEntity {
        val manager = BackupRecoveryManager(
            dao = dao,
            backupDir = File(context.filesDir, "aether_backups"),
            cipher = KeystoreVault(context)
        )
        return createPreUpdateBackup(manager, dao)
            ?: BackupRecordEntity(
                id = "bkp_failed_${UUID.randomUUID().toString().take(6)}",
                fileName = "backup_failed",
                sha256Checksum = "FAILED",
                recordCount = 0,
                encrypted = false,
                verifiedRestore = false
            )
    }

    suspend fun checkRemoteUpdate(
        context: Context,
        githubClient: GitHubAutonomousClient,
        ownerRepo: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): RemoteUpdateCheckResult {
        val installed = inspectInstalledApk(context)
        val release = githubClient.fetchLatestRelease(ownerRepo)
        if (release.status != GitHubCallStatus.OK) {
            val msg = when (language) {
                CeoLanguage.URDU -> "GitHub Releases چیک: ${release.message}۔ موجودہ ورژن ${installed.versionName} (code ${installed.versionCode})، SHA-1 مطابقت=${installed.matchesLockedReleaseIdentity}۔"
                CeoLanguage.ROMAN_URDU -> "GitHub Releases check: ${release.message}. Installed v${installed.versionName} (code ${installed.versionCode}), SHA-1 lock=${installed.matchesLockedReleaseIdentity}."
                CeoLanguage.ENGLISH -> "GitHub Releases check: ${release.message}. Installed v${installed.versionName} (code ${installed.versionCode}), locked release key=${installed.matchesLockedReleaseIdentity}."
            }
            return RemoteUpdateCheckResult(
                updateAvailable = false,
                release = release,
                installed = installed,
                localizedSummary = msg
            )
        }

        val tagClean = release.tagName.trimStart('v', 'V')
        val isNewer = tagClean.isNotBlank() && tagClean != installed.versionName
        val msg = when (language) {
            CeoLanguage.URDU -> if (isNewer) {
                "نیا ورژن دستیاب ہے: ${release.tagName} (${release.apkAssetName.ifBlank { "APK asset" }})۔ پہلے Pre-Update Backup لیں اور یقینی بنائیں کہ APK مستقل کلید (SHA-1: ${EXPECTED_SIGNING_SHA1.take(14)}...) سے signed ہے۔"
            } else {
                "آپ کے پاس تازہ ترین ورژن (${installed.versionName}) پہلے سے موجود ہے۔"
            }
            CeoLanguage.ROMAN_URDU -> if (isNewer) {
                "Nayi release mojood hai: ${release.tagName} (${release.apkAssetName.ifBlank { "APK" }}). Pehle Pre-Update Backup banayen aur permanent key signature check karein."
            } else {
                "Aap ke paas latest version (${installed.versionName}) already installed hai."
            }
            CeoLanguage.ENGLISH -> if (isNewer) {
                "Update available: ${release.tagName} (${release.apkAssetName.ifBlank { "release" }}). Create a Pre-Update Backup and verify permanent signing key before installing."
            } else {
                "Installed version ${installed.versionName} matches latest release ${release.tagName}."
            }
        }
        return RemoteUpdateCheckResult(
            updateAvailable = isNewer,
            release = release,
            installed = installed,
            localizedSummary = msg
        )
    }

    suspend fun fetchAndVerifyReleaseInfo(
        context: Context,
        dao: AetherDao,
        githubClient: GitHubAutonomousClient,
        ownerRepo: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): RuntimeReleaseComparisonResult? {
        return fetchAndVerifyReleaseInfoDetailed(context, dao, githubClient, ownerRepo, language).first
    }

    suspend fun fetchAndVerifyReleaseInfoDetailed(
        context: Context,
        dao: AetherDao,
        githubClient: GitHubAutonomousClient,
        ownerRepo: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): Pair<RuntimeReleaseComparisonResult?, String> {
        val installed = inspectInstalledApk(context)
        SigningFingerprintVerifier.verifyAndRecordTrustedIdentity(
            dao = dao,
            applicationId = installed.packageName,
            sha1Raw = installed.sha1,
            sha256Raw = installed.sha256,
            language = language
        )
        val fetched = githubClient.fetchLatestVerifiedReleaseInfo(ownerRepo)
        val meta = fetched.metadata ?: return null to fetched.message
        val result = SigningFingerprintVerifier.compareReleaseInfoWithRuntime(
            dao = dao,
            installed = installed,
            releaseInfo = meta,
            language = language
        )
        return result to result.localizedWarning
    }

    fun getUpdateStatusReport(language: CeoLanguage = CeoLanguage.URDU): String = when (language) {
        CeoLanguage.URDU -> "Self-Upgrading Engine فعال ہے۔ Package ID: $EXPECTED_APPLICATION_ID | Keystore alias: $KEYSTORE_ALIAS | SHA-1 اور SHA-256 لاک ہیں۔"
        CeoLanguage.ROMAN_URDU -> "Self-Upgrading Engine active. Package ID: $EXPECTED_APPLICATION_ID. Keystore alias: $KEYSTORE_ALIAS. SHA-1 aur SHA-256 locked hain."
        CeoLanguage.ENGLISH -> "Self-Upgrading Engine active. Package ID: $EXPECTED_APPLICATION_ID. Permanent Keystore Alias: $KEYSTORE_ALIAS. SHA-1 and SHA-256 identities locked."
    }

    private fun formatDigest(algorithm: String, bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
