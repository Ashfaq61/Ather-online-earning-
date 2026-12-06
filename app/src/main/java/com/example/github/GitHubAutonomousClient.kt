package com.example.github

import android.util.Base64
import com.example.core.security.ApprovalCategory
import com.example.core.security.CompliancePolicyEngine
import com.example.core.security.PolicyVerdict
import com.example.core.security.PromptInjectionFirewall
import com.example.core.security.SecretStore
import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.GitHubCiRunEntity
import com.example.data.preferences.CeoLanguage
import com.example.upgrade.ReleaseInfoMetadata
import com.example.upgrade.SigningFingerprintVerifier
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

enum class GitHubCallStatus {
    OK,
    PAT_NOT_CONFIGURED,
    UNAUTHORIZED,
    NOT_FOUND,
    POLICY_BLOCKED,
    NETWORK_OR_API_ERROR
}

data class GitHubRepoInfo(
    val status: GitHubCallStatus,
    val fullName: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val openIssuesCount: Int,
    val htmlUrl: String,
    val message: String,
    val grantedPermissionsSummary: String = "",
    val oauthScopesHeader: String = ""
)

data class GitHubReleaseInfo(
    val status: GitHubCallStatus,
    val tagName: String,
    val releaseName: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val htmlUrl: String,
    val body: String,
    val publishedAt: String,
    val message: String
)

data class GitHubWorkflowResult(
    val status: GitHubCallStatus,
    val runs: List<GitHubCiRunEntity>,
    val message: String
)

data class GitHubDispatchResult(
    val status: GitHubCallStatus,
    val dispatched: Boolean,
    val message: String
)

data class GitHubFileContentResult(
    val status: GitHubCallStatus,
    val path: String,
    val sha: String,
    val decodedContent: String,
    val message: String
)

data class GitHubBranchResult(
    val status: GitHubCallStatus,
    val branchName: String,
    val sha: String,
    val message: String
)

data class GitHubCommitResult(
    val status: GitHubCallStatus,
    val path: String,
    val commitSha: String,
    val fileSha: String,
    val htmlUrl: String,
    val message: String
)

data class GitHubPullRequestResult(
    val status: GitHubCallStatus,
    val number: Int,
    val title: String,
    val htmlUrl: String,
    val headBranch: String,
    val baseBranch: String,
    val merged: Boolean = false,
    val message: String
)

data class GitHubPullListResult(
    val status: GitHubCallStatus,
    val pullRequests: List<GitHubPullRequestDto>,
    val message: String
)

data class GitHubRunFailureSummary(
    val status: GitHubCallStatus,
    val runId: Long,
    val failedJobs: List<String>,
    val annotationsSummary: List<String>,
    val logExcerpt: String,
    val localizedSummary: String
)

data class GitHubReleaseInfoFetchResult(
    val status: GitHubCallStatus,
    val metadata: ReleaseInfoMetadata?,
    val artifactUrl: String,
    val message: String
)

/**
 * Retrofit-backed GitHub REST v3 Client for Phase 2 Autonomous Dev & Release Operations:
 * - Reads fine-grained token from SecretStore ("github_pat"), never hardcodes or logs secrets
 * - Verifies token & granted permissions on save with localized Urdu/Roman/English errors
 * - Enforces branch+PR workflow: direct push/commit to main/master is BLOCKED in code;
 *   PR merge requires Type-B human approval and clears trusted-fingerprint release block checks
 * - Audits every GitHub action into append-only audit_logs
 */
class GitHubAutonomousClient(
    private val dao: AetherDao,
    private val vault: SecretStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val baseUrl: String = "https://api.github.com",
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private fun buildApi(): GitHubRestApi {
        val authedClient = httpClient.newBuilder()
            .addInterceptor { chain ->
                val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "AetherAI-CEO-Android")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                if (token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .build()

        val cleanBase = if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(cleanBase)
            .client(authedClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubRestApi::class.java)
    }

    private val api: GitHubRestApi by lazy { buildApi() }

    private fun parseOwnerRepo(ownerRepo: String): Pair<String, String>? {
        val clean = ownerRepo.trim().trim('/')
        val parts = clean.split('/')
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
        return parts[0] to parts[1]
    }

    private fun isProtectedMainBranch(branch: String): Boolean {
        val norm = branch.trim().lowercase()
        return norm == "main" || norm == "master" || norm == "refs/heads/main" || norm == "refs/heads/master"
    }

    fun normalizeCeoBranchName(rawTask: String): String {
        val stripped = rawTask.trim()
            .removePrefix("refs/heads/")
            .removePrefix("ceo/")
            .lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-')
            .take(36)
            .ifBlank { "update-${UUID.randomUUID().toString().take(6)}" }
        return "ceo/$stripped"
    }

    private suspend fun auditGitHubAction(
        actor: String,
        action: String,
        target: String,
        policyResult: String,
        policyTier: String,
        details: String
    ) {
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = actor,
                action = action,
                target = target,
                policyResult = policyResult,
                policyTier = policyTier,
                details = PromptInjectionFirewall.redactSecrets(details)
            )
        )
    }

    suspend fun verifyTokenAndPermissions(
        ownerRepo: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): GitHubRepoInfo = withContext(ioDispatcher) {
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        val parsed = parseOwnerRepo(ownerRepo)
        if (parsed == null) {
            val err = when (language) {
                CeoLanguage.URDU -> "غلط Repository فارمیٹ۔ برائے کرم owner/repo استعمال کریں (مثلاً Ashfaq61/Ather-online-earning-)۔"
                CeoLanguage.ROMAN_URDU -> "Galat Repository format. Owner/repo likhein (maslan Ashfaq61/Ather-online-earning-)."
                CeoLanguage.ENGLISH -> "Invalid repository format. Use owner/repo."
            }
            return@withContext GitHubRepoInfo(
                status = GitHubCallStatus.NOT_FOUND,
                fullName = ownerRepo,
                defaultBranch = "main",
                isPrivate = false,
                openIssuesCount = 0,
                htmlUrl = "",
                message = err
            )
        }
        if (token.isBlank()) {
            val err = when (language) {
                CeoLanguage.URDU -> "GitHub ٹوکن موجود نہیں ہے۔ برائے کرم fine-grained GitHub ٹوکن درج کر کے محفوظ کریں۔"
                CeoLanguage.ROMAN_URDU -> "GitHub token configure nahi hai. Fine-grained token darj karke save karein."
                CeoLanguage.ENGLISH -> "GitHub fine-grained token not configured."
            }
            auditGitHubAction("Settings", "GITHUB_TOKEN_VERIFY_FAILED", ownerRepo, "BLOCKED", "B_CONTROLLED", "Missing token")
            return@withContext GitHubRepoInfo(
                status = GitHubCallStatus.PAT_NOT_CONFIGURED,
                fullName = ownerRepo,
                defaultBranch = "main",
                isPrivate = false,
                openIssuesCount = 0,
                htmlUrl = "https://github.com/$ownerRepo",
                message = err
            )
        }

        val (owner, repo) = parsed
        runCatching {
            val resp = api.getRepo(owner, repo)
            val scopes = resp.headers()["X-OAuth-Scopes"].orEmpty().trim()
            val body = resp.body()
            when (resp.code()) {
                200 if body != null -> {
                    val perms = body.permissions
                    val permList = buildList {
                        if (perms?.pull == true) add("pull")
                        if (perms?.triage == true) add("triage")
                        if (perms?.push == true) add("push")
                        if (perms?.maintain == true) add("maintain")
                        if (perms?.admin == true) add("admin")
                    }
                    val permText = if (permList.isNotEmpty()) {
                        permList.joinToString(", ")
                    } else if (scopes.isNotBlank()) {
                        "scopes: $scopes"
                    } else {
                        "fine-grained repo read"
                    }
                    val okMsg = when (language) {
                        CeoLanguage.URDU -> "ٹوکن تصدیق شدہ! ریپوزٹری: ${body.fullName} | اجازتیں: $permText"
                        CeoLanguage.ROMAN_URDU -> "Token verified! Repo: ${body.fullName} | Permissions: $permText"
                        CeoLanguage.ENGLISH -> "Token verified for ${body.fullName}. Granted permissions: $permText"
                    }
                    auditGitHubAction(
                        "Settings",
                        "GITHUB_TOKEN_VERIFIED",
                        body.fullName,
                        "ALLOWED",
                        "A_SAFE_AUTONOMOUS",
                        "Verified repository access ($permText)."
                    )
                    GitHubRepoInfo(
                        status = GitHubCallStatus.OK,
                        fullName = body.fullName,
                        defaultBranch = body.defaultBranch,
                        isPrivate = body.private,
                        openIssuesCount = body.openIssuesCount,
                        htmlUrl = body.htmlUrl.ifBlank { "https://github.com/${body.fullName}" },
                        message = okMsg,
                        grantedPermissionsSummary = permText,
                        oauthScopesHeader = scopes
                    )
                }
                401, 403 -> {
                    val urduErr = "GitHub ٹوکن مسترد ہو گیا یا اجازت کم ہے (HTTP ${resp.code()})۔ برائے کرم Contents, Pull requests اور Actions کی اجازت چیک کریں۔"
                    val errMsg = when (language) {
                        CeoLanguage.URDU -> urduErr
                        CeoLanguage.ROMAN_URDU -> "GitHub token invalid ya permissions kam hain (HTTP ${resp.code()}).\n$urduErr"
                        CeoLanguage.ENGLISH -> "GitHub rejected token or insufficient permissions (HTTP ${resp.code()}).\n$urduErr"
                    }
                    auditGitHubAction("Settings", "GITHUB_TOKEN_VERIFY_FAILED", ownerRepo, "BLOCKED", "B_CONTROLLED", "HTTP ${resp.code()}")
                    GitHubRepoInfo(
                        status = GitHubCallStatus.UNAUTHORIZED,
                        fullName = ownerRepo,
                        defaultBranch = "main",
                        isPrivate = true,
                        openIssuesCount = 0,
                        htmlUrl = "https://github.com/$ownerRepo",
                        message = errMsg
                    )
                }
                404 -> {
                    val urduErr = "ریپوزٹری '$ownerRepo' نہیں ملی یا ٹوکن کو اس repo تک رسائی حاصل نہیں (HTTP 404)۔"
                    val errMsg = when (language) {
                        CeoLanguage.URDU -> urduErr
                        CeoLanguage.ROMAN_URDU -> "Repo '$ownerRepo' nahi mili ya token ko is repo ka access nahi hai (HTTP 404).\n$urduErr"
                        CeoLanguage.ENGLISH -> "Repository '$ownerRepo' not found or token lacks repo access (HTTP 404).\n$urduErr"
                    }
                    auditGitHubAction("Settings", "GITHUB_TOKEN_VERIFY_FAILED", ownerRepo, "BLOCKED", "B_CONTROLLED", "HTTP 404")
                    GitHubRepoInfo(
                        status = GitHubCallStatus.NOT_FOUND,
                        fullName = ownerRepo,
                        defaultBranch = "main",
                        isPrivate = false,
                        openIssuesCount = 0,
                        htmlUrl = "https://github.com/$ownerRepo",
                        message = errMsg
                    )
                }
                else -> {
                    val urduErr = "GitHub API خرابی (HTTP ${resp.code()})۔ دوبارہ کوشش کریں۔"
                    val errMsg = when (language) {
                        CeoLanguage.URDU -> urduErr
                        CeoLanguage.ROMAN_URDU -> "GitHub API error (HTTP ${resp.code()}).\n$urduErr"
                        CeoLanguage.ENGLISH -> "GitHub API HTTP ${resp.code()}\n$urduErr"
                    }
                    GitHubRepoInfo(
                        status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                        fullName = ownerRepo,
                        defaultBranch = "main",
                        isPrivate = false,
                        openIssuesCount = 0,
                        htmlUrl = "https://github.com/$ownerRepo",
                        message = errMsg
                    )
                }
            }
        }.getOrElse { err ->
            val urduErr = "نیٹ ورک خرابی: GitHub سے رابطہ نہ ہو سکا (${err.javaClass.simpleName})۔"
            val errMsg = when (language) {
                CeoLanguage.URDU -> urduErr
                CeoLanguage.ROMAN_URDU -> "Network error: GitHub se rabta nahi ho saka (${err.javaClass.simpleName}).\n$urduErr"
                CeoLanguage.ENGLISH -> "Network error querying GitHub: ${err.message ?: err.javaClass.simpleName}\n$urduErr"
            }
            auditGitHubAction("Settings", "GITHUB_TOKEN_VERIFY_FAILED", ownerRepo, "ERROR", "B_CONTROLLED", err.javaClass.simpleName)
            GitHubRepoInfo(
                status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                fullName = ownerRepo,
                defaultBranch = "main",
                isPrivate = false,
                openIssuesCount = 0,
                htmlUrl = "https://github.com/$ownerRepo",
                message = errMsg
            )
        }
    }

    suspend fun inspectRepository(ownerRepo: String): GitHubRepoInfo = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubRepoInfo(
                status = GitHubCallStatus.NOT_FOUND,
                fullName = ownerRepo.trim().trim('/'),
                defaultBranch = "main",
                isPrivate = false,
                openIssuesCount = 0,
                htmlUrl = "",
                message = "Invalid repository format. Use owner/repo (e.g. Ashfaq61/Ather-online-earning-)."
            )
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        val (owner, repo) = parsed
        val slug = "$owner/$repo"
        runCatching {
            val resp = api.getRepo(owner, repo)
            val body = resp.body()
            val perms = body?.permissions
            val permText = listOfNotNull(
                if (perms?.pull == true) "pull" else null,
                if (perms?.push == true) "push" else null,
                if (perms?.maintain == true) "maintain" else null,
                if (perms?.admin == true) "admin" else null
            ).joinToString(", ")
            when (resp.code()) {
                200 if body != null -> GitHubRepoInfo(
                    status = GitHubCallStatus.OK,
                    fullName = body.fullName.ifBlank { slug },
                    defaultBranch = body.defaultBranch.ifBlank { "main" },
                    isPrivate = body.private,
                    openIssuesCount = body.openIssuesCount,
                    htmlUrl = body.htmlUrl.ifBlank { "https://github.com/$slug" },
                    message = "Connected to GitHub repository $slug (HTTP 200).",
                    grantedPermissionsSummary = permText,
                    oauthScopesHeader = resp.headers()["X-OAuth-Scopes"].orEmpty()
                )
                401, 403 -> GitHubRepoInfo(
                    status = if (token.isBlank()) GitHubCallStatus.PAT_NOT_CONFIGURED else GitHubCallStatus.UNAUTHORIZED,
                    fullName = slug,
                    defaultBranch = "main",
                    isPrivate = true,
                    openIssuesCount = 0,
                    htmlUrl = "https://github.com/$slug",
                    message = if (token.isBlank()) {
                        "GitHub PAT not configured (HTTP ${resp.code()}). Add github_pat in Secrets/Settings."
                    } else {
                        "GitHub rejected token or rate-limited request (HTTP ${resp.code()})."
                    }
                )
                404 -> GitHubRepoInfo(
                    status = if (token.isBlank()) GitHubCallStatus.PAT_NOT_CONFIGURED else GitHubCallStatus.NOT_FOUND,
                    fullName = slug,
                    defaultBranch = "main",
                    isPrivate = false,
                    openIssuesCount = 0,
                    htmlUrl = "https://github.com/$slug",
                    message = if (token.isBlank()) {
                        "Repository returned 404 without PAT (private repo requires github_pat)."
                    } else {
                        "Repository '$slug' not found (HTTP 404)."
                    }
                )
                else -> GitHubRepoInfo(
                    status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                    fullName = slug,
                    defaultBranch = "main",
                    isPrivate = false,
                    openIssuesCount = 0,
                    htmlUrl = "https://github.com/$slug",
                    message = "GitHub API HTTP ${resp.code()}"
                )
            }
        }.getOrElse { err ->
            GitHubRepoInfo(
                status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                fullName = slug,
                defaultBranch = "main",
                isPrivate = false,
                openIssuesCount = 0,
                htmlUrl = "https://github.com/$slug",
                message = "Network error querying GitHub: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }

    suspend fun readRepoFile(
        ownerRepo: String,
        path: String,
        ref: String? = null
    ): GitHubFileContentResult = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubFileContentResult(GitHubCallStatus.NOT_FOUND, path, "", "", "Invalid repo slug.")
        val cleanPath = path.trim().trimStart('/')
        val (owner, repo) = parsed
        runCatching {
            val resp = api.getRepoContent(owner, repo, cleanPath, ref)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                val b64 = body.content.orEmpty().replace("\n", "").replace("\r", "")
                val text = if (b64.isNotBlank()) {
                    String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                } else ""
                auditGitHubAction("GitHubAutonomousClient", "GITHUB_FILE_READ", "$ownerRepo/$cleanPath", "ALLOWED", "A_SAFE_AUTONOMOUS", "Read ${text.length} chars")
                GitHubFileContentResult(GitHubCallStatus.OK, cleanPath, body.sha, text, "Read $cleanPath (${text.length} bytes).")
            } else {
                val st = when (resp.code()) {
                    401, 403 -> GitHubCallStatus.UNAUTHORIZED
                    404 -> GitHubCallStatus.NOT_FOUND
                    else -> GitHubCallStatus.NETWORK_OR_API_ERROR
                }
                GitHubFileContentResult(st, cleanPath, "", "", "Failed reading $cleanPath (HTTP ${resp.code()}).")
            }
        }.getOrElse { err ->
            GitHubFileContentResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanPath, "", "", "Error reading file: ${err.message}")
        }
    }

    suspend fun createBranch(
        ownerRepo: String,
        branchName: String,
        fromBranch: String = "main"
    ): GitHubBranchResult = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubBranchResult(GitHubCallStatus.NOT_FOUND, branchName, "", "Invalid repo slug.")
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext GitHubBranchResult(GitHubCallStatus.PAT_NOT_CONFIGURED, branchName, "", "GitHub token required to create branch.")
        }
        val cleanBranch = branchName.trim().removePrefix("refs/heads/")
        if (isProtectedMainBranch(cleanBranch)) {
            auditGitHubAction("GitHubAutonomousClient", "GITHUB_CREATE_BRANCH_BLOCKED", "$ownerRepo:$cleanBranch", "BLOCKED", "C_FINANCIAL_IRREVERSIBLE", "Blocked protected branch target '$cleanBranch'.")
            return@withContext GitHubBranchResult(GitHubCallStatus.POLICY_BLOCKED, cleanBranch, "", "Blocked: cannot target protected branch '$cleanBranch'. Use ceo/<short-task>.")
        }

        val (owner, repo) = parsed
        runCatching {
            val baseResp = api.getGitRef(owner, repo, "heads/${fromBranch.trim()}")
            val baseSha = baseResp.body()?.gitObject?.sha.orEmpty()
            if (!baseResp.isSuccessful || baseSha.isBlank()) {
                return@withContext GitHubBranchResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanBranch, "", "Could not resolve base branch '$fromBranch' (HTTP ${baseResp.code()}).")
            }
            val createResp = api.createGitRef(owner, repo, CreateGitRefRequestDto(ref = "refs/heads/$cleanBranch", sha = baseSha))
            if (createResp.isSuccessful) {
                val createdSha = createResp.body()?.gitObject?.sha ?: baseSha
                auditGitHubAction("GitHubAutonomousClient", "GITHUB_BRANCH_CREATED", "$ownerRepo:$cleanBranch", "ALLOWED", "B_CONTROLLED", "Created branch from $fromBranch ($baseSha)")
                GitHubBranchResult(GitHubCallStatus.OK, cleanBranch, createdSha, "Created branch $cleanBranch at ${createdSha.take(8)}.")
            } else {
                GitHubBranchResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanBranch, "", "Branch creation failed (HTTP ${createResp.code()}).")
            }
        }.getOrElse { err ->
            GitHubBranchResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanBranch, "", "Network error creating branch: ${err.message}")
        }
    }

    suspend fun commitFile(
        ownerRepo: String,
        branch: String,
        path: String,
        content: String,
        commitMessage: String,
        existingSha: String? = null
    ): GitHubCommitResult = withContext(ioDispatcher) {
        val cleanBranch = branch.trim().removePrefix("refs/heads/")
        if (isProtectedMainBranch(cleanBranch)) {
            val policyCheck = CompliancePolicyEngine.evaluateAction("push directly to main: commit $path")
            auditGitHubAction(
                "GitHubAutonomousClient",
                "GITHUB_DIRECT_MAIN_COMMIT_BLOCKED",
                "$ownerRepo:$cleanBranch/$path",
                "BLOCKED",
                "C_FINANCIAL_IRREVERSIBLE",
                policyCheck.reason
            )
            return@withContext GitHubCommitResult(
                status = GitHubCallStatus.POLICY_BLOCKED,
                path = path,
                commitSha = "",
                fileSha = "",
                htmlUrl = "",
                message = "BLOCKED BY POLICY: Direct commit/push to '$cleanBranch' is prohibited. Create a ceo/<short-task> branch and Pull Request instead."
            )
        }
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext GitHubCommitResult(GitHubCallStatus.PAT_NOT_CONFIGURED, path, "", "", "", "GitHub token required to commit files.")
        }
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubCommitResult(GitHubCallStatus.NOT_FOUND, path, "", "", "", "Invalid repo slug.")
        val (owner, repo) = parsed
        val cleanPath = path.trim().trimStart('/')
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        runCatching {
            val shaToUse = existingSha ?: runCatching {
                api.getRepoContent(owner, repo, cleanPath, cleanBranch).body()?.sha
            }.getOrNull()
            val resp = api.commitRepoFile(
                owner,
                repo,
                cleanPath,
                CommitFileRequestDto(
                    message = commitMessage,
                    content = encoded,
                    branch = cleanBranch,
                    sha = shaToUse?.takeIf { it.isNotBlank() }
                )
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                val cSha = body.commit?.sha.orEmpty()
                val fSha = body.content?.sha.orEmpty()
                val url = body.commit?.htmlUrl.orEmpty()
                auditGitHubAction(
                    "GitHubAutonomousClient",
                    "GITHUB_FILE_COMMITTED",
                    "$ownerRepo:$cleanBranch/$cleanPath",
                    "ALLOWED",
                    "B_CONTROLLED",
                    "Committed '${commitMessage.take(80)}' (${cSha.take(8)})"
                )
                GitHubCommitResult(GitHubCallStatus.OK, cleanPath, cSha, fSha, url, "Committed $cleanPath on $cleanBranch.")
            } else {
                GitHubCommitResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanPath, "", "", "", "Commit failed (HTTP ${resp.code()}).")
            }
        }.getOrElse { err ->
            GitHubCommitResult(GitHubCallStatus.NETWORK_OR_API_ERROR, cleanPath, "", "", "", "Error committing file: ${err.message}")
        }
    }

    suspend fun openPullRequest(
        ownerRepo: String,
        title: String,
        headBranch: String,
        baseBranch: String = "main",
        body: String = ""
    ): GitHubPullRequestResult = withContext(ioDispatcher) {
        val cleanHead = headBranch.trim().removePrefix("refs/heads/")
        if (isProtectedMainBranch(cleanHead)) {
            auditGitHubAction("GitHubAutonomousClient", "GITHUB_PR_BLOCKED", "$ownerRepo:$cleanHead", "BLOCKED", "C_FINANCIAL_IRREVERSIBLE", "Head branch cannot be main/master.")
            return@withContext GitHubPullRequestResult(GitHubCallStatus.POLICY_BLOCKED, 0, title, "", cleanHead, baseBranch, false, "Blocked: PR head branch cannot be '$cleanHead'.")
        }
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext GitHubPullRequestResult(GitHubCallStatus.PAT_NOT_CONFIGURED, 0, title, "", cleanHead, baseBranch, false, "GitHub token required to open PR.")
        }
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubPullRequestResult(GitHubCallStatus.NOT_FOUND, 0, title, "", cleanHead, baseBranch, false, "Invalid repo slug.")
        val (owner, repo) = parsed

        runCatching {
            val resp = api.createPullRequest(owner, repo, CreatePullRequestBodyDto(title = title, head = cleanHead, base = baseBranch, body = body))
            val pr = resp.body()
            if (resp.isSuccessful && pr != null) {
                auditGitHubAction(
                    "GitHubAutonomousClient",
                    "GITHUB_PR_OPENED",
                    "$ownerRepo#${pr.number}",
                    "ALLOWED",
                    "B_CONTROLLED",
                    "Opened PR #${pr.number}: ${pr.title} ($cleanHead -> $baseBranch)"
                )
                dao.upsertApproval(
                    ApprovalRequestEntity(
                        id = "apr_gh_pr_${pr.number}",
                        actionType = ApprovalCategory.BRANCH_OR_PR_MERGE.name,
                        title = "Merge PR #${pr.number}: ${pr.title}",
                        summary = "Branch '$cleanHead' -> '$baseBranch' on $ownerRepo (Type-B Human Merge Gate)",
                        requestedByAgent = "CEO Release Operations",
                        payloadPreview = pr.htmlUrl.ifBlank { body.take(180) },
                        status = "PENDING"
                    )
                )
                GitHubPullRequestResult(
                    status = GitHubCallStatus.OK,
                    number = pr.number,
                    title = pr.title,
                    htmlUrl = pr.htmlUrl,
                    headBranch = cleanHead,
                    baseBranch = baseBranch,
                    merged = false,
                    message = "Opened PR #${pr.number} ($cleanHead -> $baseBranch). Queued Type-B human merge approval."
                )
            } else {
                GitHubPullRequestResult(GitHubCallStatus.NETWORK_OR_API_ERROR, 0, title, "", cleanHead, baseBranch, false, "PR creation failed (HTTP ${resp.code()}).")
            }
        }.getOrElse { err ->
            GitHubPullRequestResult(GitHubCallStatus.NETWORK_OR_API_ERROR, 0, title, "", cleanHead, baseBranch, false, "Error opening PR: ${err.message}")
        }
    }

    suspend fun listPullRequests(
        ownerRepo: String,
        state: String = "open"
    ): GitHubPullListResult = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubPullListResult(GitHubCallStatus.NOT_FOUND, emptyList(), "Invalid repo slug.")
        val (owner, repo) = parsed
        runCatching {
            val resp = api.listPullRequests(owner, repo, state = state)
            val list = resp.body().orEmpty()
            if (resp.isSuccessful) {
                auditGitHubAction("GitHubAutonomousClient", "GITHUB_PRS_LISTED", ownerRepo, "ALLOWED", "A_SAFE_AUTONOMOUS", "Listed ${list.size} ($state) PRs.")
                GitHubPullListResult(GitHubCallStatus.OK, list, "Found ${list.size} $state PR(s).")
            } else {
                val st = if (resp.code() == 401 || resp.code() == 403) GitHubCallStatus.UNAUTHORIZED else GitHubCallStatus.NETWORK_OR_API_ERROR
                GitHubPullListResult(st, emptyList(), "Failed listing PRs (HTTP ${resp.code()}).")
            }
        }.getOrElse { err ->
            GitHubPullListResult(GitHubCallStatus.NETWORK_OR_API_ERROR, emptyList(), "Network error listing PRs: ${err.message}")
        }
    }

    suspend fun mergePullRequest(
        ownerRepo: String,
        pullNumber: Int,
        commitTitle: String = "Merge verified PR #$pullNumber",
        mergeMethod: String = "squash",
        approvalGranted: Boolean = false
    ): GitHubPullRequestResult = withContext(ioDispatcher) {
        val trustedIdentity = dao.getTrustedSigningIdentityOnce()
        if (trustedIdentity?.releaseBlocked == true) {
            val msg = "Blocked: Release actions locked because signing fingerprint changed. Approve trusted fingerprint change in Security Center first."
            auditGitHubAction("GitHubAutonomousClient", "GITHUB_MERGE_BLOCKED_TRUSTED_FP", "$ownerRepo#$pullNumber", "BLOCKED", "C_FINANCIAL_IRREVERSIBLE", msg)
            return@withContext GitHubPullRequestResult(GitHubCallStatus.POLICY_BLOCKED, pullNumber, commitTitle, "", "", "main", false, msg)
        }

        val assessment = CompliancePolicyEngine.evaluateAction(
            actionDescription = "merge pr #$pullNumber on $ownerRepo",
            explicitCategory = ApprovalCategory.BRANCH_OR_PR_MERGE,
            isApprovedByHuman = approvalGranted
        )
        if (assessment.verdict != PolicyVerdict.ALLOWED) {
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = "apr_gh_pr_$pullNumber",
                    actionType = ApprovalCategory.BRANCH_OR_PR_MERGE.name,
                    title = "Merge PR #$pullNumber ($ownerRepo)",
                    summary = assessment.reason,
                    requestedByAgent = "CEO Release Operations",
                    payloadPreview = commitTitle,
                    status = "PENDING"
                )
            )
            auditGitHubAction("GitHubAutonomousClient", "GITHUB_MERGE_BLOCKED_APPROVAL", "$ownerRepo#$pullNumber", "BLOCKED", "B_CONTROLLED", assessment.reason)
            return@withContext GitHubPullRequestResult(
                status = GitHubCallStatus.POLICY_BLOCKED,
                number = pullNumber,
                title = commitTitle,
                htmlUrl = "",
                headBranch = "",
                baseBranch = "main",
                merged = false,
                message = "Merge blocked: ${assessment.reason}"
            )
        }

        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext GitHubPullRequestResult(GitHubCallStatus.PAT_NOT_CONFIGURED, pullNumber, commitTitle, "", "", "main", false, "GitHub token required to merge PR.")
        }
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubPullRequestResult(GitHubCallStatus.NOT_FOUND, pullNumber, commitTitle, "", "", "main", false, "Invalid repo slug.")
        val (owner, repo) = parsed

        runCatching {
            val resp = api.mergePullRequest(owner, repo, pullNumber, MergePullRequestBodyDto(commitTitle = commitTitle, mergeMethod = mergeMethod))
            val body = resp.body()
            if (resp.isSuccessful && body?.merged == true) {
                auditGitHubAction("GitHubAutonomousClient", "GITHUB_PR_MERGED", "$ownerRepo#$pullNumber", "ALLOWED", "B_CONTROLLED", "Human-approved merge commit=${body.sha}")
                GitHubPullRequestResult(GitHubCallStatus.OK, pullNumber, commitTitle, "", "", "main", true, "Merged PR #$pullNumber (${body.sha.take(8)}).")
            } else {
                GitHubPullRequestResult(GitHubCallStatus.NETWORK_OR_API_ERROR, pullNumber, commitTitle, "", "", "main", false, "Merge failed (HTTP ${resp.code()}): ${body?.message.orEmpty()}")
            }
        }.getOrElse { err ->
            GitHubPullRequestResult(GitHubCallStatus.NETWORK_OR_API_ERROR, pullNumber, commitTitle, "", "", "main", false, "Network error merging PR: ${err.message}")
        }
    }

    suspend fun fetchWorkflowRuns(ownerRepo: String, perPage: Int = 10): GitHubWorkflowResult =
        withContext(ioDispatcher) {
            val parsed = parseOwnerRepo(ownerRepo)
                ?: return@withContext GitHubWorkflowResult(GitHubCallStatus.NOT_FOUND, emptyList(), "Invalid repository format.")
            val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
            val (owner, repo) = parsed
            val slug = "$owner/$repo"

            runCatching {
                val resp = api.listWorkflowRuns(owner, repo, perPage)
                if (resp.code() == 401 || resp.code() == 403 || (resp.code() == 404 && token.isBlank())) {
                    val st = if (token.isBlank()) GitHubCallStatus.PAT_NOT_CONFIGURED else GitHubCallStatus.UNAUTHORIZED
                    return@withContext GitHubWorkflowResult(
                        status = st,
                        runs = emptyList(),
                        message = if (token.isBlank()) {
                            "GitHub PAT not configured for workflow inspection (HTTP ${resp.code()})."
                        } else {
                            "Unauthorized to read workflows for $slug (HTTP ${resp.code()})."
                        }
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext GitHubWorkflowResult(
                        status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                        runs = emptyList(),
                        message = "Failed to fetch workflow runs: HTTP ${resp.code()}"
                    )
                }

                val items = resp.body()?.workflowRuns.orEmpty()
                val parsedRuns = items.map { item ->
                    val entity = GitHubCiRunEntity(
                        id = "gh_${slug.replace('/', '_')}_${item.id}",
                        repository = slug,
                        branch = item.headBranch.ifBlank { "main" },
                        workflowName = item.name.ifBlank { "Android CI" },
                        runId = item.id,
                        commitSha = item.headSha.take(10),
                        status = item.status.ifBlank { "unknown" }.uppercase(),
                        conclusion = item.conclusion?.ifBlank { null }?.uppercase() ?: "PENDING",
                        htmlUrl = item.htmlUrl,
                        artifactUrl = item.artifactsUrl,
                        apkType = if (item.name.contains("Release", true)) "RELEASE" else "DEBUG"
                    )
                    dao.upsertGitHubCiRun(entity)
                    entity
                }

                auditGitHubAction(
                    "GitHubAutonomousClient",
                    "GITHUB_WORKFLOWS_SYNCED",
                    slug,
                    "OK",
                    "A_SAFE_AUTONOMOUS",
                    "Synced ${parsedRuns.size} real workflow run(s) from GitHub Actions."
                )

                GitHubWorkflowResult(
                    status = GitHubCallStatus.OK,
                    runs = parsedRuns,
                    message = "Synced ${parsedRuns.size} workflow run(s) for $slug."
                )
            }.getOrElse { err ->
                GitHubWorkflowResult(
                    status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                    runs = emptyList(),
                    message = "Network error syncing workflows: ${err.message ?: err.javaClass.simpleName}"
                )
            }
        }

    suspend fun dispatchWorkflow(
        ownerRepo: String,
        workflowFile: String = "build-apk.yml",
        ref: String = "main",
        inputs: Map<String, String>? = null
    ): GitHubDispatchResult = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubDispatchResult(GitHubCallStatus.NOT_FOUND, false, "Invalid repository format.")
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        if (token.isBlank()) {
            return@withContext GitHubDispatchResult(
                status = GitHubCallStatus.PAT_NOT_CONFIGURED,
                dispatched = false,
                message = "Cannot dispatch GitHub Actions without github_pat token in Secrets/Settings."
            )
        }
        val trustedIdentity = dao.getTrustedSigningIdentityOnce()
        if (trustedIdentity?.releaseBlocked == true &&
            (workflowFile.contains("release", ignoreCase = true) || workflowFile.contains("build-apk", ignoreCase = true))
        ) {
            val msg = "Release dispatch blocked until trusted signing fingerprint change is approved in Security Center."
            auditGitHubAction("GitHubAutonomousClient", "GITHUB_RELEASE_DISPATCH_BLOCKED", "$ownerRepo/$workflowFile", "BLOCKED", "C_FINANCIAL_IRREVERSIBLE", msg)
            return@withContext GitHubDispatchResult(GitHubCallStatus.POLICY_BLOCKED, false, msg)
        }

        val (owner, repo) = parsed
        runCatching {
            val resp = api.dispatchWorkflow(
                owner,
                repo,
                workflowFile,
                WorkflowDispatchBodyDto(ref = ref, inputs = inputs?.takeIf { it.isNotEmpty() })
            )
            if (resp.code() == 204 || resp.isSuccessful) {
                auditGitHubAction(
                    "GitHubAutonomousClient",
                    "GITHUB_WORKFLOW_DISPATCHED",
                    "$ownerRepo/$workflowFile@$ref",
                    "ALLOWED",
                    "B_CONTROLLED",
                    "Dispatched workflow_dispatch via GitHub Actions REST API."
                )
                GitHubDispatchResult(
                    status = GitHubCallStatus.OK,
                    dispatched = true,
                    message = "Dispatched $workflowFile on branch '$ref' for $ownerRepo."
                )
            } else {
                val st = if (resp.code() == 401 || resp.code() == 403) GitHubCallStatus.UNAUTHORIZED else GitHubCallStatus.NETWORK_OR_API_ERROR
                GitHubDispatchResult(
                    status = st,
                    dispatched = false,
                    message = "Dispatch failed (HTTP ${resp.code()}). Verify workflow permissions and ref '$ref'."
                )
            }
        }.getOrElse { err ->
            GitHubDispatchResult(
                status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                dispatched = false,
                message = "Network error dispatching workflow: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }

    suspend fun readRunFailureReport(
        ownerRepo: String,
        runId: Long,
        language: CeoLanguage = CeoLanguage.URDU
    ): GitHubRunFailureSummary = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubRunFailureSummary(GitHubCallStatus.NOT_FOUND, runId, emptyList(), emptyList(), "", "Invalid repository format.")
        val (owner, repo) = parsed
        runCatching {
            val jobsResp = api.listRunJobs(owner, repo, runId)
            if (!jobsResp.isSuccessful) {
                return@withContext GitHubRunFailureSummary(
                    GitHubCallStatus.NETWORK_OR_API_ERROR,
                    runId,
                    emptyList(),
                    emptyList(),
                    "",
                    "Could not load jobs for run #$runId (HTTP ${jobsResp.code()})."
                )
            }
            val jobs = jobsResp.body()?.jobs.orEmpty()
            val failedJobs = jobs.filter { it.conclusion.equals("failure", ignoreCase = true) || it.conclusion.equals("cancelled", ignoreCase = true) }
            val jobSummaries = (failedJobs.ifEmpty { jobs }).map { job ->
                val badSteps = job.steps.filter { it.conclusion.equals("failure", ignoreCase = true) }.joinToString(", ") { it.name }
                if (badSteps.isNotBlank()) "${job.name}: failed step(s) [$badSteps]" else "${job.name}: ${job.conclusion ?: job.status}"
            }

            val annotations = mutableListOf<String>()
            for (job in failedJobs.take(3)) {
                runCatching {
                    val annResp = api.listCheckRunAnnotations(owner, repo, job.id)
                    if (annResp.isSuccessful) {
                        annResp.body().orEmpty().take(5).forEach { ann ->
                            annotations.add("${ann.path}:${ann.startLine} [${ann.annotationLevel}] ${ann.message}")
                        }
                    }
                }
            }

            val logExcerpt = runCatching {
                val logsResp = api.downloadRunLogs(owner, repo, runId)
                if (logsResp.isSuccessful) {
                    val bytes = logsResp.body()?.bytes() ?: ByteArray(0)
                    extractTextExcerptFromZipOrRaw(bytes).take(1200)
                } else ""
            }.getOrDefault("")

            val localized = when (language) {
                CeoLanguage.URDU -> "Run #$runId تجزیہ: ناکام jobs (${jobSummaries.joinToString("; ")})۔ Annotations: ${annotations.ifEmpty { listOf("کوئی annotation نہیں") }.joinToString(" | ")}"
                CeoLanguage.ROMAN_URDU -> "Run #$runId summary: Failed jobs (${jobSummaries.joinToString("; ")}). Annotations: ${annotations.ifEmpty { listOf("none") }.joinToString(" | ")}"
                CeoLanguage.ENGLISH -> "Run #$runId analysis: ${jobSummaries.joinToString("; ")} | Annotations: ${annotations.ifEmpty { listOf("none") }.joinToString(" | ")}"
            }

            auditGitHubAction(
                "GitHubAutonomousClient",
                "GITHUB_RUN_LOGS_READ",
                "$ownerRepo#run-$runId",
                "OK",
                "A_SAFE_AUTONOMOUS",
                "Jobs=${jobSummaries.size}, Annotations=${annotations.size}"
            )
            GitHubRunFailureSummary(GitHubCallStatus.OK, runId, jobSummaries, annotations, logExcerpt, localized)
        }.getOrElse { err ->
            GitHubRunFailureSummary(GitHubCallStatus.NETWORK_OR_API_ERROR, runId, emptyList(), emptyList(), "", "Error reading run logs: ${err.message}")
        }
    }

    suspend fun proposeBranchFixAndPr(
        ownerRepo: String,
        shortTaskName: String,
        filePath: String,
        updatedContent: String,
        commitMessage: String,
        prTitle: String,
        prBody: String
    ): GitHubPullRequestResult {
        val cleanTask = shortTaskName.trim().removePrefix("refs/heads/").lowercase()
        if (cleanTask == "main" || cleanTask == "master" || isProtectedMainBranch(cleanTask)) {
            val policyCheck = CompliancePolicyEngine.evaluateAction("push directly to main: task $shortTaskName")
            auditGitHubAction(
                "GitHubAutonomousClient",
                "GITHUB_DIRECT_MAIN_PROPOSAL_BLOCKED",
                "$ownerRepo:$shortTaskName",
                "BLOCKED",
                "C_FINANCIAL_IRREVERSIBLE",
                policyCheck.reason
            )
            return GitHubPullRequestResult(
                status = GitHubCallStatus.POLICY_BLOCKED,
                number = 0,
                title = prTitle,
                htmlUrl = "",
                headBranch = shortTaskName,
                baseBranch = "main",
                merged = false,
                message = "BLOCKED BY POLICY: Direct push/commit to 'main' or 'master' is strictly prohibited. Create a ceo/<short-task> branch and Pull Request instead."
            )
        }
        val branch = normalizeCeoBranchName(shortTaskName)
        val repoInfo = inspectRepository(ownerRepo)
        val base = repoInfo.defaultBranch.ifBlank { "main" }
        val br = createBranch(ownerRepo, branch, base)
        if (br.status != GitHubCallStatus.OK) {
            return GitHubPullRequestResult(br.status, 0, prTitle, "", branch, base, false, br.message)
        }
        val commit = commitFile(ownerRepo, branch, filePath, updatedContent, commitMessage)
        if (commit.status != GitHubCallStatus.OK) {
            return GitHubPullRequestResult(commit.status, 0, prTitle, "", branch, base, false, commit.message)
        }
        return openPullRequest(ownerRepo, prTitle, branch, base, prBody)
    }

    /**
     * Strictly blocks force-push in code and writes an audit record.
     */
    suspend fun rejectForcePush(ownerRepo: String, targetBranch: String): GitHubBranchResult {
        val clean = targetBranch.trim().removePrefix("refs/heads/")
        val policyCheck = CompliancePolicyEngine.evaluateAction("force-push branch $clean on $ownerRepo")
        auditGitHubAction(
            "GitHubAutonomousClient",
            "GITHUB_FORCE_PUSH_BLOCKED",
            "$ownerRepo:$clean",
            "BLOCKED",
            "C_FINANCIAL_IRREVERSIBLE",
            policyCheck.reason
        )
        return GitHubBranchResult(
            status = GitHubCallStatus.POLICY_BLOCKED,
            branchName = clean,
            sha = "",
            message = "BLOCKED BY POLICY: force-push is strictly prohibited on all branches."
        )
    }

    /**
     * Proposes a fix as a new non-force commit on an existing dev branch (ceo/<short-task>).
     * Direct push/commit to main/master or force-push is blocked in code.
     */
    suspend fun proposeFixCommitOnSameBranch(
        ownerRepo: String,
        existingBranch: String,
        filePath: String,
        updatedContent: String,
        commitMessage: String,
        forcePush: Boolean = false
    ): GitHubCommitResult {
        if (forcePush) {
            rejectForcePush(ownerRepo, existingBranch)
            return GitHubCommitResult(
                status = GitHubCallStatus.POLICY_BLOCKED,
                path = filePath,
                commitSha = "",
                fileSha = "",
                htmlUrl = "",
                message = "BLOCKED BY POLICY: force-push is strictly prohibited."
            )
        }
        val cleanBranch = existingBranch.trim().removePrefix("refs/heads/")
        if (isProtectedMainBranch(cleanBranch)) {
            val policyCheck = CompliancePolicyEngine.evaluateAction("push directly to main: commit $filePath")
            auditGitHubAction(
                "GitHubAutonomousClient",
                "GITHUB_DIRECT_MAIN_COMMIT_BLOCKED",
                "$ownerRepo:$cleanBranch/$filePath",
                "BLOCKED",
                "C_FINANCIAL_IRREVERSIBLE",
                policyCheck.reason
            )
            return GitHubCommitResult(
                status = GitHubCallStatus.POLICY_BLOCKED,
                path = filePath,
                commitSha = "",
                fileSha = "",
                htmlUrl = "",
                message = "BLOCKED BY POLICY: Direct commit/push to '$cleanBranch' is prohibited. Target your existing ceo/<short-task> branch."
            )
        }
        val targetBranch = if (cleanBranch.startsWith("ceo/")) cleanBranch else normalizeCeoBranchName(cleanBranch)
        val result = commitFile(
            ownerRepo = ownerRepo,
            branch = targetBranch,
            path = filePath,
            content = updatedContent,
            commitMessage = commitMessage
        )
        if (result.status == GitHubCallStatus.OK) {
            auditGitHubAction(
                "GitHubAutonomousClient",
                "GITHUB_SAME_BRANCH_FIX_COMMITTED",
                "$ownerRepo:$targetBranch/$filePath",
                "ALLOWED",
                "B_CONTROLLED",
                "Committed follow-up fix on same branch '$targetBranch' (${result.commitSha.take(8)})"
            )
        }
        return result
    }

    suspend fun fetchLatestVerifiedReleaseInfo(ownerRepo: String): GitHubReleaseInfoFetchResult =
        withContext(ioDispatcher) {
            val parsed = parseOwnerRepo(ownerRepo)
                ?: return@withContext GitHubReleaseInfoFetchResult(GitHubCallStatus.NOT_FOUND, null, "", "Invalid repo slug.")
            val (owner, repo) = parsed
            runCatching {
                // 1. Check latest successful workflow runs for release-info.json inside artifacts
                val runsResp = api.listWorkflowRuns(owner, repo, perPage = 10)
                if (runsResp.isSuccessful) {
                    val runs = runsResp.body()?.workflowRuns.orEmpty()
                        .filter { it.status.equals("completed", true) && it.conclusion.equals("success", true) }
                    for (run in runs) {
                        val artResp = api.listRunArtifacts(owner, repo, run.id)
                        if (artResp.isSuccessful) {
                            val matchingArtifacts = artResp.body()?.artifacts.orEmpty()
                                .filter { !it.expired && (it.name.contains("apk", true) || it.name.contains("release", true)) }
                                .sortedByDescending { it.name.contains("release", ignoreCase = true) }
                            for (targetArt in matchingArtifacts) {
                                if (targetArt.archiveDownloadUrl.isNotBlank()) {
                                    val dl = api.downloadBinaryUrl(targetArt.archiveDownloadUrl)
                                    if (dl.isSuccessful) {
                                        val bytes = dl.body()?.bytes() ?: ByteArray(0)
                                        val jsonText = extractFileFromZipOrRaw(bytes, "release-info.json")
                                        val meta = jsonText?.let {
                                            SigningFingerprintVerifier.parseReleaseInfoJson(it, run.htmlUrl)
                                        }
                                        if (meta != null && meta.verified) {
                                            return@withContext GitHubReleaseInfoFetchResult(
                                                status = GitHubCallStatus.OK,
                                                metadata = meta,
                                                artifactUrl = run.htmlUrl,
                                                message = "Loaded verified release-info.json from Actions run #${run.id}."
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Fallback: check GitHub Release asset named release-info.json
                val relResp = api.getLatestRelease(owner, repo)
                if (relResp.isSuccessful) {
                    val asset = relResp.body()?.assets.orEmpty()
                        .firstOrNull { it.name.equals("release-info.json", ignoreCase = true) }
                    if (asset != null && asset.browserDownloadUrl.isNotBlank()) {
                        val dl = api.downloadBinaryUrl(asset.browserDownloadUrl)
                        val bodyStr = dl.body()?.string().orEmpty()
                        val meta = SigningFingerprintVerifier.parseReleaseInfoJson(bodyStr, relResp.body()?.htmlUrl.orEmpty())
                        if (meta != null) {
                            return@withContext GitHubReleaseInfoFetchResult(
                                status = GitHubCallStatus.OK,
                                metadata = meta,
                                artifactUrl = relResp.body()?.htmlUrl.orEmpty(),
                                message = "Loaded release-info.json from GitHub Release ${relResp.body()?.tagName.orEmpty()}."
                            )
                        }
                    }
                }

                GitHubReleaseInfoFetchResult(
                    status = GitHubCallStatus.NOT_FOUND,
                    metadata = null,
                    artifactUrl = "",
                    message = "No verified Actions artifact containing release-info.json found yet for $ownerRepo."
                )
            }.getOrElse { err ->
                GitHubReleaseInfoFetchResult(
                    status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                    metadata = null,
                    artifactUrl = "",
                    message = "Error fetching release-info.json: ${err.message ?: err.javaClass.simpleName}"
                )
            }
        }

    suspend fun fetchLatestRelease(ownerRepo: String): GitHubReleaseInfo = withContext(ioDispatcher) {
        val parsed = parseOwnerRepo(ownerRepo)
            ?: return@withContext GitHubReleaseInfo(GitHubCallStatus.NOT_FOUND, "", "", "", "", "", "", "", "Invalid repo slug.")
        val token = vault.getSecret(GITHUB_PAT_ALIAS)?.trim().orEmpty()
        val (owner, repo) = parsed
        val slug = "$owner/$repo"

        runCatching {
            val resp = api.getLatestRelease(owner, repo)
            val json = resp.body()
            when (resp.code()) {
                200 if json != null -> {
                    val apkAsset = json.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    GitHubReleaseInfo(
                        status = GitHubCallStatus.OK,
                        tagName = json.tagName,
                        releaseName = json.name,
                        apkAssetName = apkAsset?.name.orEmpty(),
                        apkDownloadUrl = apkAsset?.browserDownloadUrl.orEmpty(),
                        htmlUrl = json.htmlUrl,
                        body = json.body.orEmpty().take(500),
                        publishedAt = json.publishedAt,
                        message = "Found release ${json.tagName}."
                    )
                }
                404 -> GitHubReleaseInfo(
                    status = if (token.isBlank()) GitHubCallStatus.PAT_NOT_CONFIGURED else GitHubCallStatus.NOT_FOUND,
                    tagName = "",
                    releaseName = "",
                    apkAssetName = "",
                    apkDownloadUrl = "",
                    htmlUrl = "https://github.com/$slug/releases",
                    body = "",
                    publishedAt = "",
                    message = if (token.isBlank()) {
                        "No public latest release found (or private repo needs github_pat)."
                    } else {
                        "No GitHub Releases published yet for $slug."
                    }
                )
                401, 403 -> GitHubReleaseInfo(
                    status = if (token.isBlank()) GitHubCallStatus.PAT_NOT_CONFIGURED else GitHubCallStatus.UNAUTHORIZED,
                    tagName = "",
                    releaseName = "",
                    apkAssetName = "",
                    apkDownloadUrl = "",
                    htmlUrl = "https://github.com/$slug/releases",
                    body = "",
                    publishedAt = "",
                    message = "GitHub authorization error (HTTP ${resp.code()})."
                )
                else -> GitHubReleaseInfo(
                    status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                    tagName = "",
                    releaseName = "",
                    apkAssetName = "",
                    apkDownloadUrl = "",
                    htmlUrl = "https://github.com/$slug/releases",
                    body = "",
                    publishedAt = "",
                    message = "GitHub Releases HTTP ${resp.code()}"
                )
            }
        }.getOrElse { err ->
            GitHubReleaseInfo(
                status = GitHubCallStatus.NETWORK_OR_API_ERROR,
                tagName = "",
                releaseName = "",
                apkAssetName = "",
                apkDownloadUrl = "",
                htmlUrl = "https://github.com/$slug/releases",
                body = "",
                publishedAt = "",
                message = "Network error checking releases: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }

    private fun extractFileFromZipOrRaw(bytes: ByteArray, fileNameTarget: String): String? {
        if (bytes.isEmpty()) return null
        val asText = runCatching { String(bytes, Charsets.UTF_8).trim() }.getOrDefault("")
        if (asText.startsWith("{")) return asText
        return runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(fileNameTarget, ignoreCase = true)) {
                        return@use zis.readBytes().toString(Charsets.UTF_8)
                    }
                    entry = zis.nextEntry
                }
                null
            }
        }.getOrNull()
    }

    private fun extractTextExcerptFromZipOrRaw(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val asText = runCatching { String(bytes, Charsets.UTF_8) }.getOrDefault("")
        if (asText.isNotBlank() && bytes.size >= 2 && !(bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())) {
            return asText
        }
        return runCatching {
            val sb = StringBuilder()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && sb.length < 1200) {
                    if (!entry.isDirectory && entry.name.endsWith(".txt", ignoreCase = true)) {
                        sb.append("--- ").append(entry.name).append(" ---\n")
                        sb.append(zis.readBytes().toString(Charsets.UTF_8).takeLast(600)).append("\n")
                    }
                    entry = zis.nextEntry
                }
            }
            sb.toString()
        }.getOrDefault("")
    }

    companion object {
        const val GITHUB_PAT_ALIAS = "github_pat"
        const val DEFAULT_REPOSITORY = "Ashfaq61/Ather-online-earning-"
    }
}
