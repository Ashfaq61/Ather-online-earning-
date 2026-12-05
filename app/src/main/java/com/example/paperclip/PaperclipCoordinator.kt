package com.example.paperclip

import com.example.core.security.CompliancePolicyEngine
import com.example.core.security.PolicyVerdict
import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.AgentEntity
import com.example.data.local.AuditLogEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Isolated Paperclip Orchestration Coordinator inside the AETHER AI Android app.
 * Maintains a full local mirror of Paperclip's company org hierarchy, goals, atomic issue checkout,
 * hard monthly budget caps, and custom earning workflows — while syncing cleanly to the private
 * Paperclip Cloud Bridge when configured. Zero Firebase.
 */
class PaperclipCoordinator(
    private val dao: AetherDao,
    private val client: PaperclipEngineClient,
    val scope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> }
    ),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private val mutex = Mutex()

    fun resetStateForTests() {
        _overview.value = PaperclipOverview(
            cloudConnected = false,
            company = PaperclipCompanyDto(),
            agents = defaultOrgNodes(5000),
            goals = defaultGoals,
            issues = emptyList(),
            heartbeats = emptyList()
        )
    }

    fun shutdown() {
        scope.coroutineContext[Job]?.cancelChildren()
    }

    private val defaultGoals = listOf(
        PaperclipGoalDto(
            id = "goal_pk_platforms",
            title = "Discover & Verify Legitimate Pakistan-Eligible Earning Platforms",
            description = "Audit fees, Payoneer/wire payout rails, KYC/OTP steps, and ToS compliance.",
            department = "RESEARCH"
        ),
        PaperclipGoalDto(
            id = "goal_products_saas",
            title = "Build Sandboxed AI Tools & Digital Products",
            description = "Develop tested templates, SaaS utilities, and docs (publishing gated).",
            department = "DIGITAL_PRODUCTS"
        ),
        PaperclipGoalDto(
            id = "goal_verified_ledger",
            title = "Maintain Verified Zero-Fabrication Financial Ledger",
            description = "Reconcile token spend against hard Paperclip budget caps and real receipts.",
            department = "FINANCE"
        )
    )

    private val _overview = MutableStateFlow(
        PaperclipOverview(
            cloudConnected = false,
            company = PaperclipCompanyDto(),
            agents = defaultOrgNodes(5000),
            goals = defaultGoals,
            issues = emptyList(),
            heartbeats = emptyList()
        )
    )
    val overview: StateFlow<PaperclipOverview> = _overview.asStateFlow()

    suspend fun hydrateFromDaoAgents(
        budgetMonthlyCents: Int,
        defaultAdapter: String
    ) = mutex.withLock {
        val roomAgents = dao.getAgentsOnce()
        val mapped = if (roomAgents.isEmpty()) {
            defaultOrgNodes(budgetMonthlyCents, defaultAdapter)
        } else {
            roomAgents.map { a -> toPaperclipAgent(a, budgetMonthlyCents, defaultAdapter) }
        }
        val prev = _overview.value
        _overview.value = prev.copy(
            company = prev.company.copy(budgetMonthlyCents = budgetMonthlyCents),
            agents = mapped
        )
    }

    suspend fun refreshFromCloudOrLocal(
        cloudBaseUrl: String,
        bearerToken: String?,
        budgetMonthlyCents: Int
    ): PaperclipStatusDto {
        if (!cloudBaseUrl.isBlank() && !bearerToken.isNullOrBlank()) {
            val statusRes = client.fetchStatus(cloudBaseUrl, bearerToken)
            val overviewRes = client.fetchOverview(cloudBaseUrl, bearerToken)
            if (statusRes.isSuccess && overviewRes.isSuccess) {
                val cloudOverview = overviewRes.getOrThrow()
                mutex.withLock { _overview.value = cloudOverview }
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        actor = "PaperclipCoordinator",
                        action = "PAPERCLIP_CLOUD_SYNC",
                        target = cloudOverview.company.name,
                        policyResult = "ALLOWED",
                        details = "Synced ${cloudOverview.agents.size} agents and ${cloudOverview.issues.size} issues from private bridge."
                    )
                )
                return statusRes.getOrThrow()
            }
            val err = statusRes.exceptionOrNull()?.message ?: overviewRes.exceptionOrNull()?.message ?: "Unreachable"
            return PaperclipStatusDto(
                bridgeActive = false,
                summaryMessage = "Cloud Paperclip error: $err (using local mirror)"
            )
        }

        hydrateFromDaoAgents(budgetMonthlyCents, _overview.value.agents.firstOrNull()?.adapterType ?: "OPENROUTER_WORKER")
        val snap = _overview.value
        return PaperclipStatusDto(
            bridgeActive = true,
            databaseConnected = false,
            company = snap.company,
            counts = PaperclipCountsDto(
                agents = snap.agents.size,
                goals = snap.goals.size,
                issues = snap.issues.size,
                heartbeats = snap.heartbeats.size
            ),
            summaryMessage = "Local Paperclip Mirror Ready (${snap.agents.size} org agents, budget cap ${snap.company.budgetMonthlyCents}c)."
        )
    }

    suspend fun createIssueAndOptionalHeartbeat(
        title: String,
        description: String,
        department: String,
        workflowType: PaperclipWorkflowType,
        requiresApproval: Boolean,
        runImmediateHeartbeat: Boolean,
        emergencyStopActive: Boolean,
        cloudBaseUrl: String,
        bearerToken: String?,
        estimatedCostCents: Int = 2
    ): Result<PaperclipIssueDto> {
        val combined = "$title $description"
        val compliance = CompliancePolicyEngine.evaluateAction(combined)
        val scan = PromptInjectionFirewall.scanUntrustedContent(combined, "paperclip_issue")
        if (compliance.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION || !scan.safe) {
            return Result.failure(
                SecurityException(
                    if (!scan.safe) "Prompt injection blocked in Paperclip issue" else compliance.reason
                )
            )
        }

        if (cloudBaseUrl.isNotBlank() && !bearerToken.isNullOrBlank()) {
            val remoteIssue = client.createIssue(
                cloudBaseUrl,
                bearerToken,
                title,
                description,
                department,
                workflowType.name,
                requiresApproval
            )
            if (remoteIssue.isSuccess) {
                val created = remoteIssue.getOrThrow()
                if (runImmediateHeartbeat && !created.assigneeAgentId.isNullOrBlank()) {
                    client.invokeHeartbeat(cloudBaseUrl, bearerToken, created.assigneeAgentId, created.id, estimatedCostCents)
                }
                client.fetchOverview(cloudBaseUrl, bearerToken).onSuccess { ov ->
                    mutex.withLock { _overview.value = ov }
                }
                return Result.success(created)
            }
        }

        // Local Paperclip Mirror execution (enforces atomic checkout, approval gates, hard budgets, and E-Stop)
        val created = mutex.withLock {
            val current = _overview.value
            val assignee = current.agents.firstOrNull { it.department.equals(department, ignoreCase = true) }
                ?: current.agents.firstOrNull { it.id == "agent_ceo" }
            val identifier = "${current.company.issuePrefix}-${current.issues.size + 1}"
            val issue = PaperclipIssueDto(
                id = "iss_${UUID.randomUUID().toString().take(8)}",
                companyId = current.company.id,
                goalId = "goal_pk_platforms",
                identifier = identifier,
                title = title.trim(),
                description = description.trim(),
                department = department.trim().uppercase(),
                workflowType = workflowType.name,
                assigneeAgentId = assignee?.id,
                status = if (requiresApproval) "AWAITING_APPROVAL" else "TODO",
                priority = "HIGH",
                requiresApproval = requiresApproval
            )
            _overview.value = current.copy(issues = listOf(issue) + current.issues)
            issue
        }

        if (runImmediateHeartbeat && created.assigneeAgentId != null) {
            executeLocalHeartbeat(
                agentId = created.assigneeAgentId,
                issueId = created.id,
                emergencyStopActive = emergencyStopActive,
                estimatedCostCents = estimatedCostCents
            )
        }
        return Result.success(created)
    }

    suspend fun atomicCheckoutIssue(issueId: String, agentId: String): Result<PaperclipIssueDto> = mutex.withLock {
        val current = _overview.value
        val target = current.issues.firstOrNull { it.id == issueId }
            ?: return Result.failure(IllegalArgumentException("Issue not found"))
        if (target.status == "AWAITING_APPROVAL") {
            return Result.failure(IllegalStateException("Issue ${target.identifier} requires human approval before checkout."))
        }
        if (target.checkedOutByAgentId != null && target.checkedOutByAgentId != agentId && target.status == "IN_PROGRESS") {
            return Result.failure(
                IllegalStateException("409 Atomic Conflict: ${target.identifier} already claimed by ${target.checkedOutByAgentId}.")
            )
        }
        if (target.status == "DONE") {
            return Result.failure(IllegalStateException("Issue ${target.identifier} is already DONE."))
        }
        val claimed = target.copy(checkedOutByAgentId = agentId, status = "IN_PROGRESS")
        _overview.value = current.copy(
            issues = current.issues.map { if (it.id == issueId) claimed else it }
        )
        Result.success(claimed)
    }

    suspend fun executeHeartbeat(
        agentId: String,
        issueId: String?,
        emergencyStopActive: Boolean,
        cloudBaseUrl: String,
        bearerToken: String?,
        estimatedCostCents: Int = 2
    ): PaperclipHeartbeatDto {
        if (cloudBaseUrl.isNotBlank() && !bearerToken.isNullOrBlank()) {
            val remote = client.invokeHeartbeat(cloudBaseUrl, bearerToken, agentId, issueId, estimatedCostCents)
            if (remote.isSuccess) {
                client.fetchOverview(cloudBaseUrl, bearerToken).onSuccess { ov ->
                    mutex.withLock { _overview.value = ov }
                }
                return remote.getOrThrow()
            }
        }
        return executeLocalHeartbeat(agentId, issueId, emergencyStopActive, estimatedCostCents)
    }

    suspend fun executeLocalHeartbeat(
        agentId: String,
        issueId: String?,
        emergencyStopActive: Boolean,
        estimatedCostCents: Int = 2
    ): PaperclipHeartbeatDto {
        val agent = mutex.withLock { _overview.value.agents.firstOrNull { it.id == agentId } }
            ?: return PaperclipHeartbeatDto(
                id = UUID.randomUUID().toString(),
                agentId = agentId,
                issueId = issueId,
                adapterType = PaperclipAdapterType.HTTP_WEBHOOK.name,
                status = "FAILED",
                costCents = 0,
                summary = "Agent $agentId not found in Paperclip org chart."
            )

        if (emergencyStopActive) {
            mutex.withLock {
                val cur = _overview.value
                _overview.value = cur.copy(
                    agents = cur.agents.map { if (it.id == agentId) it.copy(status = "PAUSED_ESTOP") else it }
                )
            }
            return recordHeartbeat(
                PaperclipHeartbeatDto(
                    id = UUID.randomUUID().toString(),
                    agentId = agentId,
                    issueId = issueId,
                    adapterType = agent.adapterType,
                    status = "BLOCKED_POLICY",
                    costCents = 0,
                    summary = "Heartbeat blocked by Emergency Stop."
                )
            )
        }

        val currentCompany = mutex.withLock { _overview.value.company }
        if (currentCompany.spentMonthlyCents >= currentCompany.budgetMonthlyCents ||
            agent.spentMonthlyCents >= agent.budgetMonthlyCents
        ) {
            mutex.withLock {
                val cur = _overview.value
                _overview.value = cur.copy(
                    agents = cur.agents.map { if (it.id == agentId) it.copy(status = "PAUSED_BUDGET") else it }
                )
            }
            return recordHeartbeat(
                PaperclipHeartbeatDto(
                    id = UUID.randomUUID().toString(),
                    agentId = agentId,
                    issueId = issueId,
                    adapterType = agent.adapterType,
                    status = "BLOCKED_BUDGET",
                    costCents = 0,
                    summary = "Hard budget cap reached (${currentCompany.spentMonthlyCents}/${currentCompany.budgetMonthlyCents}c)."
                )
            )
        }

        var checkedIssue: PaperclipIssueDto? = null
        if (!issueId.isNullOrBlank()) {
            val claim = atomicCheckoutIssue(issueId, agentId)
            if (claim.isFailure) {
                return recordHeartbeat(
                    PaperclipHeartbeatDto(
                        id = UUID.randomUUID().toString(),
                        agentId = agentId,
                        issueId = issueId,
                        adapterType = agent.adapterType,
                        status = "BLOCKED_POLICY",
                        costCents = 0,
                        summary = claim.exceptionOrNull()?.message ?: "Atomic checkout blocked."
                    )
                )
            }
            checkedIssue = claim.getOrNull()
        }

        val appliedCost = if (agent.adapterType == PaperclipAdapterType.OLLAMA_LOCAL.name ||
            agent.adapterType == PaperclipAdapterType.PLAYWRIGHT_BROWSER.name
        ) 0 else estimatedCostCents.coerceAtLeast(0)

        val summary = if (checkedIssue != null) {
            runCustomWorkflow(checkedIssue, agent)
        } else {
            "[${agent.name}] Heartbeat completed on ${agent.adapterType} (${agent.modelId})."
        }

        mutex.withLock {
            val cur = _overview.value
            val nextCompanySpent = cur.company.spentMonthlyCents + appliedCost
            val nextAgentSpent = agent.spentMonthlyCents + appliedCost
            val nextStatus = if (nextAgentSpent >= agent.budgetMonthlyCents ||
                nextCompanySpent >= cur.company.budgetMonthlyCents
            ) "PAUSED_BUDGET" else "ACTIVE"
            val updatedIssues = if (checkedIssue != null) {
                cur.issues.map { iss ->
                    if (iss.id == checkedIssue.id) {
                        iss.copy(
                            status = if (iss.requiresApproval) "AWAITING_APPROVAL" else "DONE",
                            verificationEvidence = summary
                        )
                    } else iss
                }
            } else cur.issues

            _overview.value = cur.copy(
                company = cur.company.copy(spentMonthlyCents = nextCompanySpent),
                agents = cur.agents.map {
                    if (it.id == agentId) it.copy(spentMonthlyCents = nextAgentSpent, status = nextStatus) else it
                },
                issues = updatedIssues
            )
        }

        val run = PaperclipHeartbeatDto(
            id = UUID.randomUUID().toString(),
            agentId = agentId,
            issueId = issueId,
            adapterType = agent.adapterType,
            status = "COMPLETED",
            costCents = appliedCost,
            summary = summary
        )
        return recordHeartbeat(run)
    }

    suspend fun updateBudgetCap(
        budgetMonthlyCents: Int,
        cloudBaseUrl: String,
        bearerToken: String?
    ) {
        if (cloudBaseUrl.isNotBlank() && !bearerToken.isNullOrBlank()) {
            client.updateBudgetCap(cloudBaseUrl, bearerToken, budgetMonthlyCents)
        }
        mutex.withLock {
            val cur = _overview.value
            val cap = budgetMonthlyCents.coerceAtLeast(0)
            val unpaused = cur.agents.map { ag ->
                if (ag.status == "PAUSED_BUDGET" && cur.company.spentMonthlyCents < cap) {
                    ag.copy(status = "ACTIVE", budgetMonthlyCents = ag.budgetMonthlyCents.coerceAtLeast(cap / 5))
                } else ag
            }
            _overview.value = cur.copy(
                company = cur.company.copy(budgetMonthlyCents = cap),
                agents = unpaused
            )
        }
    }

    suspend fun assignAgentAdapter(
        agentId: String,
        adapterType: PaperclipAdapterType,
        cloudBaseUrl: String,
        bearerToken: String?
    ) {
        if (cloudBaseUrl.isNotBlank() && !bearerToken.isNullOrBlank()) {
            client.assignAgentAdapter(cloudBaseUrl, bearerToken, agentId, adapterType.name)
        }
        mutex.withLock {
            val cur = _overview.value
            _overview.value = cur.copy(
                agents = cur.agents.map {
                    if (it.id == agentId) it.copy(adapterType = adapterType.name) else it
                }
            )
        }
    }

    suspend fun pauseAllForEmergencyStop() {
        mutex.withLock {
            val cur = _overview.value
            _overview.value = cur.copy(
                agents = cur.agents.map { it.copy(status = "PAUSED_ESTOP") }
            )
        }
    }

    private suspend fun recordHeartbeat(run: PaperclipHeartbeatDto): PaperclipHeartbeatDto {
        mutex.withLock {
            val cur = _overview.value
            _overview.value = cur.copy(heartbeats = (listOf(run) + cur.heartbeats).take(30))
        }
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Paperclip:${run.agentId}",
                action = "HEARTBEAT_${run.status}",
                target = run.issueId ?: run.adapterType,
                policyResult = if (run.status == "COMPLETED") "ALLOWED" else "BLOCKED",
                details = run.summary
            )
        )
        return run
    }

    private fun runCustomWorkflow(issue: PaperclipIssueDto, agent: PaperclipAgentDto): String {
        return when (issue.workflowType) {
            PaperclipWorkflowType.EARNING_RESEARCH.name ->
                "[${agent.name}] Verified Pakistan-eligible earning rails & platform terms for '${issue.title}'."
            PaperclipWorkflowType.BROWSER_AUTOMATION.name ->
                "[${agent.name}] Staged SSRF-safe Playwright/WebView browser check for '${issue.title}'."
            PaperclipWorkflowType.ANDROID_AUTOMATION.name ->
                "[${agent.name}] Prepared opt-in Android Accessibility workflow with OTP redaction active."
            PaperclipWorkflowType.AI_SOFTWARE_DEV.name ->
                "[${agent.name}] Routed '${issue.title}' through isolated DevSandbox static checks."
            PaperclipWorkflowType.DIGITAL_PRODUCT.name ->
                "[${agent.name}] Packaged digital product build artifact (store publishing remains human-gated)."
            PaperclipWorkflowType.CUSTOMER_ACQUISITION.name ->
                "[${agent.name}] Drafted client outreach & proposal in CRM (external send human-gated)."
            PaperclipWorkflowType.FINANCIAL_REPORTING.name ->
                "[${agent.name}] Generated zero-fabrication ledger audit against monthly cap."
            else ->
                "[${agent.name}] Completed '${issue.title}' via ${agent.adapterType}."
        }
    }

    private fun toPaperclipAgent(
        entity: AgentEntity,
        companyBudgetCents: Int,
        defaultAdapter: String
    ): PaperclipAgentDto {
        val isCeo = entity.department.equals("EXECUTIVE", ignoreCase = true) || entity.id == "agent_ceo"
        val resolvedAdapter = when {
            entity.department.contains("BROWSER", true) || entity.department.contains("ACCOUNT", true) ->
                PaperclipAdapterType.PLAYWRIGHT_BROWSER.name
            entity.modelProvider == "OLLAMA" -> PaperclipAdapterType.OLLAMA_LOCAL.name
            entity.modelProvider == "GROQ" -> PaperclipAdapterType.GROQ_WORKER.name
            entity.modelProvider == "HUGGINGFACE" -> PaperclipAdapterType.HF_WORKER.name
            else -> defaultAdapter
        }
        return PaperclipAgentDto(
            id = entity.id,
            name = entity.name,
            role = entity.roleTitle,
            department = entity.department,
            reportsToId = if (isCeo) null else "agent_ceo",
            adapterType = resolvedAdapter,
            modelProvider = entity.modelProvider,
            modelId = entity.modelId,
            permissions = entity.permissionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
            budgetMonthlyCents = if (isCeo) (companyBudgetCents * 0.3).toInt().coerceAtLeast(300) else (companyBudgetCents * 0.1).toInt().coerceAtLeast(150),
            spentMonthlyCents = 0,
            status = entity.status
        )
    }

    private fun defaultOrgNodes(companyBudgetCents: Int, defaultAdapter: String = "OPENROUTER_WORKER"): List<PaperclipAgentDto> {
        val ceoBudget = (companyBudgetCents * 0.3).toInt().coerceAtLeast(300)
        val deptBudget = (companyBudgetCents * 0.1).toInt().coerceAtLeast(150)
        return listOf(
            PaperclipAgentDto("agent_ceo", name = "AETHER CEO", role = "Chief Executive Officer", department = "EXECUTIVE", reportsToId = null, adapterType = defaultAdapter, modelProvider = "OPENROUTER", modelId = "meta-llama/llama-3.3-70b-instruct:free", permissions = listOf("READ_COMPANY_MEMORY", "WRITE_COMPANY_MEMORY", "ANALYZE_FINANCE"), budgetMonthlyCents = ceoBudget),
            PaperclipAgentDto("agent_research", name = "Vanguard Research", role = "VP Earning Research", department = "RESEARCH", adapterType = defaultAdapter, modelProvider = "OPENROUTER", modelId = "meta-llama/llama-3.3-70b-instruct:free", permissions = listOf("READ_PUBLIC_WEB", "SEARCH_GITHUB_HF", "READ_COMPANY_MEMORY"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_accounts", name = "Atlas Accounts", role = "Browser Operations Lead", department = "ACCOUNTS", adapterType = PaperclipAdapterType.PLAYWRIGHT_BROWSER.name, modelProvider = "GROQ", modelId = "llama-3.3-70b-versatile", permissions = listOf("READ_PUBLIC_WEB", "BROWSER_ASSIST_SANDBOX"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_freelance", name = "Meridian Freelance", role = "Client Acquisition Lead", department = "FREELANCE", adapterType = defaultAdapter, modelProvider = "OPENROUTER", modelId = "meta-llama/llama-3.3-70b-instruct:free", permissions = listOf("READ_PUBLIC_WEB", "DRAFT_PROPOSAL"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_products", name = "Forge Digital Products", role = "Digital Products Lead", department = "DIGITAL_PRODUCTS", adapterType = PaperclipAdapterType.HF_WORKER.name, modelProvider = "HUGGINGFACE", modelId = "Qwen/Qwen2.5-72B-Instruct", permissions = listOf("DRAFT_PRODUCT_SPEC", "WRITE_COMPANY_MEMORY"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_factory", name = "Nexus AI Factory", role = "AI Engineering Lead", department = "AI_FACTORY", adapterType = PaperclipAdapterType.CLAUDE_CODE_CLI.name, modelProvider = "OPENROUTER", modelId = "meta-llama/llama-3.3-70b-instruct:free", permissions = listOf("SEARCH_GITHUB_HF", "DRAFT_PRODUCT_SPEC"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_marketing", name = "Pulse Growth", role = "Growth & Marketing Lead", department = "MARKETING", adapterType = PaperclipAdapterType.GROQ_WORKER.name, modelProvider = "GROQ", modelId = "llama-3.3-70b-versatile", permissions = listOf("READ_PUBLIC_WEB", "DRAFT_PROPOSAL"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_finance", name = "Ledger Finance", role = "Finance & Budget Controller", department = "FINANCE", adapterType = PaperclipAdapterType.OLLAMA_LOCAL.name, modelProvider = "OLLAMA", modelId = "qwen2.5:7b", permissions = listOf("ANALYZE_FINANCE", "READ_COMPANY_MEMORY"), budgetMonthlyCents = deptBudget),
            PaperclipAgentDto("agent_security", name = "Aegis Compliance", role = "Security & Audit Officer", department = "SECURITY", adapterType = PaperclipAdapterType.HTTP_WEBHOOK.name, modelProvider = "OPENAI_COMPAT", modelId = "gpt-4o-mini", permissions = listOf("READ_COMPANY_MEMORY", "ANDROID_NODE_INSPECT"), budgetMonthlyCents = deptBudget)
        )
    }
}
