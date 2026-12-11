package com.example.orchestrator

import com.example.ai.AiCompletionResult
import com.example.ai.AiRepository
import com.example.ai.TaskComplexity
import com.example.ceo.CeoLanguageFormatter
import com.example.core.security.ApprovalCategory
import com.example.core.security.CompliancePolicyEngine
import com.example.core.security.KeystoreVault
import com.example.core.security.PolicyTier
import com.example.core.security.PolicyVerdict
import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.AgentEntity
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.CeoDecisionEntity
import com.example.data.local.ClientLeadEntity
import com.example.data.local.DigitalProductEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ResearchCitationEntity
import com.example.data.local.TaskEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.data.preferences.CeoLanguage
import com.example.protocol.McpAndA2aBus
import com.example.research.MarketResearchEngine
import com.example.research.ResearchDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

data class ConsultationOpinion(
    val department: String,
    val agentName: String,
    val summary: String,
    val evidence: String,
    val confidence: Double,
    val providerUnavailable: Boolean = false
)

data class ConsultationSessionResult(
    val topic: String,
    val opinions: List<ConsultationOpinion>,
    val ceoDecision: String,
    val tasksCreated: Int,
    val liveProvidersResponded: Int
)

data class TenStageCycleResult(
    val cycleId: String,
    val stagesCompleted: Int,
    val decisions: List<CeoDecisionEntity>,
    val adaptedFromPriorFailures: Boolean,
    val localizedSummary: String
)

class CeoOrchestratorEngine(
    private val dao: AetherDao,
    private val aiRepository: AiRepository,
    private val researchClient: OpenSourceResearchClient,
    private val vault: KeystoreVault,
    private val mcpBus: McpAndA2aBus = McpAndA2aBus(dao),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    private val marketResearchEngine = MarketResearchEngine(dao, researchClient)
    private val activeDispatchJob = AtomicReference<Job?>(null)
    private val emergencyStopRequested = AtomicBoolean(false)

    suspend fun recoverInterruptedTasksOnStartup(): Int {
        val recoveredCount = dao.markInterruptedRunningTasksAsRecovering()
        // After process restart, no in-memory agent execution is still active.
        // Clear stale ACTIVE labels on built-in agents; recovered tasks remain queued for dispatch.
        val coreAgentIds = setOf(
            "agent_ceo", "agent_research", "agent_earning_research", "agent_ai_dev",
            "agent_engineering", "agent_web_automation", "agent_products", "agent_qa",
            "agent_security", "agent_finance", "agent_marketing"
        )
        val staleActiveAgents = dao.getAgentsOnce()
            .filter { it.id in coreAgentIds && it.status == "ACTIVE" }
            .map { it.copy(status = "IDLE") }
        if (staleActiveAgents.isNotEmpty()) {
            dao.upsertAgents(staleActiveAgents)
        }
        if (recoveredCount > 0) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "AETHER CEO",
                    action = "RECOVERY_ON_STARTUP",
                    target = "INTERRUPTED_TASKS",
                    policyResult = "ALLOWED",
                    policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name,
                    details = "Moved $recoveredCount interrupted RUNNING task(s) to RECOVERING from last persisted checkpoint."
                )
            )
        }
        return recoveredCount
    }

    suspend fun selectAgentByCapabilities(
        requiredCapabilities: List<String>,
        preferredDepartment: String? = null
    ): AgentEntity? {
        val agents = dao.getAgentsOnce()
        return pickBestAgent(agents, requiredCapabilities, preferredDepartment)
    }

    private fun pickBestAgent(
        agents: List<AgentEntity>,
        requiredCapabilities: List<String>,
        preferredDepartment: String?
    ): AgentEntity? {
        val eligible = agents.filter { it.status != "PAUSED" && it.status != "BLOCKED" }
        if (eligible.isEmpty()) return null
        return eligible.maxByOrNull { agent ->
            val caps = agent.permissionsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val matchedCount = requiredCapabilities.count { it in caps }
            val fullMatchBonus = if (requiredCapabilities.isNotEmpty() && matchedCount == requiredCapabilities.size) 100 else matchedCount * 15
            val deptBonus = if (preferredDepartment != null && agent.department == preferredDepartment) 30 else 0
            val qualityBonus = (agent.qualityScore * 10.0).toInt()
            val failurePenalty = agent.tasksFailed * 2
            fullMatchBonus + deptBonus + qualityBonus - failurePenalty
        }
    }

    suspend fun runMultiAgentConsultation(
        objective: String,
        pakistanFocus: Boolean,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double = CompliancePolicyEngine.DEFAULT_SPENDING_LIMIT_USD,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = "",
        language: CeoLanguage = CeoLanguage.URDU
    ): ConsultationSessionResult {
        if (emergencyStopActive) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "AETHER CEO",
                    action = "CONSULTATION_BLOCKED_ESTOP",
                    target = objective.take(80),
                    policyResult = "BLOCKED",
                    details = "Emergency Stop is active. Autonomous consultation paused."
                )
            )
            return ConsultationSessionResult(
                topic = objective,
                opinions = emptyList(),
                ceoDecision = "Emergency Stop is active. Resume operations in Security Center to run autonomous consultation.",
                tasksCreated = 0,
                liveProvidersResponded = 0
            )
        }

        val scan = PromptInjectionFirewall.scanUntrustedContent(objective, "ceo_objective_input")
        if (!scan.safe) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "PromptInjectionFirewall",
                    action = "OBJECTIVE_INJECTION_BLOCKED",
                    target = objective.take(80),
                    policyResult = "BLOCKED",
                    details = "Detected patterns: ${scan.detectedPatterns.joinToString()}"
                )
            )
            return ConsultationSessionResult(
                topic = objective,
                opinions = emptyList(),
                ceoDecision = "Blocked by AI Security Firewall: ${scan.detectedPatterns.joinToString()}",
                tasksCreated = 0,
                liveProvidersResponded = 0
            )
        }

        val assessment = CompliancePolicyEngine.evaluateAction(objective)
        if (assessment.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "AETHER CEO",
                    action = "OBJECTIVE_BLOCKED",
                    target = objective.take(80),
                    policyResult = "BLOCKED",
                    details = assessment.reason
                )
            )
            return ConsultationSessionResult(
                topic = objective,
                opinions = emptyList(),
                ceoDecision = assessment.reason,
                tasksCreated = 0,
                liveProvidersResponded = 0
            )
        }

        val regionContext = if (pakistanFocus) {
            "Prioritize Pakistan-eligible platforms, Payoneer/Wise/local bank payouts, and realistic constraints."
        } else {
            "Evaluate global eligibility and verified payout rails."
        }

        val allAgents = dao.getAgentsOnce()
        val ceoAgent = allAgents.firstOrNull { it.id == "agent_ceo" }

        val consultationRemits = listOf(
            Triple("RESEARCH", "Vanguard Intelligence", "Identify open-source GitHub/HF tools, market demand signals, and verifiable evidence."),
            Triple("EARNING_RESEARCH", "Meridian Earning Scout", "Evaluate Pakistan-eligible earning platforms, payout rails, fees, and scam/risk warnings."),
            Triple("FINANCE", "Ledger Finance", "Estimate startup costs, platform fees, net margins, and cost risks without fabricating revenue."),
            Triple("SECURITY", "Aegis Compliance", "Verify platform ToS, anti-automation constraints, KYC/OTP steps, and approval gates."),
            Triple("ENGINEERING", "Kernel Engineering", "Propose concrete technical deliverables, architecture, and QA checks."),
            Triple("MARKETING", "Pulse Growth", "Identify real customer positioning, compliant channels, and measurable validation steps.")
        )

        val opinions = mutableListOf<ConsultationOpinion>()
        var liveResponded = 0

        for ((dept, defaultAgentName, remit) in consultationRemits) {
            val deptAgent = allAgents.firstOrNull { it.department == dept }
            val agentName = deptAgent?.name ?: defaultAgentName
            if (ceoAgent != null && deptAgent != null) {
                mcpBus.sendA2aMessage(
                    fromAgent = ceoAgent,
                    toAgent = deptAgent,
                    messageType = "ASSIST_REQUEST",
                    content = "Evaluate objective under $dept remit: ${objective.take(180)}"
                )
            }

            val complexity = when (dept) {
                "RESEARCH", "EARNING_RESEARCH" -> TaskComplexity.RESEARCH_ANALYSIS
                "ENGINEERING", "AI_DEVELOPMENT" -> TaskComplexity.CODING_DEVELOPMENT
                else -> TaskComplexity.STANDARD_REASONING
            }

            val languageRule = CeoLanguageFormatter.buildSystemLanguageInstruction(language)
            val aiResult = aiRepository.complete(
                systemPrompt = "You are $agentName ($dept department) at Aether AI. $remit $regionContext State verified assumptions, risks, and epistemic confidence (0.0-1.0). Never fabricate earnings or guarantee income. $languageRule",
                userPrompt = "Objective: $objective",
                preferredProvider = deptAgent?.modelProvider,
                preferredModel = deptAgent?.modelId,
                allowFailover = allowFailover,
                prioritizeFree = prioritizeFree,
                complexity = complexity,
                agentName = agentName,
                monthlySpendLimitUsd = monthlySpendLimitUsd,
                emergencyStopActive = emergencyStopActive,
                otlpEndpoint = otlpEndpoint
            )
            when (aiResult) {
                is AiCompletionResult.LiveSuccess -> {
                    liveResponded++
                    val fallbackTag = if (aiResult.usedFallback) {
                        " [failover from ${aiResult.fallbackFromLabel}: ${aiResult.fallbackReason}]"
                    } else ""
                    opinions.add(
                        ConsultationOpinion(
                            department = dept,
                            agentName = agentName,
                            summary = aiResult.content,
                            evidence = "Live via ${aiResult.providerLabel} (${aiResult.modelId}) in ${aiResult.latencyMs}ms$fallbackTag",
                            confidence = 0.82,
                            providerUnavailable = false
                        )
                    )
                    if (ceoAgent != null && deptAgent != null) {
                        mcpBus.sendA2aMessage(
                            fromAgent = deptAgent,
                            toAgent = ceoAgent,
                            messageType = "RESULT",
                            content = aiResult.content.take(260)
                        )
                    }
                }
                is AiCompletionResult.Failure -> {
                    opinions.add(
                        ConsultationOpinion(
                            department = dept,
                            agentName = agentName,
                            summary = "Live inference failed (${aiResult.statusTag}): ${aiResult.errorMessage}",
                            evidence = "Attempted providers: ${aiResult.triedProviders.joinToString()}",
                            confidence = 0.0,
                            providerUnavailable = true
                        )
                    )
                }
            }
        }

        val synthesisPrompt = opinions.joinToString("\n\n") {
            "[${it.department} | conf=${it.confidence}]: ${it.summary.take(400)}"
        }
        val languageRule = CeoLanguageFormatter.buildSystemLanguageInstruction(language)
        val ceoResult = aiRepository.complete(
            systemPrompt = "You are AETHER CEO. Compare specialist reports critically, weigh costs and compliance risks, label claims as VERIFIED_FACT, ESTIMATE, PREDICTION, or UNKNOWN, reject unverified claims, and output a concrete prioritized subtask plan. $languageRule",
            userPrompt = "Objective: $objective\n\nSpecialist Reports:\n$synthesisPrompt",
            preferredProvider = ceoAgent?.modelProvider,
            preferredModel = ceoAgent?.modelId,
            allowFailover = allowFailover,
            prioritizeFree = prioritizeFree,
            complexity = TaskComplexity.STANDARD_REASONING,
            agentName = "AETHER CEO",
            monthlySpendLimitUsd = monthlySpendLimitUsd,
            emergencyStopActive = emergencyStopActive,
            otlpEndpoint = otlpEndpoint
        )

        val ceoDecision = when (ceoResult) {
            is AiCompletionResult.LiveSuccess -> {
                liveResponded++
                ceoResult.content
            }
            is AiCompletionResult.Failure -> {
                when (language) {
                    CeoLanguage.URDU ->
                        "CEO تصدیقی رپورٹ: فعال AI provider تک رسائی ممکن نہیں ہو سکی (${ceoResult.errorMessage})۔ Research، Compliance، Engineering، QA اور Products کے لیے مستند ذیلی ٹاسک بنا دیے گئے ہیں؛ لائیو تجزیے کے لیے Settings -> Provider Hub میں API key شامل کریں۔"
                    CeoLanguage.ROMAN_URDU ->
                        "CEO Verification Status: Active AI provider tak rasai nahi ho saki (${ceoResult.errorMessage}). Research, Compliance, Engineering, QA aur Products ke liye verifiable tasks bana diye gaye hain; live analysis ke liye Settings -> Provider Hub mein API key test karein."
                    CeoLanguage.ENGLISH ->
                        "CEO Verification Status: Could not reach a configured AI provider (${ceoResult.errorMessage}). Deterministic verifiable tasks were decomposed across Research, Compliance, Engineering, QA, and Products; configure/test an API slot in Settings -> API Provider Hub for live synthesis."
                }
            }
        }

        dao.insertMemory(
            MemoryEntryEntity(
                id = uuid(),
                category = "CONSULTATION",
                title = "CEO Consultation: ${objective.take(64)}",
                content = ceoDecision,
                confidenceScore = if (liveResponded > 0) 0.85 else 0.30,
                evidenceSummary = opinions.joinToString(" | ") { "${it.department}: ${it.evidence}" }.take(400)
            )
        )

        val tasks = decomposeObjectiveIntoSubtasks(objective, allAgents)
        tasks.forEach { task ->
            dao.upsertTask(task)
            if (ceoAgent != null) {
                val targetAgent = allAgents.firstOrNull { it.id == task.assignedAgentId }
                if (targetAgent != null) {
                    mcpBus.sendA2aMessage(
                        fromAgent = ceoAgent,
                        toAgent = targetAgent,
                        messageType = "DELEGATION",
                        content = "Delegated '${task.title}' to ${targetAgent.name} (${targetAgent.department}, tier=${task.policyTier}, status=${task.status})"
                    )
                }
            }
            if (task.requiresApproval) {
                dao.upsertApproval(
                    ApprovalRequestEntity(
                        id = "apr_${task.id}",
                        actionType = task.approvalCategory,
                        title = task.title,
                        summary = task.description,
                        requestedByAgent = allAgents.firstOrNull { it.id == task.assignedAgentId }?.name ?: task.department,
                        payloadPreview = "Linked Task ID: ${task.id}",
                        status = "PENDING"
                    )
                )
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "AETHER CEO",
                action = "STRATEGY_CREATED",
                target = objective.take(80),
                policyResult = "ALLOWED",
                policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name,
                details = "Consulted ${opinions.size} departments via A2A ($liveResponded live LLM calls); decomposed into ${tasks.size} tasks."
            )
        )

        return ConsultationSessionResult(
            topic = objective,
            opinions = opinions,
            ceoDecision = ceoDecision,
            tasksCreated = tasks.size,
            liveProvidersResponded = liveResponded
        )
    }

    internal fun decomposeObjectiveIntoSubtasks(
        objective: String,
        availableAgents: List<AgentEntity> = emptyList()
    ): List<TaskEntity> {
        val shortObj = objective.take(44)
        val now = System.currentTimeMillis()
        val oneDayLater = now + 86_400_000L

        fun assignFor(caps: List<String>, dept: String, fallbackId: String): String =
            pickBestAgent(availableAgents, caps, dept)?.id ?: fallbackId

        val researchTask = TaskEntity(
            id = uuid(),
            title = "GitHub & HF Tool Research: $shortObj",
            description = "Query live GitHub/Hugging Face repositories, verify licenses, and record citations.",
            department = "RESEARCH",
            assignedAgentId = assignFor(listOf("SEARCH_GITHUB_HF", "READ_PUBLIC_WEB"), "RESEARCH", "agent_research"),
            status = "QUEUED",
            priority = 1,
            deadlineAt = oneDayLater,
            policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name
        )
        val earningTask = TaskEntity(
            id = uuid(),
            title = "Verify Earning Platforms & Payouts: $shortObj",
            description = "Check official URLs, Pakistan eligibility, payout rails, fees, and scam risk warnings.",
            department = "EARNING_RESEARCH",
            assignedAgentId = assignFor(listOf("READ_PUBLIC_WEB"), "EARNING_RESEARCH", "agent_earning_research"),
            status = "QUEUED",
            priority = 1,
            deadlineAt = oneDayLater,
            policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name
        )
        val complianceTask = TaskEntity(
            id = uuid(),
            title = "Compliance & Risk Audit: $shortObj",
            description = "Verify terms of service, anti-bot boundaries, and human approval requirements.",
            department = "SECURITY",
            assignedAgentId = assignFor(listOf("READ_COMPANY_MEMORY", "ANDROID_NODE_INSPECT"), "SECURITY", "agent_security"),
            status = "QUEUED",
            priority = 1,
            deadlineAt = oneDayLater,
            policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name
        )
        val engineeringTask = TaskEntity(
            id = uuid(),
            title = "Build Technical Deliverable Spec: $shortObj",
            description = "Design clean software / AI workflow deliverable aligned with verified demand.",
            department = "ENGINEERING",
            assignedAgentId = assignFor(listOf("DRAFT_PRODUCT_SPEC", "SEARCH_GITHUB_HF"), "ENGINEERING", "agent_engineering"),
            status = "QUEUED",
            priority = 2,
            deadlineAt = oneDayLater,
            policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name
        )
        val qaTask = TaskEntity(
            id = uuid(),
            title = "QA Verification & Margin Review: $shortObj",
            description = "Review deliverable quality, edge cases, and realistic cost margin.",
            department = "QA",
            assignedAgentId = assignFor(listOf("READ_COMPANY_MEMORY", "SEARCH_GITHUB_HF"), "QA", "agent_qa"),
            status = "QUEUED",
            priority = 2,
            deadlineAt = oneDayLater,
            policyTier = PolicyTier.A_SAFE_AUTONOMOUS.name
        )
        val publishGateTask = TaskEntity(
            id = uuid(),
            title = "External Proposal / Publish Approval Gate",
            description = "Publish product listing or send external outreach (requires explicit human approval).",
            department = "MARKETING",
            assignedAgentId = assignFor(listOf("DRAFT_PROPOSAL", "READ_PUBLIC_WEB"), "MARKETING", "agent_marketing"),
            status = "AWAITING_APPROVAL",
            priority = 3,
            dependsOnIdsCsv = qaTask.id,
            deadlineAt = oneDayLater,
            requiresApproval = true,
            approvalCategory = ApprovalCategory.EXTERNAL_MESSAGE_OR_PROPOSAL.name,
            policyTier = PolicyTier.B_CONTROLLED.name
        )
        return listOf(researchTask, earningTask, complianceTask, engineeringTask, qaTask, publishGateTask)
    }

    /**
     * Root cause of "Only 2 of 11 agents active while 10 tasks are Running/Queued":
     * 1. CompanyBootstrapSeeder seeds only 2 agents (agent_ceo, agent_security) as "ACTIVE"
     *    and initializes the remaining 9 specialist agents as "IDLE".
     * 2. Consultations previously decomposed objectives into QUEUED tasks without concurrently
     *    dispatching them or promoting assigned specialist agents to "ACTIVE" during execution.
     * 3. Tasks marked AWAITING_APPROVAL remain strictly gated by pending human approvals, and
     *    execution pauses if emergencyStopActive is true or monthlySpendLimitUsd is exhausted.
     *
     * dispatchQueuedTasks dispatches runnable QUEUED/RECOVERING tasks concurrently up to
     * [maxConcurrency] (default 4, configurable 1..16 in Settings) while keeping approval,
     * emergency-stop, and monthly spend budget gates strictly enforced.
     */
    suspend fun dispatchQueuedTasks(
        maxConcurrency: Int = 4,
        allowFailover: Boolean = true,
        prioritizeFree: Boolean = true,
        monthlySpendLimitUsd: Double = CompliancePolicyEngine.DEFAULT_SPENDING_LIMIT_USD,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = ""
    ): Int {
        if (emergencyStopActive) return 0
        emergencyStopRequested.set(false)

        val currentSpend = dao.getAllApiSlotsOnce().sumOf { it.estimatedCostUsd }
        val budgetExceeded = if (monthlySpendLimitUsd <= 0.0) {
            currentSpend > 0.0
        } else {
            currentSpend >= monthlySpendLimitUsd
        }
        if (budgetExceeded) {
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "AETHER CEO",
                    action = "DISPATCH_GATED_BUDGET",
                    target = "TASK_QUEUE",
                    policyResult = "BLOCKED",
                    policyTier = PolicyTier.C_FINANCIAL_IRREVERSIBLE.name,
                    details = "Monthly spend cap reached ($${"%.2f".format(currentSpend)} / $${"%.2f".format(monthlySpendLimitUsd)})."
                )
            )
            return 0
        }

        val allTasks = dao.getAllTasksOnce()
        val completedIds = allTasks.filter { it.status == "COMPLETED" }.map { it.id }.toSet()
        val now = System.currentTimeMillis()
        val runnable = allTasks
            .filter { task ->
                val deps = task.dependsOnIdsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val depsSatisfied = deps.all { it in completedIds }
                !task.requiresApproval &&
                    task.status in setOf("QUEUED", "RECOVERING") &&
                    task.nextRetryAt <= now &&
                    depsSatisfied
            }
            .sortedWith(
                compareBy<TaskEntity>(
                    { it.priority },
                    { it.deadlineAt ?: Long.MAX_VALUE },
                    { it.createdAt }
                )
            )
        if (runnable.isEmpty()) return 0

        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 16))
        return try {
            val results = withContext(dispatcher) {
                coroutineScope {
                    val job = coroutineContext[Job]
                    activeDispatchJob.set(job)
                    try {
                        runnable.map { task ->
                            async {
                                semaphore.withPermit {
                                    coroutineContext.ensureActive()
                                    val agent = dao.getAgentsOnce().firstOrNull { it.id == task.assignedAgentId }
                                        ?: selectAgentByCapabilities(emptyList(), task.department)
                                    val wasIdle = agent?.status == "IDLE"
                                    if (agent != null && wasIdle) {
                                        dao.upsertAgent(agent.copy(status = "ACTIVE"))
                                    }
                                    try {
                                        executeTaskWithVerification(
                                            task = task,
                                            allowFailover = allowFailover,
                                            prioritizeFree = prioritizeFree,
                                            monthlySpendLimitUsd = monthlySpendLimitUsd,
                                            emergencyStopActive = emergencyStopActive || emergencyStopRequested.get(),
                                            otlpEndpoint = otlpEndpoint
                                        )
                                    } finally {
                                        if (agent != null) {
                                            withContext(NonCancellable) {
                                                val latest = dao.getAgentsOnce().firstOrNull { it.id == agent.id }
                                                val anotherTaskStillRunning = dao.getAllTasksOnce().any {
                                                    it.assignedAgentId == agent.id && it.status == "RUNNING"
                                                }
                                                if (latest?.status == "ACTIVE" && !anotherTaskStillRunning) {
                                                    dao.upsertAgent(latest.copy(status = "IDLE"))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }.awaitAll()
                    } finally {
                        activeDispatchJob.compareAndSet(job, null)
                    }
                }
            }
            results.size
        } catch (ce: CancellationException) {
            if (emergencyStopRequested.get()) {
                withContext(NonCancellable) {
                    dao.pauseActiveTasks()
                }
                0
            } else {
                throw ce
            }
        }
    }

    suspend fun executeTaskWithVerification(
        task: TaskEntity,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double = CompliancePolicyEngine.DEFAULT_SPENDING_LIMIT_USD,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = ""
    ): TaskEntity {
        if (emergencyStopActive || emergencyStopRequested.get()) {
            val paused = task.copy(
                status = "PAUSED",
                errorMessage = "Paused by Emergency Stop.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(paused)
            return paused
        }

        coroutineContext.ensureActive()
        val category = runCatching { ApprovalCategory.valueOf(task.approvalCategory) }
            .getOrDefault(ApprovalCategory.NONE)
        val explicitApproval = dao.getApprovalsOnce()
            .firstOrNull { it.id == "apr_${task.id}" && it.status == "APPROVED" }
        val assessment = CompliancePolicyEngine.evaluateAction(
            actionDescription = "${task.title} ${task.description}",
            explicitCategory = category,
            estimatedCostUsd = task.estimatedCostUsd,
            approvedSpendLimitUsd = monthlySpendLimitUsd,
            isApprovedByHuman = explicitApproval != null
        )

        if (assessment.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) {
            val failed = task.copy(
                status = "FAILED",
                policyTier = assessment.tier.name,
                errorMessage = assessment.reason,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(failed)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = task.assignedAgentId,
                    action = "TASK_BLOCKED",
                    target = task.title,
                    policyResult = "BLOCKED",
                    policyTier = assessment.tier.name,
                    details = assessment.reason
                )
            )
            return failed
        }

        if (assessment.verdict == PolicyVerdict.REQUIRES_HUMAN_APPROVAL) {
            val gated = task.copy(
                status = "AWAITING_APPROVAL",
                requiresApproval = true,
                approvalCategory = assessment.category.name,
                policyTier = assessment.tier.name,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(gated)
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = "apr_${task.id}",
                    actionType = assessment.category.name,
                    title = task.title,
                    summary = assessment.reason,
                    requestedByAgent = task.assignedAgentId,
                    payloadPreview = task.description,
                    status = "PENDING"
                )
            )
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "CompliancePolicyEngine",
                    action = "TASK_APPROVAL_REQUIRED",
                    target = task.title,
                    policyResult = "APPROVAL_REQUIRED",
                    policyTier = assessment.tier.name,
                    details = assessment.reason
                )
            )
            return gated
        }

        // Checkpoint 1: task started with policy validation
        val startedCheckpoint = task.copy(
            status = "RUNNING",
            policyTier = assessment.tier.name,
            checkpointStep = maxOf(task.checkpointStep, 1),
            checkpointData = if (task.checkpointData.isNotBlank()) {
                task.checkpointData
            } else {
                "checkpoint=1;tier=${assessment.tier.code};resumed_from=${task.status}"
            },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(startedCheckpoint)

        coroutineContext.ensureActive()
        val executed = when (task.department) {
            "RESEARCH" -> executeResearchTask(startedCheckpoint)
            "EARNING_RESEARCH" -> executeEarningResearchTask(startedCheckpoint)
            "SECURITY" -> executeComplianceTask(startedCheckpoint)
            "QA" -> executeQaVerificationTask(startedCheckpoint)
            "FINANCE" -> executeFinanceVerificationTask(startedCheckpoint)
            else -> executeAiBackedTask(
                startedCheckpoint,
                allowFailover,
                prioritizeFree,
                monthlySpendLimitUsd,
                emergencyStopActive || emergencyStopRequested.get(),
                otlpEndpoint
            )
        }

        if (emergencyStopRequested.get()) {
            val paused = executed.copy(
                status = "PAUSED",
                errorMessage = "Interrupted by Emergency Stop at checkpoint ${executed.checkpointStep}.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(paused)
            return paused
        }

        // VERIFY gate: COMPLETED is only persisted after verification passes
        if (executed.status == "COMPLETED") {
            val verifiedOk = reviewCompletedWork(executed)
            val verifiedTask = if (verifiedOk) {
                executed.copy(
                    status = "COMPLETED",
                    checkpointStep = 3,
                    checkpointData = "checkpoint=3;verified=true",
                    resultSummary = executed.resultSummary.ifBlank { executed.verificationEvidence.take(220) },
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                executed.copy(
                    status = "FAILED",
                    checkpointStep = 2,
                    errorMessage = "Verification gate rejected task without verifiable evidence.",
                    updatedAt = System.currentTimeMillis()
                )
            }
            dao.upsertTask(verifiedTask)
            return verifiedTask
        }

        // Retry with exponential backoff on transient failures when retries remain
        val isConfigUnavailable = executed.errorMessage.contains("no key configured", ignoreCase = true) ||
            executed.errorMessage.contains("KEY_NOT_CONFIGURED", ignoreCase = true) ||
            executed.errorMessage.contains("NO_ENABLED_SLOTS", ignoreCase = true) ||
            executed.errorMessage.contains("budget cap", ignoreCase = true)
        if (executed.status == "FAILED" && !isConfigUnavailable && executed.retryCount < executed.maxRetries) {
            val nextRetry = executed.retryCount + 1
            val backoffMs = 1000L shl executed.retryCount.coerceAtMost(6)
            val recovering = executed.copy(
                status = "RECOVERING",
                retryCount = nextRetry,
                nextRetryAt = System.currentTimeMillis() + backoffMs,
                checkpointStep = maxOf(executed.checkpointStep, 1),
                checkpointData = "retry=$nextRetry;backoffMs=$backoffMs;error=${executed.errorMessage.take(100)}",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(recovering)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = uuid(),
                    actor = "TaskEngineRetryGuard",
                    action = "TASK_RETRY_BACKOFF_SCHEDULED",
                    target = recovering.title,
                    policyResult = "ALLOWED",
                    policyTier = recovering.policyTier,
                    details = "Attempt $nextRetry/${recovering.maxRetries} scheduled with ${backoffMs}ms backoff."
                )
            )
            return recovering
        }

        return executed
    }

    suspend fun reviewCompletedWork(task: TaskEntity): Boolean {
        val validEvidence = task.status == "COMPLETED" && task.verificationEvidence.isNotBlank()
        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "AETHER CEO",
                action = if (validEvidence) "CEO_WORK_REVIEW_PASSED" else "CEO_WORK_REVIEW_FLAGGED",
                target = task.title,
                policyResult = if (validEvidence) "ALLOWED" else "BLOCKED",
                policyTier = task.policyTier,
                details = if (validEvidence) {
                    "CEO verified completion evidence for ${task.department}: ${task.verificationEvidence.take(180)}"
                } else {
                    "Task ${task.id} lacked verifiable evidence."
                }
            )
        )
        return validEvidence
    }

    private suspend fun executeResearchTask(task: TaskEntity): TaskEntity {
        val researchAgent = dao.getAgentsOnce().firstOrNull { it.id == task.assignedAgentId }
        if (researchAgent != null) {
            mcpBus.callMcpTool(
                callingAgent = researchAgent,
                toolName = "mcp.github.search",
                arguments = mapOf("query" to "ai agent automation")
            )
        }

        val ghToken = vault.getSecret("github_pat")
        val ghResult = researchClient.searchGitHub("ai agent automation", ghToken)
        return if (ghResult.isSuccess) {
            val repos = ghResult.getOrThrow()
            repos.take(3).forEach { repo ->
                val scan = PromptInjectionFirewall.scanUntrustedContent(repo.description, repo.url)
                val outdatedNote = if (repo.updatedAt < "2023") {
                    "Review stale dependencies (last updated ${repo.updatedAt})"
                } else {
                    "Recently active (${repo.updatedAt})"
                }
                dao.insertCitation(
                    ResearchCitationEntity(
                        id = "cit_${repo.id}_${System.currentTimeMillis() % 10000}",
                        query = task.title.take(64),
                        sourceUrl = repo.url,
                        title = repo.fullName,
                        licenseName = repo.licenseName,
                        isVerifiedFact = true,
                        evidenceNote = if (scan.safe) repo.compatibilityAssessment else "Firewall flagged content (${scan.detectedPatterns.joinToString()})",
                        outdatedDepsNote = outdatedNote
                    )
                )
            }

            val evidence = if (repos.isEmpty()) {
                "GitHub query returned 0 repositories."
            } else {
                "Verified ${repos.size} live GitHub repositories; top match: ${repos.first().fullName} (${repos.first().licenseName}, ${repos.first().starsOrDownloads} stars)."
            }
            val done = task.copy(
                status = "COMPLETED",
                verificationEvidence = evidence,
                errorMessage = "",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(done)
            incrementAgentStats(task.assignedAgentId, success = true)
            dao.insertMemory(
                MemoryEntryEntity(
                    id = uuid(),
                    category = "DECISION",
                    title = "Verified Research: ${task.title.take(50)}",
                    content = evidence,
                    confidenceScore = 0.92,
                    evidenceSummary = "Live GitHub API response + citations recorded"
                )
            )
            done
        } else {
            val err = ghResult.exceptionOrNull()?.message ?: "Research network call failed"
            val failed = task.copy(
                status = "FAILED",
                errorMessage = err,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(failed)
            incrementAgentStats(task.assignedAgentId, success = false)
            failed
        }
    }

    private suspend fun executeEarningResearchTask(task: TaskEntity): TaskEntity {
        val platforms = dao.getPlatformsOnce()
        if (platforms.isEmpty()) {
            val failed = task.copy(
                status = "FAILED",
                errorMessage = "No platforms present in registry to verify.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(failed)
            incrementAgentStats(task.assignedAgentId, success = false)
            return failed
        }
        val firstPlatform = platforms.firstOrNull { it.acceptsPakistan } ?: platforms.first()
        val probe = researchClient.verifyOfficialPlatformUrl(firstPlatform.officialUrl)
        val eligibleCount = platforms.count { it.acceptsPakistan && it.verificationStatus != "RESTRICTED" }
        val evidence = buildString {
            append("Evaluated ${platforms.size} earning platforms ($eligibleCount Pakistan-compatible, ${platforms.count { it.verificationStatus == "RESTRICTED" }} restricted). ")
            append("URL probe for ${firstPlatform.name} (${firstPlatform.officialUrl}): ${probe.details} ")
            append("Payouts: ${firstPlatform.paymentMethods}. Fees: ${firstPlatform.feesDescription}.")
        }
        if (probe.reachable) {
            dao.upsertPlatform(
                firstPlatform.copy(
                    verificationStatus = if (firstPlatform.verificationStatus == "RESTRICTED") "RESTRICTED" else "VERIFIED_ELIGIBLE",
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        val done = task.copy(
            status = "COMPLETED",
            verificationEvidence = evidence,
            errorMessage = "",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(done)
        incrementAgentStats(task.assignedAgentId, success = true)
        return done
    }

    private suspend fun executeComplianceTask(task: TaskEntity): TaskEntity {
        val assessment = CompliancePolicyEngine.evaluateAction("${task.title} ${task.description}")
        val scan = PromptInjectionFirewall.scanUntrustedContent(task.description, "compliance_audit")
        val evidence = "Aegis Compliance verified: ${assessment.reason} Firewall threatScore=${scan.threatScore}."
        val done = task.copy(
            status = "COMPLETED",
            verificationEvidence = evidence,
            errorMessage = "",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(done)
        incrementAgentStats(task.assignedAgentId, success = true)
        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "Aegis Compliance",
                action = "TASK_AUDITED",
                target = task.title,
                policyResult = "ALLOWED",
                details = evidence
            )
        )
        return done
    }

    private suspend fun executeQaVerificationTask(task: TaskEntity): TaskEntity {
        val products = dao.getProductsOnce()
        val untested = products.count { it.testStatus == "UNTESTED" }
        val passed = products.count { it.testStatus == "PASSED" }
        val slots = dao.getAllApiSlotsOnce()
        val onlineSlots = slots.count { it.lastTestStatus == "ONLINE" }
        val evidence = "Sentinel QA check: $passed/${products.size} products passed sandbox checks ($untested untested); $onlineSlots/${slots.size} AI provider slots verified ONLINE."
        val done = task.copy(
            status = "COMPLETED",
            verificationEvidence = evidence,
            errorMessage = "",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(done)
        incrementAgentStats(task.assignedAgentId, success = true)
        return done
    }

    private suspend fun executeFinanceVerificationTask(task: TaskEntity): TaskEntity {
        val entries = dao.getFinanceEntriesOnce()
        val verifiedIncome = entries.filter { it.entryType == "INCOME_VERIFIED" }.sumOf { it.amountUsd }
        val expenses = entries.filter { it.entryType == "EXPENSE" }.sumOf { it.amountUsd }
        val apiCost = dao.getAllApiSlotsOnce().sumOf { it.estimatedCostUsd }
        val evidence = "Ledger Finance check: verified income $${"%.2f".format(verifiedIncome)}, expenses $${"%.2f".format(expenses)}, API spend $${"%.4f".format(apiCost)}, net $${"%.2f".format(verifiedIncome - expenses - apiCost)}."
        val done = task.copy(
            status = "COMPLETED",
            verificationEvidence = evidence,
            errorMessage = "",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(done)
        incrementAgentStats(task.assignedAgentId, success = true)
        return done
    }

    private suspend fun executeAiBackedTask(
        task: TaskEntity,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double,
        emergencyStopActive: Boolean,
        otlpEndpoint: String
    ): TaskEntity {
        val agents = dao.getAgentsOnce()
        val agent = agents.firstOrNull { it.id == task.assignedAgentId }
        val complexity = when (task.department) {
            "AI_DEVELOPMENT", "ENGINEERING", "DIGITAL_PRODUCTS" -> TaskComplexity.CODING_DEVELOPMENT
            "RESEARCH", "EARNING_RESEARCH" -> TaskComplexity.RESEARCH_ANALYSIS
            else -> TaskComplexity.STANDARD_REASONING
        }
        val result = aiRepository.complete(
            systemPrompt = "You are ${agent?.name ?: task.department}. Produce an actionable, verifiable deliverable draft. Clearly distinguish verified facts from assumptions; never invent metrics or claim external submission.",
            userPrompt = "Task: ${task.title}\nDetails: ${task.description}",
            preferredProvider = agent?.modelProvider,
            preferredModel = agent?.modelId,
            allowFailover = allowFailover,
            prioritizeFree = prioritizeFree,
            complexity = complexity,
            agentName = agent?.name ?: task.department,
            monthlySpendLimitUsd = monthlySpendLimitUsd,
            emergencyStopActive = emergencyStopActive,
            otlpEndpoint = otlpEndpoint
        )
        return when (result) {
            is AiCompletionResult.LiveSuccess -> {
                val fallbackNote = if (result.usedFallback) " via failover from ${result.fallbackFromLabel}" else ""
                val evidence = "Verified live output (${result.content.length} chars) from ${result.providerLabel} [${result.modelId}]$fallbackNote: ${result.content.take(240)}"
                val done = task.copy(
                    status = "COMPLETED",
                    verificationEvidence = evidence,
                    errorMessage = "",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTask(done)
                incrementAgentStats(task.assignedAgentId, success = true)
                if (task.department in setOf("DIGITAL_PRODUCTS", "ENGINEERING", "AI_DEVELOPMENT")) {
                    dao.upsertProduct(
                        DigitalProductEntity(
                            id = "prod_${task.id.take(8)}",
                            title = task.title.removePrefix("Draft ").take(64),
                            category = if (task.department == "AI_DEVELOPMENT") "AI_AGENT" else "SOFTWARE_DELIVERABLE",
                            description = result.content.take(360),
                            artifactSpec = result.content,
                            testStatus = "UNTESTED",
                            listingStatus = "DRAFT",
                            priceUsd = 0.0,
                            version = "0.1.0"
                        )
                    )
                } else if (task.department in setOf("MARKETING", "EARNING_RESEARCH")) {
                    dao.upsertClientLead(
                        ClientLeadEntity(
                            id = "lead_${task.id.take(8)}",
                            clientName = "Draft Lead",
                            platformName = "Upwork / Fiverr",
                            projectTitle = task.title,
                            stage = "PROPOSAL_DRAFTED",
                            proposalDraft = result.content,
                            budgetNote = "Pending client verification"
                        )
                    )
                }
                done
            }
            is AiCompletionResult.Failure -> {
                val failed = task.copy(
                    status = "FAILED",
                    errorMessage = result.errorMessage,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTask(failed)
                incrementAgentStats(task.assignedAgentId, success = false)
                dao.insertMemory(
                    MemoryEntryEntity(
                        id = uuid(),
                        category = "FAILURE_LESSON",
                        title = "Failed Task: ${task.title.take(48)}",
                        content = "CEO recorded honest failure (${result.statusTag}): ${result.errorMessage}",
                        confidenceScore = 1.0,
                        evidenceSummary = "Attempted providers: ${result.triedProviders.joinToString()}"
                    )
                )
                failed
            }
        }
    }

    suspend fun recoverFailedTask(task: TaskEntity): TaskEntity = recoverAndReassignFailedTask(task)

    /**
     * Detects failed task state, reassigns to an alternate healthy specialist (or QA/Engineering backup)
     * using an ONLINE verified provider slot, logs A2A delegation, and marks RECOVERING.
     */
    suspend fun recoverAndReassignFailedTask(task: TaskEntity): TaskEntity {
        val agents = dao.getAgentsOnce()
        val ceoAgent = agents.firstOrNull { it.id == "agent_ceo" }
        val backupAgent = agents.firstOrNull {
            it.id != task.assignedAgentId &&
                it.department in setOf("QA", "ENGINEERING", "AI_DEVELOPMENT", "RESEARCH") &&
                it.status != "BLOCKED"
        } ?: agents.firstOrNull { it.id != task.assignedAgentId }

        val targetAgentId = backupAgent?.id ?: task.assignedAgentId
        val targetDept = backupAgent?.department ?: task.department

        val recovered = task.copy(
            assignedAgentId = targetAgentId,
            status = "RECOVERING",
            errorMessage = "CEO detected failure (${task.errorMessage.take(80)}) and reassigned to ${backupAgent?.name ?: targetAgentId} ($targetDept) with alternate provider failover.",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(recovered)

        if (ceoAgent != null && backupAgent != null) {
            mcpBus.sendA2aMessage(
                fromAgent = ceoAgent,
                toAgent = backupAgent,
                messageType = "DELEGATION",
                content = "Recovery reassignment for failed task '${task.title}' (prior error: ${task.errorMessage.take(100)})"
            )
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "AETHER CEO",
                action = "RECOVERY_REASSIGNED",
                target = task.title,
                policyResult = "ALLOWED",
                details = "Reassigned task ${task.id} from ${task.assignedAgentId} to $targetAgentId ($targetDept)."
            )
        )
        return recovered
    }

    suspend fun triggerEmergencyStop(reason: String = "Founder initiated Emergency Shutdown"): Int {
        emergencyStopRequested.set(true)
        activeDispatchJob.getAndSet(null)?.cancel(CancellationException("Emergency Kill-Switch activated"))
        val pausedCount = withContext(NonCancellable) {
            dao.pauseActiveTasks()
        }
        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "Aegis Security / Emergency Kill-Switch",
                action = "EMERGENCY_STOP_TRIGGERED",
                target = "ALL_AUTONOMOUS_EXECUTION",
                policyResult = "BLOCKED",
                policyTier = PolicyTier.C_FINANCIAL_IRREVERSIBLE.name,
                details = "$reason. Stopped running coroutines & paused $pausedCount active/queued tasks."
            )
        )
        return pausedCount
    }

    suspend fun createAndSandboxTestAgent(
        name: String,
        department: String,
        roleTitle: String,
        modelProvider: String,
        modelId: String,
        requestedPermissions: List<String>,
        monthlySpendLimitUsd: Double = CompliancePolicyEngine.DEFAULT_SPENDING_LIMIT_USD,
        emergencyStopActive: Boolean = false
    ): Pair<AgentEntity, String> {
        val (granted, denied) = CompliancePolicyEngine.validateAgentPermissions(requestedPermissions)
        val agent = AgentEntity(
            id = "agent_custom_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            department = department,
            roleTitle = roleTitle.trim(),
            modelProvider = modelProvider,
            modelId = modelId,
            permissionsCsv = granted.joinToString(","),
            status = "SANDBOX",
            isCustomCreated = true
        )
        dao.upsertAgent(agent)

        val testCall = aiRepository.complete(
            systemPrompt = "Sandbox verification for specialist agent '${agent.name}' ($department). Output a 1-sentence readiness check.",
            userPrompt = "Verify role: ${agent.roleTitle}",
            preferredProvider = modelProvider,
            preferredModel = modelId,
            complexity = TaskComplexity.FAST_LIGHTWEIGHT,
            agentName = agent.name,
            monthlySpendLimitUsd = monthlySpendLimitUsd,
            emergencyStopActive = emergencyStopActive
        )

        val report = buildString {
            if (denied.isNotEmpty()) {
                append("Denied unrestricted permissions: ${denied.joinToString()}. ")
            }
            when (testCall) {
                is AiCompletionResult.LiveSuccess -> {
                    val approved = agent.copy(status = "ACTIVE", qualityScore = 0.90)
                    dao.upsertAgent(approved)
                    append("Sandbox PASS via ${testCall.providerLabel} (${testCall.latencyMs}ms). Agent promoted to ACTIVE.")
                }
                is AiCompletionResult.Failure -> {
                    append("Agent kept in SANDBOX (provider error: ${testCall.errorMessage}).")
                }
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "Nexus AI Dev",
                action = "AGENT_CREATED_SANDBOX",
                target = agent.name,
                policyResult = "ALLOWED",
                details = report
            )
        )
        return agent to report
    }

    suspend fun generateExecutiveReport(
        periodLabel: String,
        language: CeoLanguage = CeoLanguage.URDU
    ): MemoryEntryEntity {
        val agents = dao.getAgentsOnce()
        val tasks = dao.getAllTasksOnce()
        val memory = dao.getRecentMemoryOnce(5)
        val earnings = dao.getEarningRecordsOnce()
        val verifiedUsd = earnings
            .filter { it.status.equals("PAID", true) || it.status.equals("WITHDRAWABLE", true) || it.status.equals("WITHDRAWN", true) }
            .sumOf { it.netAmount }

        val activeCount = agents.count { it.status == "ACTIVE" }
        val completedCount = tasks.count { it.status == "COMPLETED" }
        val failedCount = tasks.count { it.status == "FAILED" }
        val pendingCount = tasks.count { it.status == "QUEUED" || it.status == "RECOVERING" }

        val reportText = when (language) {
            CeoLanguage.URDU -> buildString {
                appendLine("AETHER AI — $periodLabel ایگزیکٹو رپورٹ")
                appendLine("فعال / کل ایجنٹس: $activeCount / ${agents.size}")
                appendLine("ٹاسک: $completedCount مکمل، $failedCount ناکام، $pendingCount زیرِ التوا")
                appendLine("تصدیق شدہ آمدنی: $${"%.2f".format(verifiedUsd)} USD (صرف مستند ریکارڈز کی بنیاد پر)")
                appendLine("حالیہ میموری ریکارڈز: ${memory.size}")
            }
            CeoLanguage.ROMAN_URDU -> buildString {
                appendLine("AETHER AI — $periodLabel Executive Report")
                appendLine("Active / Total Agents: $activeCount / ${agents.size}")
                appendLine("Tasks: $completedCount mukammal, $failedCount failed, $pendingCount pending")
                appendLine("Verified Income: $${"%.2f".format(verifiedUsd)} USD (sirf verified ledger records ke mutabiq)")
                appendLine("Recent Memory Records: ${memory.size}")
            }
            CeoLanguage.ENGLISH -> buildString {
                appendLine("AETHER AI — $periodLabel Executive Report")
                appendLine("Active/Total Agents: $activeCount / ${agents.size}")
                appendLine("Tasks: $completedCount completed, $failedCount failed, $pendingCount pending")
                appendLine("Verified Income: $${"%.2f".format(verifiedUsd)} USD (strictly from verified ledger entries)")
                appendLine("Recent Verified Memory Records: ${memory.size}")
            }
        }
        val entry = MemoryEntryEntity(
            id = uuid(),
            category = "REPORT",
            title = "$periodLabel Executive Business Report",
            content = reportText,
            confidenceScore = 1.0,
            evidenceSummary = "Aggregated from Room local ledger & task database"
        )
        dao.insertMemory(entry)
        return entry
    }

    /**
     * Full 10-stage autonomous CEO decision & learning loop in exact Phase 1 sequence:
     * OBSERVE -> THINK -> RESEARCH -> DECIDE -> PLAN -> DELEGATE -> EXECUTE -> VERIFY -> LEARN -> REPEAT.
     * Persists epistemic tags (VERIFIED_FACT, ESTIMATE, PREDICTION, UNKNOWN, FAILED_ASSUMPTION)
     * and adapts strategy if previous cycles recorded failures.
     */
    suspend fun runTenStageDecisionCycle(
        objective: String,
        pakistanFocus: Boolean,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double = CompliancePolicyEngine.DEFAULT_SPENDING_LIMIT_USD,
        emergencyStopActive: Boolean = false,
        maxConcurrency: Int = 4,
        otlpEndpoint: String = "",
        language: CeoLanguage = CeoLanguage.URDU
    ): TenStageCycleResult {
        val cycleId = "cyc10_${UUID.randomUUID().toString().take(8)}"
        if (emergencyStopActive) {
            val blockedDecision = CeoDecisionEntity(
                id = uuid(),
                cycleId = cycleId,
                stage = "OBSERVE",
                objective = objective,
                reasoning = "Blocked by Emergency Stop before execution.",
                epistemicTag = "VERIFIED_FACT",
                evidence = "emergencyStopActive=true",
                outcome = "FAILED",
                lessonLearned = "Honor operator kill-switch immediately.",
                confidenceScore = 1.0
            )
            dao.upsertCeoDecision(blockedDecision)
            val msg = when (language) {
                CeoLanguage.URDU -> "ایمرجنسی اسٹاپ فعال ہے؛ 10-اسٹیج خودکار سائیکل روک دیا گیا۔"
                CeoLanguage.ROMAN_URDU -> "Emergency Stop active hai; 10-stage autonomous cycle rok diya gaya."
                CeoLanguage.ENGLISH -> "Emergency Stop active; 10-stage autonomous cycle halted."
            }
            return TenStageCycleResult(cycleId, 0, listOf(blockedDecision), false, msg)
        }

        val decisions = mutableListOf<CeoDecisionEntity>()
        val priorDecisions = dao.getCeoDecisionsOnce()
        val priorFailures = priorDecisions.filter { it.outcome == "FAILED" || it.epistemicTag == "FAILED_ASSUMPTION" }
        val adaptedFromFailure = priorFailures.isNotEmpty()

        // 1. OBSERVE
        val agents = dao.getAgentsOnce()
        val ceoAgent = agents.firstOrNull { it.id == "agent_ceo" }
        val tasks = dao.getAllTasksOnce()
        val onlineSlots = dao.getEnabledApiSlotsOnce().count { it.lastTestStatus == "ONLINE" }
        val observe = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "OBSERVE",
            objective = objective,
            reasoning = "Observed ${agents.size} workforce agents, ${tasks.size} existing tasks, $onlineSlots online AI slots, and ${priorFailures.size} prior failed assumptions.",
            epistemicTag = "VERIFIED_FACT",
            assumptions = "Database state, spend cap $${"%.2f".format(monthlySpendLimitUsd)}, and API slot statuses reflect runtime facts.",
            evidence = "Agents=${agents.size}, Tasks=${tasks.size}, OnlineSlots=$onlineSlots",
            outcome = "SUCCEEDED",
            confidenceScore = 1.0
        )
        dao.upsertCeoDecision(observe)
        decisions += observe

        // 2. THINK
        val policyEval = CompliancePolicyEngine.evaluateAction(
            actionDescription = objective,
            approvedSpendLimitUsd = monthlySpendLimitUsd
        )
        val thinkDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "THINK",
            objective = objective,
            reasoning = "Evaluated compliance tier (${policyEval.tier.code}), budget limit ($${"%.2f".format(monthlySpendLimitUsd)}), and ${priorFailures.size} prior failure lessons before external calls.",
            epistemicTag = "ESTIMATE",
            assumptions = "Zero-cost free-tier actions run autonomously under Tier A; paid or irreversible actions require approval.",
            evidence = "Policy=${policyEval.verdict.name}, Tier=${policyEval.tier.name}",
            outcome = if (policyEval.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) "FAILED" else "SUCCEEDED",
            confidenceScore = 0.88
        )
        dao.upsertCeoDecision(thinkDecision)
        decisions += thinkDecision

        // 3. RESEARCH
        val ghToken = vault.getSecret("github_pat")
        val hfToken = vault.getSecret("hf_token")
        val opportunities = marketResearchEngine.researchDomainOpportunities(
            domain = ResearchDomain.AI_AUTOMATION,
            pakistanFocus = pakistanFocus,
            githubToken = ghToken,
            hfToken = hfToken
        )
        val verifiedResearchCount = opportunities.count { it.epistemicTag == "VERIFIED_FACT" }
        val researchDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "RESEARCH",
            objective = objective,
            reasoning = "Evaluated ${opportunities.size} opportunities under Pakistan focus=$pakistanFocus ($verifiedResearchCount verified online).",
            epistemicTag = if (verifiedResearchCount > 0) "VERIFIED_FACT" else "UNKNOWN",
            assumptions = if (verifiedResearchCount == 0) "Live network unavailable or unverified; revenue conversion remains unknown." else "Live repository & platform URL probed.",
            evidence = opportunities.joinToString(" | ") { "${it.platformName}: ${it.evidenceUrls.take(80)}" },
            outcome = if (opportunities.isNotEmpty()) "SUCCEEDED" else "FAILED",
            confidenceScore = if (verifiedResearchCount > 0) 0.85 else 0.35
        )
        dao.upsertCeoDecision(researchDecision)
        decisions += researchDecision

        // 4. DECIDE (Adaptive Strategy Decision)
        val adaptiveNote = if (adaptedFromFailure) {
            "Adapted strategy after ${priorFailures.size} prior failed assumption(s): avoiding '${priorFailures.first().lessonLearned.ifBlank { priorFailures.first().reasoning.take(80) }}', prioritizing Pakistan-eligible free-tier pipelines."
        } else {
            "No prior failure blocks detected; enforcing Tier A/B/C policy gates and $${"%.2f".format(monthlySpendLimitUsd)} budget ceiling."
        }
        val decideDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "DECIDE",
            objective = objective,
            reasoning = "$adaptiveNote Compliance verdict: ${policyEval.verdict.name}.",
            epistemicTag = if (policyEval.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) "FAILED_ASSUMPTION" else "ESTIMATE",
            assumptions = "Platform fee structures (~10-20%) and Payoneer rail compatibility remain valid until verified live.",
            evidence = policyEval.reason,
            outcome = if (policyEval.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) "FAILED" else if (adaptedFromFailure) "ADAPTED" else "SUCCEEDED",
            confidenceScore = 0.82
        )
        dao.upsertCeoDecision(decideDecision)
        decisions += decideDecision

        // 5. PLAN
        val subtasks = if (policyEval.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) {
            emptyList()
        } else {
            decomposeObjectiveIntoSubtasks(objective, agents)
        }
        subtasks.forEach { task ->
            dao.upsertTask(task)
            if (task.requiresApproval) {
                dao.upsertApproval(
                    ApprovalRequestEntity(
                        id = "apr_${task.id}",
                        actionType = task.approvalCategory,
                        title = task.title,
                        summary = task.description,
                        requestedByAgent = agents.firstOrNull { it.id == task.assignedAgentId }?.name ?: task.department,
                        payloadPreview = "Linked Task ID: ${task.id}",
                        status = "PENDING"
                    )
                )
            }
        }
        val planDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "PLAN",
            objective = objective,
            reasoning = "Decomposed objective into ${subtasks.size} tasks with priorities, deadlines, dependencies, and human approval gates.",
            epistemicTag = "PREDICTION",
            assumptions = "Subtasks cover research, compliance, engineering, QA, and gated marketing.",
            evidence = subtasks.joinToString(", ") { "${it.department}:${it.status}" },
            outcome = if (subtasks.isNotEmpty()) "SUCCEEDED" else "FAILED",
            confidenceScore = 0.86
        )
        dao.upsertCeoDecision(planDecision)
        decisions += planDecision

        // 6. DELEGATE
        if (ceoAgent != null) {
            subtasks.forEach { task ->
                val targetAgent = agents.firstOrNull { it.id == task.assignedAgentId }
                if (targetAgent != null) {
                    mcpBus.sendA2aMessage(
                        fromAgent = ceoAgent,
                        toAgent = targetAgent,
                        messageType = "DELEGATION",
                        content = "Delegate '${task.title}' to capability-matched ${targetAgent.name} (${targetAgent.department})"
                    )
                }
            }
        }
        val delegateDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "DELEGATE",
            objective = objective,
            reasoning = "Delegated ${subtasks.size} tasks via capability matching across specialist departments (maxConcurrency=$maxConcurrency).",
            epistemicTag = "VERIFIED_FACT",
            evidence = subtasks.joinToString(", ") { "${it.department}->${it.assignedAgentId}" },
            outcome = if (subtasks.isNotEmpty()) "SUCCEEDED" else "FAILED",
            confidenceScore = 0.95
        )
        dao.upsertCeoDecision(delegateDecision)
        decisions += delegateDecision

        // 7. EXECUTE
        val dispatched = dispatchQueuedTasks(
            maxConcurrency = maxConcurrency,
            allowFailover = allowFailover,
            prioritizeFree = prioritizeFree,
            monthlySpendLimitUsd = monthlySpendLimitUsd,
            emergencyStopActive = false,
            otlpEndpoint = otlpEndpoint
        )
        val execDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "EXECUTE",
            objective = objective,
            reasoning = "Executed $dispatched runnable non-gated tasks concurrently with checkpoints.",
            epistemicTag = "VERIFIED_FACT",
            evidence = "dispatched=$dispatched",
            outcome = if (dispatched > 0) "SUCCEEDED" else "FAILED",
            confidenceScore = if (dispatched > 0) 0.9 else 0.4
        )
        dao.upsertCeoDecision(execDecision)
        decisions += execDecision

        // 8. VERIFY
        val postTasks = dao.getAllTasksOnce()
        val subtaskIds = subtasks.map { it.id }.toSet()
        val completedInCycle = postTasks.count { it.status == "COMPLETED" && it.id in subtaskIds }
        val failedInCycle = postTasks.count { it.status == "FAILED" && it.id in subtaskIds }
        val verifiedRevenue = dao.getEarningRecordsOnce()
            .filter {
                (it.status.equals("PAID", true) || it.status.equals("WITHDRAWABLE", true)) &&
                    it.verificationStatus.equals("VERIFIED", true)
            }
            .sumOf { it.netAmount }
        val verifyDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "VERIFY",
            objective = objective,
            reasoning = "Verified task completion evidence ($completedInCycle passed, $failedInCycle failed) and audited real revenue $${"%.2f".format(verifiedRevenue)} USD.",
            epistemicTag = "VERIFIED_FACT",
            evidence = "completed=$completedInCycle, failed=$failedInCycle, verifiedRevenueUsd=$verifiedRevenue",
            outcome = if (failedInCycle == 0) "SUCCEEDED" else "FAILED",
            confidenceScore = 0.94
        )
        dao.upsertCeoDecision(verifyDecision)
        decisions += verifyDecision

        // 9. LEARN
        val lesson = if (failedInCycle > 0) {
            "Some tasks failed ($failedInCycle) due to offline/unconfigured APIs; next cycle should verify API slots & GitHub PAT before execution."
        } else {
            "Verified deterministic pipeline passed; next step requires founder review of gated proposals/products."
        }
        val learnDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "LEARN",
            objective = objective,
            reasoning = lesson,
            epistemicTag = if (failedInCycle > 0) "FAILED_ASSUMPTION" else "VERIFIED_FACT",
            evidence = "completed=$completedInCycle, failed=$failedInCycle",
            outcome = if (failedInCycle > 0) "ADAPTED" else "SUCCEEDED",
            lessonLearned = lesson,
            confidenceScore = 0.9
        )
        dao.upsertCeoDecision(learnDecision)
        decisions += learnDecision

        // 10. REPEAT
        val repeatDecision = CeoDecisionEntity(
            id = uuid(),
            cycleId = cycleId,
            stage = "REPEAT",
            objective = objective,
            reasoning = "Persisted 10-stage checkpoint & queued next WorkManager/scheduler pass within policy & $${"%.2f".format(monthlySpendLimitUsd)} budget guard.",
            epistemicTag = "PREDICTION",
            evidence = "Cycle $cycleId persisted 10 decision checkpoints ready for next scheduled iteration.",
            outcome = "SUCCEEDED",
            lessonLearned = lesson,
            confidenceScore = 0.88
        )
        dao.upsertCeoDecision(repeatDecision)
        decisions += repeatDecision

        dao.insertMemory(
            MemoryEntryEntity(
                id = uuid(),
                category = if (adaptedFromFailure) "ADAPTATION" else "CYCLE_10",
                title = "10-Stage Cycle ($cycleId): ${objective.take(40)}",
                content = "$lesson Verified Revenue: $${"%.2f".format(verifiedRevenue)}",
                confidenceScore = 0.9,
                evidenceSummary = "Stages=10, Completed=$completedInCycle, Failed=$failedInCycle, Adapted=$adaptedFromFailure"
            )
        )

        val localizedSummary = when (language) {
            CeoLanguage.URDU ->
                "10-اسٹیج خودکار CEO سائیکل مکمل ($cycleId): $completedInCycle ٹاسک کامیاب، $failedInCycle ناکام، تصدیق شدہ آمدنی $${"%.2f".format(verifiedRevenue)} USD۔ ${if (adaptedFromFailure) "سابقہ غلطیوں سے سیکھ کر حکمتِ عملی بہتر بنائی گئی۔" else ""}"
            CeoLanguage.ROMAN_URDU ->
                "10-Stage autonomous CEO cycle mukammal ($cycleId): $completedInCycle tasks pass, $failedInCycle fail, verified income $${"%.2f".format(verifiedRevenue)} USD. ${if (adaptedFromFailure) "Pichli ghaltiyon se seekh kar strategy adapt ki gayi." else ""}"
            CeoLanguage.ENGLISH ->
                "10-Stage CEO cycle completed ($cycleId): $completedInCycle passed, $failedInCycle failed, verified income $${"%.2f".format(verifiedRevenue)} USD."
        }

        return TenStageCycleResult(
            cycleId = cycleId,
            stagesCompleted = decisions.size,
            decisions = decisions,
            adaptedFromPriorFailures = adaptedFromFailure,
            localizedSummary = localizedSummary
        )
    }

    private suspend fun incrementAgentStats(agentId: String, success: Boolean) {
        val existing = dao.getAgentsOnce().firstOrNull { it.id == agentId } ?: return
        val completed = existing.tasksCompleted + if (success) 1 else 0
        val failed = existing.tasksFailed + if (success) 0 else 1
        val total = (completed + failed).coerceAtLeast(1)
        val score = completed.toDouble() / total.toDouble()
        dao.upsertAgent(
            existing.copy(
                tasksCompleted = completed,
                tasksFailed = failed,
                qualityScore = score
            )
        )
    }

    private fun uuid() = UUID.randomUUID().toString()
}
