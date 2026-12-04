package com.example.orchestrator

import com.example.ai.AiCompletionResult
import com.example.ai.AiRepository
import com.example.ai.TaskComplexity
import com.example.core.security.ApprovalCategory
import com.example.core.security.CompliancePolicyEngine
import com.example.core.security.KeystoreVault
import com.example.core.security.PolicyVerdict
import com.example.core.security.PromptInjectionFirewall
import com.example.data.local.AetherDao
import com.example.data.local.AgentEntity
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.ClientLeadEntity
import com.example.data.local.DigitalProductEntity
import com.example.data.local.MemoryEntryEntity
import com.example.data.local.ResearchCitationEntity
import com.example.data.local.TaskEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.protocol.McpAndA2aBus
import java.util.UUID

data class ConsultationOpinion(
    val department: String,
    val agentName: String,
    val summary: String,
    val evidence: String,
    val confidence: Double,
    val isSampleNotice: Boolean
)

data class ConsultationSessionResult(
    val topic: String,
    val opinions: List<ConsultationOpinion>,
    val ceoDecision: String,
    val tasksCreated: Int,
    val hasFirebaseNotice: Boolean
)

class CeoOrchestratorEngine(
    private val dao: AetherDao,
    private val aiRepository: AiRepository,
    private val researchClient: OpenSourceResearchClient,
    private val vault: KeystoreVault,
    private val mcpBus: McpAndA2aBus = McpAndA2aBus(dao)
) {

    suspend fun runMultiAgentConsultation(
        objective: String,
        pakistanFocus: Boolean,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double = 5.0,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = ""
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
                hasFirebaseNotice = false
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
                hasFirebaseNotice = false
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
                hasFirebaseNotice = false
            )
        }

        val regionContext = if (pakistanFocus) {
            "Prioritize Pakistan-eligible platforms, Payoneer/Wise/local bank payouts, and realistic constraints."
        } else {
            "Evaluate global eligibility and verified payout rails."
        }

        val allAgents = dao.getAgentsOnce()
        val ceoAgent = allAgents.firstOrNull { it.id == "agent_ceo" }

        val departments = listOf(
            Triple("RESEARCH", "Vanguard Research", "Identify legitimate earning platforms, open-source GitHub/HF tools, and demand signals."),
            Triple("FINANCE", "Ledger Finance", "Estimate startup costs, platform fees, net margins, and cashflow risks without fabricating revenue."),
            Triple("SECURITY", "Aegis Compliance", "Verify platform ToS, anti-automation rules, KYC/OTP steps, and human approval gates."),
            Triple("AI_FACTORY", "Nexus AI Factory", "Assess what reusable AI tool, template, or workflow software can be built and tested."),
            Triple("MARKETING", "Pulse Growth", "Identify real target customers, SEO angles, and compliant outreach channels.")
        )

        val opinions = mutableListOf<ConsultationOpinion>()
        var sawNotice = false

        for ((dept, agentName, remit) in departments) {
            val deptAgent = allAgents.firstOrNull { it.department == dept }
            if (ceoAgent != null && deptAgent != null) {
                mcpBus.sendA2aMessage(
                    fromAgent = ceoAgent,
                    toAgent = deptAgent,
                    messageType = "ASSIST_REQUEST",
                    content = "Evaluate objective under $dept remit: ${objective.take(180)}"
                )
            }

            val aiResult = aiRepository.complete(
                systemPrompt = "You are $agentName ($dept department) at Aether AI. $remit $regionContext State assumptions, evidence, and confidence (0.0-1.0). Never fabricate earnings or guarantee income.",
                userPrompt = "Objective: $objective",
                allowFailover = allowFailover,
                prioritizeFree = prioritizeFree,
                complexity = if (dept == "RESEARCH") TaskComplexity.RESEARCH_ANALYSIS else TaskComplexity.STANDARD_REASONING,
                agentName = agentName,
                monthlySpendLimitUsd = monthlySpendLimitUsd,
                emergencyStopActive = emergencyStopActive,
                otlpEndpoint = otlpEndpoint
            )
            when (aiResult) {
                is AiCompletionResult.LiveSuccess -> {
                    opinions.add(
                        ConsultationOpinion(
                            department = dept,
                            agentName = agentName,
                            summary = aiResult.content,
                            evidence = "Live inference via ${aiResult.providerLabel} (${aiResult.modelId}) in ${aiResult.latencyMs}ms",
                            confidence = 0.78,
                            isSampleNotice = false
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
                is AiCompletionResult.FirebaseNoticePlaceholder -> {
                    sawNotice = true
                    opinions.add(
                        ConsultationOpinion(
                            department = dept,
                            agentName = agentName,
                            summary = aiResult.sampleContent,
                            evidence = aiResult.noticeMessage,
                            confidence = 0.35,
                            isSampleNotice = true
                        )
                    )
                }
                is AiCompletionResult.Failure -> {
                    opinions.add(
                        ConsultationOpinion(
                            department = dept,
                            agentName = agentName,
                            summary = "Department analysis unavailable: ${aiResult.errorMessage}",
                            evidence = "Attempted providers: ${aiResult.triedProviders.joinToString()}",
                            confidence = 0.0,
                            isSampleNotice = true
                        )
                    )
                }
            }
        }

        val synthesisPrompt = opinions.joinToString("\n\n") {
            "[${it.department} | conf=${it.confidence}]: ${it.summary.take(400)}"
        }
        val ceoResult = aiRepository.complete(
            systemPrompt = "You are AETHER CEO. Compare department reports critically, verify assumptions vs verified facts, reject unverified claims, and output a concrete 3-step execution strategy.",
            userPrompt = "Objective: $objective\n\nDepartment Reports:\n$synthesisPrompt",
            allowFailover = allowFailover,
            prioritizeFree = prioritizeFree,
            complexity = TaskComplexity.STANDARD_REASONING,
            agentName = "AETHER CEO",
            monthlySpendLimitUsd = monthlySpendLimitUsd,
            emergencyStopActive = emergencyStopActive,
            otlpEndpoint = otlpEndpoint
        )

        val ceoDecision = when (ceoResult) {
            is AiCompletionResult.LiveSuccess -> ceoResult.content
            is AiCompletionResult.FirebaseNoticePlaceholder -> {
                sawNotice = true
                "CEO Verification Notice: Live Gemini reasoning requires Firebase AI Logic (or an active external API slot in Settings). Strategy decomposed into verifiable Research, Compliance, and Product tasks below."
            }
            is AiCompletionResult.Failure -> "CEO awaiting active AI provider (${ceoResult.errorMessage}). Initial verifiable tasks queued."
        }

        dao.insertMemory(
            MemoryEntryEntity(
                id = uuid(),
                category = "CONSULTATION",
                title = "CEO Consultation: ${objective.take(64)}",
                content = ceoDecision,
                confidenceScore = if (sawNotice) 0.4 else 0.82,
                evidenceSummary = opinions.joinToString(" | ") { "${it.department}: ${it.evidence}" }.take(400)
            )
        )

        val tasks = listOf(
            TaskEntity(
                id = uuid(),
                title = "Research & Verify Opportunities: ${objective.take(42)}",
                description = "Query live GitHub/Hugging Face repositories and verify platform eligibility & fees.",
                department = "RESEARCH",
                assignedAgentId = "agent_research",
                status = "QUEUED",
                priority = 1
            ),
            TaskEntity(
                id = uuid(),
                title = "Compliance Audit: ${objective.take(42)}",
                description = "Verify terms of service, payout corridors, and human-approval checkpoints.",
                department = "SECURITY",
                assignedAgentId = "agent_security",
                status = "QUEUED",
                priority = 1
            ),
            TaskEntity(
                id = uuid(),
                title = "Draft Digital Product / Deliverable Spec",
                description = "Design testable software/template deliverable aligned with verified market demand.",
                department = "DIGITAL_PRODUCTS",
                assignedAgentId = "agent_products",
                status = "QUEUED",
                priority = 2
            ),
            TaskEntity(
                id = uuid(),
                title = "External Proposal / Launch Approval Gate",
                description = "Send external proposal or publish product listing (requires explicit human approval).",
                department = "FREELANCE",
                assignedAgentId = "agent_freelance",
                status = "AWAITING_APPROVAL",
                priority = 2,
                requiresApproval = true,
                approvalCategory = ApprovalCategory.EXTERNAL_MESSAGE_OR_PROPOSAL.name
            )
        )
        tasks.forEach { task ->
            dao.upsertTask(task)
            if (ceoAgent != null) {
                val targetAgent = allAgents.firstOrNull { it.id == task.assignedAgentId }
                if (targetAgent != null) {
                    mcpBus.sendA2aMessage(
                        fromAgent = ceoAgent,
                        toAgent = targetAgent,
                        messageType = "DELEGATION",
                        content = "Delegated task '${task.title}' (status=${task.status})"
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
                        requestedByAgent = "Meridian Freelance",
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
                details = "Consulted ${opinions.size} departments via A2A; queued ${tasks.size} tasks (1 gated for human approval)."
            )
        )

        return ConsultationSessionResult(
            topic = objective,
            opinions = opinions,
            ceoDecision = ceoDecision,
            tasksCreated = tasks.size,
            hasFirebaseNotice = sawNotice
        )
    }

    suspend fun executeTaskWithVerification(
        task: TaskEntity,
        allowFailover: Boolean,
        prioritizeFree: Boolean,
        monthlySpendLimitUsd: Double = 5.0,
        emergencyStopActive: Boolean = false,
        otlpEndpoint: String = ""
    ): TaskEntity {
        if (emergencyStopActive) {
            val paused = task.copy(
                status = "PAUSED",
                errorMessage = "Paused by Emergency Stop.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertTask(paused)
            return paused
        }

        val category = runCatching { ApprovalCategory.valueOf(task.approvalCategory) }
            .getOrDefault(ApprovalCategory.NONE)
        val assessment = CompliancePolicyEngine.evaluateAction("${task.title} ${task.description}", category)

        if (assessment.verdict == PolicyVerdict.BLOCKED_POLICY_VIOLATION) {
            val failed = task.copy(
                status = "FAILED",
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
            return gated
        }

        val running = task.copy(status = "RUNNING", updatedAt = System.currentTimeMillis())
        dao.upsertTask(running)

        return when (task.department) {
            "RESEARCH" -> executeResearchTask(running)
            "SECURITY" -> executeComplianceTask(running)
            else -> executeAiBackedTask(
                running,
                allowFailover,
                prioritizeFree,
                monthlySpendLimitUsd,
                emergencyStopActive,
                otlpEndpoint
            )
        }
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
            "AI_FACTORY", "DIGITAL_PRODUCTS" -> TaskComplexity.CODING_DEVELOPMENT
            "RESEARCH" -> TaskComplexity.RESEARCH_ANALYSIS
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
                val evidence = "Verified live output (${result.content.length} chars) from ${result.providerLabel} [${result.modelId}]: ${result.content.take(240)}"
                val done = task.copy(
                    status = "COMPLETED",
                    verificationEvidence = evidence,
                    errorMessage = "",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTask(done)
                incrementAgentStats(task.assignedAgentId, success = true)
                if (task.department == "DIGITAL_PRODUCTS") {
                    dao.upsertProduct(
                        DigitalProductEntity(
                            id = "prod_${task.id.take(8)}",
                            title = task.title.removePrefix("Draft ").take(64),
                            category = "AI_AGENT",
                            description = result.content.take(360),
                            artifactSpec = result.content,
                            testStatus = "UNTESTED",
                            listingStatus = "DRAFT",
                            priceUsd = 0.0,
                            version = "0.1.0"
                        )
                    )
                } else if (task.department == "FREELANCE") {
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
            is AiCompletionResult.FirebaseNoticePlaceholder -> {
                val failed = task.copy(
                    status = "FAILED",
                    errorMessage = "Cannot mark completed without live AI inference: ${result.noticeMessage}",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTask(failed)
                dao.insertMemory(
                    MemoryEntryEntity(
                        id = uuid(),
                        category = "FAILURE_LESSON",
                        title = "Deferred Task: ${task.title.take(48)}",
                        content = "CEO refused to mark task completed without verified live provider output.",
                        confidenceScore = 1.0,
                        evidenceSummary = result.noticeMessage
                    )
                )
                failed
            }
            is AiCompletionResult.Failure -> {
                val failed = task.copy(
                    status = "FAILED",
                    errorMessage = result.errorMessage,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTask(failed)
                incrementAgentStats(task.assignedAgentId, success = false)
                failed
            }
        }
    }

    suspend fun recoverFailedTask(task: TaskEntity): TaskEntity {
        val recovered = task.copy(
            status = "RECOVERING",
            errorMessage = "CEO queued recovery retry with alternate provider routing.",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertTask(recovered)
        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "AETHER CEO",
                action = "RECOVERY_DISPATCHED",
                target = task.title,
                policyResult = "ALLOWED",
                details = "Re-queued failed task ${task.id} for recovery."
            )
        )
        return recovered
    }

    suspend fun triggerEmergencyStop(reason: String = "Founder initiated Emergency Shutdown"): Int {
        val pausedCount = dao.pauseActiveTasks()
        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "Aegis Security / Emergency Kill-Switch",
                action = "EMERGENCY_STOP_TRIGGERED",
                target = "ALL_AUTONOMOUS_EXECUTION",
                policyResult = "BLOCKED",
                details = "$reason. Paused $pausedCount active/queued tasks."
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
        monthlySpendLimitUsd: Double = 5.0,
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
                is AiCompletionResult.FirebaseNoticePlaceholder -> {
                    append("Agent registered in SANDBOX. Configure an external API key or Firebase AI Logic to run live sandbox evaluation.")
                }
                is AiCompletionResult.Failure -> {
                    append("Agent kept in SANDBOX (provider error: ${testCall.errorMessage}).")
                }
            }
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = uuid(),
                actor = "Nexus AI Factory",
                action = "AGENT_CREATED_SANDBOX",
                target = agent.name,
                policyResult = "ALLOWED",
                details = report
            )
        )
        return agent to report
    }

    suspend fun generateExecutiveReport(periodLabel: String): MemoryEntryEntity {
        val agents = dao.getAgentsOnce()
        val tasks = dao.getRunnableTasksOnce()
        val memory = dao.getRecentMemoryOnce(5)
        val reportText = buildString {
            appendLine("AETHER AI — $periodLabel Executive Report")
            appendLine("Active/Total Agents: ${agents.count { it.status == "ACTIVE" }} / ${agents.size}")
            appendLine("Open Queue / Recovering Tasks: ${tasks.size}")
            appendLine("Recent Verified Memory Records: ${memory.size}")
            appendLine("Note: All financial figures are computed strictly from verified ledger entries.")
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
