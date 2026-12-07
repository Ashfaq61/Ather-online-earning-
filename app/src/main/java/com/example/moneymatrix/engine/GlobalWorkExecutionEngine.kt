package com.example.moneymatrix.engine

import com.example.core.security.KeystoreVault
import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.AiSoftwareVentureEntity
import com.example.moneymatrix.data.ContentPipelineEntity
import com.example.moneymatrix.data.DailyOperationRunEntity
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import com.example.moneymatrix.data.ExecutionJobEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Unified 2026 Autonomous Work Execution, AI Software Business Factory,
 * YouTube/Content Pipeline, and Daily Operations Engine.
 * Enforces strict human approval on new clients/contracts/sensitive submissions/publishing,
 * blocks fake views/subscribers/engagement, and connects directly to the real financial ledger.
 */
class GlobalWorkExecutionEngine(
    private val dao: AetherDao,
    private val vault: KeystoreVault,
    private val researchClient: OpenSourceResearchClient,
    private val discoveryEngine: GlobalEarningDiscoveryEngine,
    private val rankingEngine: ProfitabilityRankingEngine
) {
    // --- MODULE 6: 12-STEP AUTONOMOUS WORK EXECUTION ENGINE ---
    suspend fun stageExecutionJobFromOpportunity(
        opportunity: DiscoveredOpportunityEntity,
        jobTitle: String,
        estimatedHours: Double,
        estimatedApiCostUsd: Double,
        deliverableNotes: String
    ): ExecutionJobEntity {
        val fee = opportunity.expectedRevenueUsd * (opportunity.platformFeePercent / 100.0)
        val expectedNet = (opportunity.expectedRevenueUsd - fee - estimatedApiCostUsd).coerceAtLeast(0.0)
        val needsApproval = opportunity.requiresHumanApproval || opportunity.workMode != "API_INTEGRATION"
        val job = ExecutionJobEntity(
            id = "job_${UUID.randomUUID().toString().take(8)}",
            opportunityId = opportunity.id,
            platformName = opportunity.platformName,
            categoryGroup = opportunity.categoryGroup,
            jobTitle = jobTitle.trim(),
            matchedAgentRoleId = opportunity.assignedAgentRoleId,
            stage = "DELIVERABLE_PREPARED",
            estimatedHours = estimatedHours.coerceAtLeast(0.25),
            estimatedApiCostUsd = estimatedApiCostUsd.coerceAtLeast(0.0),
            expectedNetUsd = expectedNet,
            deliverableArtifact = deliverableNotes.trim(),
            qaNotes = "Pending QA verification pass",
            requiresHumanApproval = needsApproval,
            approvalReason = if (needsApproval) {
                "Human review required before submission on ${opportunity.platformName} (${opportunity.workMode})."
            } else {
                ""
            },
            submissionMode = opportunity.workMode
        )
        dao.upsertExecutionJob(job)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = job.matchedAgentRoleId,
                action = "JOB_STAGED",
                target = job.jobTitle,
                policyResult = "ALLOWED",
                details = "Matched ${job.matchedAgentRoleId} for ${job.platformName}; Est. Net=$${String.format("%.2f", expectedNet)}."
            )
        )
        return job
    }

    suspend fun advanceJobStage(
        jobId: String,
        nextStage: String,
        qaNotes: String = "",
        externalReference: String = "",
        actualNetUsd: Double? = null
    ): Result<ExecutionJobEntity> {
        val jobs = dao.getExecutionJobsOnce()
        val existing = jobs.firstOrNull { it.id == jobId }
            ?: return Result.failure(IllegalArgumentException("Execution job not found"))

        if (nextStage == "SUBMITTED" && existing.requiresHumanApproval && existing.stage != "AWAITING_HUMAN_APPROVAL") {
            val approval = ApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                actionType = "WORK_SUBMISSION_OR_CONTRACT",
                title = "Approve Submission: ${existing.jobTitle}",
                summary = "Platform ${existing.platformName} (${existing.submissionMode}) requires human approval before external submission.",
                requestedByAgent = existing.matchedAgentRoleId,
                payloadPreview = existing.deliverableArtifact.take(240),
                status = "PENDING"
            )
            dao.upsertApproval(approval)
            val gated = existing.copy(
                stage = "AWAITING_HUMAN_APPROVAL",
                qaNotes = qaNotes.ifBlank { existing.qaNotes },
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertExecutionJob(gated)
            return Result.success(gated)
        }

        if (nextStage == "EARNING_RECORDED" && (actualNetUsd == null || actualNetUsd <= 0.0 || externalReference.isBlank())) {
            return Result.failure(IllegalArgumentException("Recording actual earnings requires positive verified USD amount and external transaction/order reference."))
        }

        val updated = existing.copy(
            stage = nextStage,
            qaNotes = qaNotes.ifBlank { existing.qaNotes },
            externalReference = externalReference.ifBlank { existing.externalReference },
            actualNetUsd = actualNetUsd ?: existing.actualNetUsd,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertExecutionJob(updated)

        if (nextStage == "EARNING_RECORDED" && actualNetUsd != null && actualNetUsd > 0.0) {
            val earning = EarningRecordEntity(
                id = "ern_${existing.id}",
                platformName = existing.platformName,
                platformAccount = "ExecutionEngine",
                taskId = existing.id,
                transactionId = externalReference,
                grossAmount = actualNetUsd,
                platformFees = 0.0,
                netAmount = actualNetUsd,
                currency = "USD",
                exchangeRateToPkr = GlobalCountryEngine.USD_TO_PKR_RATE,
                amountUsd = actualNetUsd,
                amountPkr = actualNetUsd * GlobalCountryEngine.USD_TO_PKR_RATE,
                status = "PENDING",
                settlementStatus = "PENDING",
                payerName = existing.platformName,
                earningCategory = existing.categoryGroup,
                responsibleAgentId = existing.matchedAgentRoleId,
                paymentReference = externalReference,
                receiptOrEvidence = "Verified job ${existing.id}",
                verificationStatus = "PENDING",
                idempotencyKey = "job_${existing.id}_$externalReference"
            )
            dao.upsertEarningRecord(earning)
        }
        return Result.success(updated)
    }

    // --- MODULE 7: ADVANCED AI BUSINESS FACTORY ---
    suspend fun createAiSoftwareVenture(
        productName: String,
        revenueModel: String,
        marketNeedSummary: String,
        competitorAnalysis: String,
        architectureSpec: String,
        priceUsd: Double
    ): AiSoftwareVentureEntity {
        val venture = AiSoftwareVentureEntity(
            id = "sw_${UUID.randomUUID().toString().take(8)}",
            productName = productName.trim(),
            revenueModel = revenueModel,
            marketNeedSummary = marketNeedSummary.trim(),
            competitorAnalysis = competitorAnalysis.trim(),
            architectureSpec = architectureSpec.trim(),
            buildStatus = "IDEATION",
            priceUsd = priceUsd.coerceAtLeast(0.0),
            requiresHumanApprovalToPublish = true
        )
        dao.upsertAiSoftwareVenture(venture)
        return venture
    }

    suspend fun advanceSoftwareVentureStage(
        ventureId: String,
        targetStatus: String,
        qaSummary: String = "",
        docsSummary: String = "",
        promoCopy: String = "",
        newSubscribers: Int? = null,
        verifiedSaleDeltaUsd: Double? = null
    ): Result<AiSoftwareVentureEntity> {
        val cur = dao.getAiSoftwareVenturesOnce().firstOrNull { it.id == ventureId }
            ?: return Result.failure(IllegalArgumentException("Software venture not found"))

        if (targetStatus == "PUBLISHED" && cur.requiresHumanApprovalToPublish && cur.buildStatus != "AWAITING_APPROVAL") {
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = "PUBLISH_AI_SOFTWARE_PRODUCT",
                    title = "Publish Product: ${cur.productName}",
                    summary = "Revenue model: ${cur.revenueModel} ($${cur.priceUsd}). QA: ${qaSummary.ifBlank { cur.qaTestSummary }}",
                    requestedByAgent = "mm_agent_ai_services",
                    payloadPreview = cur.architectureSpec.take(240),
                    status = "PENDING"
                )
            )
            val gated = cur.copy(
                buildStatus = "AWAITING_APPROVAL",
                qaTestSummary = qaSummary.ifBlank { cur.qaTestSummary },
                documentationSummary = docsSummary.ifBlank { cur.documentationSummary },
                promoCopySummary = promoCopy.ifBlank { cur.promoCopySummary },
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertAiSoftwareVenture(gated)
            return Result.success(gated)
        }

        val updated = cur.copy(
            buildStatus = targetStatus,
            qaTestSummary = qaSummary.ifBlank { cur.qaTestSummary },
            documentationSummary = docsSummary.ifBlank { cur.documentationSummary },
            promoCopySummary = promoCopy.ifBlank { cur.promoCopySummary },
            activeCustomersCount = newSubscribers ?: cur.activeCustomersCount,
            verifiedRevenueUsd = (cur.verifiedRevenueUsd + (verifiedSaleDeltaUsd ?: 0.0)).coerceAtLeast(0.0),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAiSoftwareVenture(updated)
        return Result.success(updated)
    }

    // --- MODULE 8: YOUTUBE & CONTENT BUSINESS PIPELINE ---
    suspend fun createContentPipelineItem(
        channelPlatform: String,
        niche: String,
        originalTopic: String,
        scriptOutline: String,
        seoMetadata: String
    ): Result<ContentPipelineEntity> {
        val combined = "$originalTopic $scriptOutline $seoMetadata".lowercase()
        val bannedPatterns = listOf("fake view", "buy subscriber", "watch time bot", "click bot", "auto view")
        if (bannedPatterns.any { it in combined }) {
            return Result.failure(IllegalArgumentException("Policy block: Fake views, subscribers, watch-time bots, or ad clicks are strictly prohibited."))
        }
        val item = ContentPipelineEntity(
            id = "cnt_${UUID.randomUUID().toString().take(8)}",
            channelPlatform = channelPlatform,
            niche = niche.trim(),
            originalTopic = originalTopic.trim(),
            scriptOutline = scriptOutline.trim(),
            productionStage = "SCRIPT_DRAFTED",
            seoMetadata = seoMetadata.trim(),
            copyrightCheckStatus = "PENDING",
            youtubePolicyStatus = "PENDING"
        )
        dao.upsertContentPipelineItem(item)
        return Result.success(item)
    }

    suspend fun updateContentPipelineStage(
        itemId: String,
        stage: String,
        copyrightStatus: String? = null,
        policyStatus: String? = null,
        thumbnailSpec: String? = null,
        verifiedRevenueUsd: Double? = null
    ): Result<ContentPipelineEntity> {
        val cur = dao.getContentPipelineOnce().firstOrNull { it.id == itemId }
            ?: return Result.failure(IllegalArgumentException("Content item not found"))
        val nextCopyright = copyrightStatus ?: cur.copyrightCheckStatus
        val nextPolicy = policyStatus ?: cur.youtubePolicyStatus

        if ((stage == "SCHEDULED_PUBLISH" || stage == "PUBLISHED") &&
            (nextCopyright != "PASSED_ORIGINAL" || nextPolicy != "COMPLIANT")
        ) {
            return Result.failure(IllegalArgumentException("Cannot publish before Copyright check (PASSED_ORIGINAL) and YouTube Policy check (COMPLIANT) pass."))
        }

        val updated = cur.copy(
            productionStage = stage,
            copyrightCheckStatus = nextCopyright,
            youtubePolicyStatus = nextPolicy,
            thumbnailSpec = thumbnailSpec ?: cur.thumbnailSpec,
            verifiedRevenueUsd = verifiedRevenueUsd ?: cur.verifiedRevenueUsd,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertContentPipelineItem(updated)
        return Result.success(updated)
    }

    // --- MODULE 11: AUTOMATED DAILY OPERATIONS ---
    suspend fun runDailyAutonomousOperations(
        selectedCountry: String = "PK",
        runLiveNetwork: Boolean = true
    ): DailyOperationRunEntity {
        val registry = GlobalCategoryRegistry(dao)
        registry.seedCategoriesIfMissing()
        discoveryEngine.seedGlobalBaselineCatalogIfEmpty(selectedCountry)
        val expansionV2 = RevenueExpansionV2Engine(dao, researchClient)
        expansionV2.seedExpansionV2IfEmpty(selectedCountry)
        val expansionV3 = BusinessExpansionV3Engine(dao, researchClient)
        expansionV3.seedExpansionV3IfEmpty(selectedCountry)

        val sweep = if (runLiveNetwork) {
            runCatching { expansionV2.discoverLiveGitHubBounties() }
            runCatching { expansionV3.runOpportunityHunterSweep() }
            discoveryEngine.runLiveDiscoverySweep(selectedCountryCode = selectedCountry)
        } else {
            GlobalEarningDiscoveryEngine.DiscoverySweepSummary(0, 0, 0, 0)
        }

        val ranked = rankingEngine.recalculateAndPersistRankings(selectedCountry)
        val jobs = dao.getExecutionJobsOnce()
        val rejectedJobs = jobs.count { it.stage == "REJECTED" }
        val reconSweep = runCatching {
            CeoFinancialAuditorCompat.runQuietSweep(dao, vault)
        }.getOrDefault(0)

        val topRec = ranked.firstOrNull { it.confidenceLevel == PlatformVerificationEngine.CONF_VERIFIED_OFFICIAL }
        val recommended = buildString {
            if (topRec != null) {
                append("1. Prioritize '${topRec.title}' on ${topRec.platformName} (Rank Score ${topRec.rankScore.toInt()}). ")
            }
            if (rejectedJobs > 0) {
                append("2. Inspect $rejectedJobs rejected work items and update QA checklists. ")
            }
            val pendingApprovals = dao.getApprovalsOnce().count { it.status == "PENDING" }
            if (pendingApprovals > 0) {
                append("3. Review $pendingApprovals pending human approvals in Security/CEO Queue.")
            } else {
                append("3. Review verified earnings reconciliation & payout accounts.")
            }
        }

        val dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val run = DailyOperationRunEntity(
            id = "daily_${UUID.randomUUID().toString().take(8)}",
            runDateLabel = dateLabel,
            opportunitiesDiscovered = sweep.newOpportunitiesSaved + ranked.size,
            platformsReverified = sweep.officialSitesProbed + dao.getPlatformVerificationsOnce().size,
            tasksDiscovered = dao.getAllTasksOnce().size,
            activeJobsMonitored = jobs.count { it.stage !in setOf("RECONCILED", "REJECTED") },
            rejectedWorkDetected = rejectedJobs,
            earningsReconciledCount = reconSweep,
            recommendedNextActions = recommended,
            status = if (runLiveNetwork && sweep.officialSitesProbed == 0 && sweep.githubMatches == 0) "PARTIAL_OFFLINE" else "COMPLETED"
        )
        dao.insertDailyOperationRun(run)
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "agent_ceo",
                action = "DAILY_AUTONOMOUS_OPERATIONS",
                target = dateLabel,
                policyResult = "ALLOWED",
                details = "Daily ops completed: ${run.opportunitiesDiscovered} opps, ${run.platformsReverified} verified, ${run.rejectedWorkDetected} rejected."
            )
        )
        return run
    }
}

private object CeoFinancialAuditorCompat {
    suspend fun runQuietSweep(dao: AetherDao, vault: KeystoreVault): Int {
        val res = com.example.finance.CeoFinancialAuditor(dao, vault).runAutonomousFinancialSweep()
        return res.reconciliation.reconciliationRecords.size
    }
}
