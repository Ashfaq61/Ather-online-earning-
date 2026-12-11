package com.example.quality

import com.example.core.security.CompliancePolicyEngine
import com.example.core.security.PolicyVerdict
import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.ToolRegistryEntity
import com.example.data.local.ToolVersionHistoryEntity
import java.util.UUID
import java.net.URI

data class ToolRegistrationResult(
    val accepted: Boolean,
    val tool: ToolRegistryEntity?,
    val message: String
)

/**
 * Versioned Tool Registry with strict PR-only, CI-sandbox-only, OSS-license,
 * security-review-note, and immutable version-history enforcement.
 */
class ToolRegistryManager(private val dao: AetherDao) {

    private val allowedLicenses = setOf(
        "MIT", "APACHE-2.0", "APACHE 2.0", "BSD-2-CLAUSE", "BSD-3-CLAUSE",
        "ISC", "MPL-2.0", "UNLICENSE", "CC0-1.0"
    )

    fun isLicenseCompatible(licenseName: String): Boolean {
        val norm = licenseName.trim().uppercase()
        if (norm.isBlank() || norm == "UNKNOWN" || norm == "NOASSERTION" || norm == "NONE") {
            return false
        }
        return norm in allowedLicenses
    }

    suspend fun getTool(toolId: String): ToolRegistryEntity? = dao.getToolByIdOnce(toolId)

    suspend fun listTools(): List<ToolRegistryEntity> = dao.getToolsOnce()

    suspend fun getVersionHistory(toolId: String): List<ToolVersionHistoryEntity> =
        dao.getToolVersionHistoryOnce(toolId)

    suspend fun registerOrUpgradeToolViaPr(
        id: String?,
        name: String,
        category: String,
        version: String,
        sourceUrl: String,
        licenseName: String,
        permissions: List<String>,
        dependencies: List<String>,
        securityReviewNote: String,
        prUrlOrBranch: String,
        ciSandboxRunId: Long,
        testsPassedInCi: Boolean,
        description: String
    ): ToolRegistrationResult {
        if (name.isBlank() || version.isBlank()) {
            return ToolRegistrationResult(false, null, "Blocked: Tool name and version are required.")
        }

        val source = runCatching { URI(sourceUrl.trim()) }.getOrNull()
        val sourceHost = source?.host?.lowercase()
        if (source == null || source.scheme?.lowercase() != "https" ||
            sourceHost !in setOf("github.com", "gitlab.com", "huggingface.co") ||
            source.userInfo != null || source.port != -1 ||
            !source.query.isNullOrBlank() || !source.fragment.isNullOrBlank() ||
            source.path.orEmpty().split('/').count { it.isNotBlank() } < 2
        ) {
            return ToolRegistrationResult(
                false, null,
                "Blocked: Tool source must be a public HTTPS repository on GitHub, GitLab, or Hugging Face."
            )
        }
        if (dependencies.size > 50 || dependencies.any { dependency ->
                dependency.isBlank() || dependency.any { it.isISOControl() } || dependency.length > 200
            }) {
            return ToolRegistrationResult(
                false, null,
                "Blocked: Dependency manifest is invalid (maximum 50 non-empty, control-character-free entries)."
            )
        }
        if (permissions.size > 30 || permissions.any { permission ->
                permission.isBlank() || permission.contains(',') || permission.any { it.isISOControl() } || permission.length > 80
            }) {
            return ToolRegistrationResult(
                false, null,
                "Blocked: Permission manifest is invalid (maximum 30 scoped, comma-free entries)."
            )
        }
        if (dependencies.any { it.contains(',') }) {
            return ToolRegistrationResult(
                false, null,
                "Blocked: Dependency entries cannot contain commas because the registry stores a delimited manifest."
            )
        }
        if (name.length > 100 || version.length > 50 || category.length > 60 ||
            description.length > 2_000 || securityReviewNote.length > 2_000
        ) {
            return ToolRegistrationResult(false, null, "Blocked: Tool metadata exceeds registry limits.")
        }

        val cleanBranch = prUrlOrBranch.trim()
        val lowerBranch = cleanBranch.lowercase()
        val isMainBranch = lowerBranch == "main" || lowerBranch == "master" ||
            lowerBranch.endsWith("/main") || lowerBranch.endsWith("/master")
        val isPrSource = !isMainBranch && (
            cleanBranch.startsWith("ceo/") ||
                cleanBranch.startsWith("pr/") ||
                cleanBranch.contains("/pull/")
            )
        if (!isPrSource) {
            return ToolRegistrationResult(
                false,
                null,
                "Blocked: New tools/upgrades must come via a Pull Request or ceo/<task> branch (never directly on main or executed on-device)."
            )
        }
        if (!testsPassedInCi || ciSandboxRunId <= 0L) {
            return ToolRegistrationResult(
                false,
                null,
                "Blocked: Tool must pass tests in an isolated CI sandbox job (ciSandboxRunId > 0) — untrusted tools never run on the phone."
            )
        }
        if (licenseName.isBlank() || !isLicenseCompatible(licenseName)) {
            return ToolRegistrationResult(
                false,
                null,
                "Blocked: License '$licenseName' failed OSS compatibility check (allowed: MIT, Apache-2.0, BSD, ISC, MPL-2.0)."
            )
        }
        if (securityReviewNote.trim().length < 8) {
            return ToolRegistrationResult(
                false,
                null,
                "Blocked: Security review note is required before registering tool."
            )
        }

        val (grantedPerms, deniedPerms) = CompliancePolicyEngine.validateAgentPermissions(permissions)
        if (deniedPerms.isNotEmpty()) {
            return ToolRegistrationResult(
                false,
                null,
                "Blocked: Denied unsafe permission(s): ${deniedPerms.joinToString()}"
            )
        }

        val actionCheck = CompliancePolicyEngine.evaluateAction("Register tool $name v$version", explicitCategory = com.example.core.security.ApprovalCategory.NONE)
        if (actionCheck.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) {
            return ToolRegistrationResult(false, null, actionCheck.reason)
        }

        val now = System.currentTimeMillis()
        val toolId = id?.takeIf { it.isNotBlank() } ?: "tool_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
        val existing = dao.getToolByIdOnce(toolId)
        val permsCsv = grantedPerms.joinToString(",")
        val depsCsv = dependencies.map { it.trim() }.filter { it.isNotBlank() }.joinToString(",")
        val health = if (testsPassedInCi) "HEALTHY" else "FAILED"

        val entity = ToolRegistryEntity(
            id = toolId,
            name = name.trim(),
            category = category.trim().ifBlank { "AUTOMATION" },
            sourceUrl = sourceUrl.trim(),
            licenseName = licenseName.trim(),
            version = version.trim(),
            description = description.trim(),
            compatibilityNote = "CI Sandbox Only (run #$ciSandboxRunId, never executed on-device; ${grantedPerms.size} scoped permissions)",
            testPassed = true,
            permissionsCsv = permsCsv,
            dependenciesCsv = depsCsv,
            healthStatus = health,
            lastCheckedAt = now,
            securityReviewNote = securityReviewNote.trim(),
            prUrlOrBranch = cleanBranch,
            ciSandboxRunId = ciSandboxRunId,
            createdAt = existing?.createdAt ?: now
        )
        dao.upsertTool(entity)
        dao.insertToolVersionHistory(
            ToolVersionHistoryEntity(
                id = "tvh_${UUID.randomUUID().toString().take(10)}",
                toolId = toolId,
                toolName = entity.name,
                version = entity.version,
                permissionsCsv = permsCsv,
                dependenciesCsv = depsCsv,
                licenseName = entity.licenseName,
                healthStatus = health,
                securityReviewNote = entity.securityReviewNote,
                prBranch = cleanBranch,
                testsPassed = true,
                recordedAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "ToolRegistryManager",
                action = if (existing == null) "TOOL_PR_REGISTERED" else "TOOL_PR_UPGRADED",
                target = "${entity.name}@${entity.version}",
                policyResult = "ALLOWED",
                policyTier = "B_CONTROLLED",
                details = "PR=$cleanBranch | CI Sandbox Run=#$ciSandboxRunId | License=${entity.licenseName} | PhoneExec=NEVER"
            )
        )
        return ToolRegistrationResult(
            accepted = true,
            tool = entity,
            message = "Registered ${entity.name} v${entity.version} (CI Sandbox #$ciSandboxRunId, License ${entity.licenseName})."
        )
    }

    suspend fun recordHealthCheck(toolId: String, healthy: Boolean, note: String): ToolRegistryEntity? {
        val current = dao.getToolByIdOnce(toolId) ?: return null
        val now = System.currentTimeMillis()
        val updated = current.copy(
            healthStatus = if (healthy) "HEALTHY" else "DEGRADED",
            lastCheckedAt = now,
            compatibilityNote = note.ifBlank { current.compatibilityNote }
        )
        dao.upsertTool(updated)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "ToolRegistryManager",
                action = "TOOL_HEALTH_CHECKED",
                target = "${updated.name}@${updated.version}",
                policyResult = if (healthy) "ALLOWED" else "WARNING",
                policyTier = "A_SAFE_AUTONOMOUS",
                details = "Health=${updated.healthStatus}: $note"
            )
        )
        return updated
    }

    suspend fun deleteTool(toolId: String) {
        dao.deleteTool(toolId)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Human Operator",
                action = "TOOL_REMOVED",
                target = toolId,
                policyResult = "ALLOWED",
                policyTier = "B_CONTROLLED",
                details = "Removed tool $toolId from active registry (version history preserved)."
            )
        )
    }
}
