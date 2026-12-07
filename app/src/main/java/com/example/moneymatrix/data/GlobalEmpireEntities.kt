package com.example.moneymatrix.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Configurable Category Registry entry:
 * Preserves all 16 canonical categories while dynamically supporting the 11 new 2026 category families (A-K)
 * and their granular sub-skills without breaking legacy data.
 */
@Entity(tableName = "mm_earning_categories")
data class GlobalCategoryEntity(
    @PrimaryKey val id: String,
    val groupCode: String, // LEGACY_16, A_AI_ANNOTATION, B_FREELANCING, C_APP_TESTING, D_MICROTASKS, E_AFFILIATE, F_DIGITAL_PRODUCTS, G_CONTENT, H_AI_SOFTWARE, I_ECOMMERCE, J_EDUCATION, K_ADDITIONAL
    val displayName: String,
    val subcategoriesCsv: String,
    val primaryAgentRoleId: String,
    val isLegacyCanonical: Boolean = false,
    val isEnabled: Boolean = true,
    val discoveryKeywordsCsv: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 1 & 10. Global Earning Discovery Opportunity with Multi-Country & Profitability Intelligence.
 * Stores real source URLs, discovery/verification timestamps, eligibility evidence, and honest revenue metrics.
 * Never fabricates earnings or promises guaranteed income.
 */
@Entity(tableName = "mm_discovered_opportunities")
data class DiscoveredOpportunityEntity(
    @PrimaryKey val id: String,
    val title: String,
    val platformName: String,
    val sourceUrl: String,
    val sourceChannel: String, // OFFICIAL_WEBSITE, API_MARKETPLACE, GITHUB, HUGGINGFACE, FREELANCE_MARKETPLACE, AFFILIATE_NETWORK, AI_CONTRIBUTOR, SOFTWARE_MARKETPLACE, DIGITAL_PRODUCT_MARKETPLACE, REMOTE_JOBS, PAID_RESEARCH
    val categoryGroup: String,
    val subcategory: String,
    val regionBucket: String, // PK, US, UK, CA, AU, EU, ME, ASIA, AF, OTHER
    val countryCodesCsv: String, // PK,US,UK,CA,AU,DE,FR,AE,SA,IN,NG,GLOBAL
    val acceptsPakistan: Boolean,
    val discoveryDate: Long,
    val verificationDate: Long?,
    val confidenceLevel: String, // VERIFIED_OFFICIAL, OFFICIAL_INFORMATION_AVAILABLE, ELIGIBILITY_REQUIRES_CHECK, UNVERIFIED, SUSPICIOUS, REJECTED
    val eligibilityEvidence: String,
    val httpProbeCode: Int? = null,
    val assignedAgentRoleId: String,
    val workMode: String, // API_INTEGRATION, AUTHORIZED_BROWSER_WORKFLOW, OFFICIAL_EXPORT, MANUAL_WORKFLOW
    // Profitability Intelligence fields (Estimates vs Verified Actuals)
    val expectedRevenueUsd: Double = 0.0,
    val actualRevenueUsd: Double = 0.0,
    val platformFeePercent: Double = 0.0,
    val operatingExpenseUsd: Double = 0.0,
    val apiCostUsd: Double = 0.0,
    val taxPercent: Double = 0.0,
    val netProfitUsd: Double = 0.0,
    val estimatedHours: Double = 1.0,
    val paymentDelayDays: Int = 7,
    val requiredInvestmentUsd: Double = 0.0,
    val availableWorkVolume: Int = 1, // 1=Low, 2=Medium, 3=High
    val riskLevel: String = "LOW", // LOW, MEDIUM, HIGH
    val historicalSuccessRate: Double = 0.0, // 0.0 to 1.0 computed strictly from real records
    val rankScore: Double = 0.0,
    val hasGenuinePaymentHistory: Boolean = false,
    val requiresHumanApproval: Boolean = true,
    val requiredSkillsSummary: String = "",
    val paymentMethodsCsv: String = "",
    val minPayoutUsd: Double = 0.0,
    val paymentSchedule: String = "",
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 3 & 4. Platform Verification Engine (14-point audit) + Country & Payment Intelligence.
 * Never marks a platform VERIFIED_OFFICIAL merely from search appearance.
 */
@Entity(tableName = "mm_platform_verifications")
data class PlatformVerificationProfileEntity(
    @PrimaryKey val platformId: String,
    val platformName: String,
    val officialUrl: String,
    val isGenuine: Boolean,
    val acceptsSelectedCountry: Boolean,
    val registrationOpen: Boolean,
    val availableWork: String,
    val requiredSkills: String,
    val actualPaymentMethodsCsv: String, // Honest per-platform list only
    val minPayoutUsd: Double,
    val feesDescription: String,
    val paymentSchedule: String,
    val countryRestrictions: String,
    val requiresIdVerification: Boolean,
    val permitsAiAssistedWork: String, // PERMITTED, DISCLOSURE_REQUIRED, RESTRICTED, PROHIBITED, UNKNOWN
    val permitsAutomation: String, // OFFICIAL_API_ONLY, NO_AUTOMATION, SANDBOX_ONLY, UNKNOWN
    val termsAndConditionsSummary: String,
    val supportedCountriesCsv: String,
    val supportedCurrenciesCsv: String,
    val pakistanPaymentRailsCsv: String, // e.g. PAYONEER,PAKISTAN_BANK,RAAST_VIA_BANK,JAZZCASH_IF_SUPPORTED or NONE
    val globalPaymentRailsCsv: String,
    val localBankSupport: Boolean,
    val taxDocumentation: String,
    val confidenceLevel: String, // VERIFIED_OFFICIAL, OFFICIAL_INFORMATION_AVAILABLE, ELIGIBILITY_REQUIRES_CHECK, UNVERIFIED, SUSPICIOUS, REJECTED
    val verificationNotes: String,
    val lastVerifiedAt: Long = System.currentTimeMillis()
)

/**
 * 6. Autonomous Work Execution Engine:
 * Tracks the 12-stage real work pipeline from discovery to deliverable QA, approval gating,
 * permitted submission, earning recording, and payment reconciliation.
 */
@Entity(tableName = "mm_execution_jobs")
data class ExecutionJobEntity(
    @PrimaryKey val id: String,
    val opportunityId: String,
    val platformName: String,
    val categoryGroup: String,
    val jobTitle: String,
    val matchedAgentRoleId: String,
    val stage: String, // DISCOVERED, ELIGIBILITY_CHECKED, ANALYZED, ESTIMATED, MATCHED_AGENT, DELIVERABLE_PREPARED, QA_PASSED, AWAITING_HUMAN_APPROVAL, SUBMITTED, CLIENT_APPROVED, EARNING_RECORDED, RECONCILED, REJECTED
    val estimatedHours: Double,
    val estimatedApiCostUsd: Double,
    val expectedNetUsd: Double,
    val actualNetUsd: Double = 0.0,
    val deliverableArtifact: String = "",
    val qaNotes: String = "",
    val requiresHumanApproval: Boolean = true,
    val approvalReason: String = "",
    val submissionMode: String = "MANUAL_WORKFLOW", // API_INTEGRATION, AUTHORIZED_BROWSER_WORKFLOW, OFFICIAL_EXPORT, MANUAL_WORKFLOW
    val externalReference: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 7. Advanced AI Business Factory:
 * Tracks autonomous software tools, Micro-SaaS, chatbots, API services, and B2B automation units.
 */
@Entity(tableName = "mm_ai_software_ventures")
data class AiSoftwareVentureEntity(
    @PrimaryKey val id: String,
    val productName: String,
    val revenueModel: String, // MONTHLY_SUBSCRIPTION, ONE_TIME_SALE, API_USAGE_FEE, B2B_AUTOMATION_CONTRACT, LICENSED_DIGITAL_PRODUCT
    val marketNeedSummary: String,
    val competitorAnalysis: String,
    val architectureSpec: String,
    val buildStatus: String, // IDEATION, BUILDING, QA_PASSED, DOCS_READY, AWAITING_APPROVAL, PUBLISHED
    val qaTestSummary: String = "NOT_RUN",
    val documentationSummary: String = "",
    val promoCopySummary: String = "",
    val priceUsd: Double,
    val activeCustomersCount: Int = 0,
    val verifiedRevenueUsd: Double = 0.0,
    val openSupportTickets: Int = 0,
    val requiresHumanApprovalToPublish: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 8. YouTube & Content Business Pipeline:
 * Tracks legitimate topic research, original scripts, production status, copyright & YouTube policy checks.
 * Strictly forbids fake views, fake subscribers, artificial watch time, or ad click bots.
 */
@Entity(tableName = "mm_content_pipeline")
data class ContentPipelineEntity(
    @PrimaryKey val id: String,
    val channelPlatform: String, // YOUTUBE_LONG, YOUTUBE_SHORTS, NEWSLETTER, UGC_BRAND
    val niche: String,
    val originalTopic: String,
    val scriptOutline: String,
    val productionStage: String, // TOPIC_RESEARCHED, SCRIPT_DRAFTED, VOICE_VIDEO_PRODUCED, THUMBNAIL_READY, SEO_OPTIMIZED, COPYRIGHT_POLICY_CHECKED, AWAITING_APPROVAL, SCHEDULED_PUBLISH, PUBLISHED
    val voiceLicenseNote: String = "Original human/licensed voiceover required",
    val thumbnailSpec: String = "",
    val seoMetadata: String = "",
    val copyrightCheckStatus: String = "PENDING", // PENDING, PASSED_ORIGINAL, FLAGGED
    val youtubePolicyStatus: String = "PENDING", // PENDING, COMPLIANT, NEEDS_REVIEW
    val scheduledPublishAt: Long? = null,
    val authorizedChannelConnected: Boolean = false,
    val verifiedRevenueUsd: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 11. Automated Daily Operations Ledger:
 * Records daily background sweeps, status audits, rejected work detections, ranking updates, and next actions.
 */
@Entity(tableName = "mm_daily_operations")
data class DailyOperationRunEntity(
    @PrimaryKey val id: String,
    val runDateLabel: String,
    val opportunitiesDiscovered: Int,
    val platformsReverified: Int,
    val tasksDiscovered: Int,
    val activeJobsMonitored: Int,
    val rejectedWorkDetected: Int,
    val earningsReconciledCount: Int,
    val recommendedNextActions: String,
    val status: String, // COMPLETED, PARTIAL_OFFLINE, RATE_LIMITED
    val executedAt: Long = System.currentTimeMillis()
)
