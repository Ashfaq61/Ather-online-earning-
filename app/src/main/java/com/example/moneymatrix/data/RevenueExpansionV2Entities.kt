package com.example.moneymatrix.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A. Physical AI Data Collection:
 * Robotics first-person, household, shop/retail, workshop/mechanical, agriculture,
 * Urdu/Punjabi speech transcription, and image/video annotation.
 * Enforces explicit consent and PII redaction prior to submission.
 */
@Entity(tableName = "mm_physical_ai_contracts")
data class PhysicalAiCollectionEntity(
    @PrimaryKey val id: String,
    val providerName: String, // e.g., NexOrbit AI, defined.ai, Scale/Outlier Linguistics
    val officialUrl: String,
    val domainTrack: String, // FIRST_PERSON_VIDEO, HOUSEHOLD_TASK, SHOP_RETAIL, WORKSHOP_MECHANICAL, AGRICULTURE_FARMING, URDU_PUNJABI_TRANSCRIPTION, IMAGE_VIDEO_ANNOTATION
    val taskTitle: String,
    val ratePerHourUsd: Double,
    val acceptedFootageHours: Double = 0.0,
    val pendingReviewHours: Double = 0.0,
    val qualityApprovalRate: Double = 0.0, // 0.0..1.0 real acceptance ratio
    val actualSettledUsd: Double = 0.0,
    val consentSigned: Boolean = false,
    val piiRedacted: Boolean = false,
    val countryEligiblePk: Boolean = true,
    val paymentRailsCsv: String,
    val verificationStatus: String, // VERIFIED_OFFICIAL, ELIGIBILITY_REQUIRES_CHECK, UNVERIFIED
    val stage: String = "SCOPED", // SCOPED, CONSENT_VERIFIED, CAPTURED_PII_CLEANED, AWAITING_APPROVAL, SUBMITTED, APPROVED, SETTLED, REJECTED
    val externalRef: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * B. Cybersecurity Revenue (Ethical Security Research Center):
 * HackerOne, Bugcrowd, Immunefi, Authorized VDP, Paid Security Audits.
 * Strictly requires in-scope confirmation and explicit authorization; zero unauthorized exploitation.
 */
@Entity(tableName = "mm_security_programs")
data class SecurityBountyProgramEntity(
    @PrimaryKey val id: String,
    val platformName: String, // HackerOne, Bugcrowd, Immunefi, Authorized VDP, Direct Audit
    val programName: String,
    val officialProgramUrl: String,
    val programType: String, // BUG_BOUNTY, AUTHORIZED_VDP, PAID_AUDIT, SECURITY_TESTING_CONTRACT
    val authorizedScopeDomainsCsv: String,
    val outOfScopeRestrictions: String,
    val inScopeConfirmed: Boolean = false,
    val explicitAuthorizationRef: String = "",
    val minBountyUsd: Double = 0.0,
    val verifiedRewardCapUsd: Double = 0.0,
    val submissionSeverity: String = "NONE", // NONE, LOW, MEDIUM, HIGH, CRITICAL
    val reportTitle: String = "",
    val stage: String = "SCOPED", // SCOPED, TESTING_IN_SCOPE, REPORT_DRAFTED, HUMAN_APPROVAL_REQUIRED, SUBMITTED, ACCEPTED, REWARD_SETTLED, REJECTED
    val actualRewardUsd: Double = 0.0,
    val paymentRailsCsv: String = "PAYONEER,BANK_WIRE",
    val acceptsPakistan: Boolean = true,
    val lastVerifiedAt: Long = System.currentTimeMillis()
)

/**
 * C. AI Agent Marketplace:
 * Service listings published by Money Matrix specialist agents with human CEO approval.
 */
@Entity(tableName = "mm_agent_market_listings")
data class AgentMarketplaceListingEntity(
    @PrimaryKey val id: String,
    val marketplaceName: String, // Fiverr Pro, Upwork Catalog, RapidAPI Hub, Direct B2B Portal, Hugging Face API
    val serviceCategory: String, // RESEARCH_SERVICES, DOCUMENT_PROCESSING, SOFTWARE_DEVELOPMENT, DATA_ANALYSIS, BUSINESS_AUTOMATION, CUSTOMER_SUPPORT_AUTOMATION, API_SERVICE
    val listingTitle: String,
    val assignedAgentRoleId: String,
    val apiConnectionMode: String = "MANUAL_LISTING", // OFFICIAL_API_CONNECTED, WEBHOOK_READY, MANUAL_LISTING
    val priceUsd: Double,
    val marketplaceFeePct: Double = 10.0,
    val activeClientsCount: Int = 0,
    val activeContractsCount: Int = 0,
    val deliveredOrdersCount: Int = 0,
    val actualSettledUsd: Double = 0.0,
    val listingStatus: String = "DRAFT", // DRAFT, AWAITING_APPROVAL, PUBLISHED, PAUSED
    val requiresHumanApproval: Boolean = true,
    val lastContractRef: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * D. Compute & GPU Rental:
 * Evaluates Vast.ai, Salad, etc. Checking hardware, power rates, network, and net profitability.
 * Strictly prevents recommending standard Android phones for GPU rental.
 */
@Entity(tableName = "mm_compute_gpu_nodes")
data class ComputeGpuNodeEntity(
    @PrimaryKey val id: String,
    val marketplaceName: String, // Vast.ai, Salad, Akash
    val officialUrl: String,
    val nodeLabel: String,
    val deviceClass: String, // ANDROID_PHONE, LAPTOP_CONSUMER, DEDICATED_GPU_RIG, COLOCATED_SERVER
    val gpuModel: String,
    val vramGb: Int,
    val systemRamGb: Int,
    val storageGb: Int,
    val hasDiscreteCudaGpu: Boolean,
    val networkMbps: Int,
    val powerDrawWatts: Int,
    val electricityRatePerKwhUsd: Double,
    val grossHourlyRateUsd: Double,
    val platformFeePct: Double,
    val estimatedUptimePct: Double,
    val estimatedNetMonthlyUsd: Double,
    val countryEligible: Boolean,
    val recommendationVerdict: String, // RECOMMENDED_PROFITABLE, UNPROFITABLE_BELOW_POWER_COST, BLOCKED_UNSUITABLE_HARDWARE, ELIGIBILITY_RESTRICTED
    val diagnosticReason: String,
    val actualSettledUsd: Double = 0.0,
    val rentalActive: Boolean = false,
    val lastEvaluatedAt: Long = System.currentTimeMillis()
)

/**
 * E. Game Testing:
 * PlaytestCloud, GameTester, and verified Android/PC game playtest tracking.
 */
@Entity(tableName = "mm_game_testing_projects")
data class GameTestingProjectEntity(
    @PrimaryKey val id: String,
    val platformName: String, // PlaytestCloud, GameTester, Antidote
    val officialUrl: String,
    val projectTitle: String,
    val targetDevice: String, // ANDROID, PC, ANDROID_AND_PC
    val invitationStatus: String = "OPEN_APPLICATION", // OPEN_APPLICATION, INVITED, ELIGIBILITY_CHECKED, TEST_COMPLETED, FEEDBACK_SUBMITTED, ACCEPTED, PAID, REJECTED
    val countryEligiblePk: Boolean,
    val payoutPerTestUsd: Double,
    val estimatedDurationMinutes: Int,
    val ndaRequired: Boolean = true,
    val feedbackNotes: String = "",
    val paymentMethod: String = "PAYONEER_OR_PAYPAL",
    val actualPaidUsd: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * F. Open-Source Bounties:
 * GitHub issue bounties, BountyHub, Algora, OSS Fund, make.fun funded coding challenges.
 * Tracks open status, real escrow funding, agent assignment, tests passing, plagiarism checks.
 */
@Entity(tableName = "mm_opensource_bounties")
data class OpenSourceBountyEntity(
    @PrimaryKey val id: String,
    val sourcePlatform: String, // GITHUB_ISSUE_BOUNTY, BOUNTYHUB, ALGORA_OSS, OSS_FUND, MAKE_FUN
    val repositoryOrOrg: String,
    val issueNumberOrRef: String,
    val issueUrl: String,
    val title: String,
    val requiredLanguage: String,
    val isIssueStillOpen: Boolean = true,
    val fundingVerified: Boolean = false,
    val rewardAmountUsd: Double,
    val assignedAgentRoleId: String = "mm_agent_freelance",
    val stage: String = "DISCOVERED", // DISCOVERED, CLAIM_APPROVED, IMPLEMENTING, TESTS_PASSED, AWAITING_PR_APPROVAL, PR_SUBMITTED, MERGED_PAID, REJECTED
    val unitTestsPassed: Boolean = false,
    val plagiarismFreeVerified: Boolean = false,
    val prUrl: String = "",
    val actualSettledUsd: Double = 0.0,
    val lastVerifiedAt: Long = System.currentTimeMillis()
)

/**
 * G. Grants & Startup Credits:
 * Strictly separates CASH_GRANT vs CLOUD_CREDITS vs NON_CASH_SUPPORT vs EQUITY_BASED_FUNDING.
 * Cloud credits NEVER count as withdrawable cash.
 */
@Entity(tableName = "mm_grants_credits")
data class GrantAndCreditEntity(
    @PrimaryKey val id: String,
    val providerName: String, // Google for Startups, Microsoft for Startups, AWS Activate, NLnet Foundation, Sovereign Tech Fund
    val programTitle: String,
    val officialUrl: String,
    val fundingCategory: String, // CASH_GRANT, CLOUD_CREDITS, NON_CASH_SUPPORT, EQUITY_BASED_FUNDING
    val awardValueUsd: Double,
    val countsAsWithdrawableCash: Boolean = false, // Must be false for CLOUD_CREDITS, NON_CASH_SUPPORT, EQUITY_BASED_FUNDING
    val acceptsSelectedCountry: Boolean = true,
    val eligibilityCriteria: String,
    val applicationStatus: String = "ELIGIBILITY_REVIEW", // ELIGIBILITY_REVIEW, DRAFT_PREPARED, AWAITING_APPROVAL, SUBMITTED, AWARDED, EXPIRED, REJECTED
    val deadlineIso: String = "ROLLING",
    val actualCashReceivedUsd: Double = 0.0,
    val lastVerifiedAt: Long = System.currentTimeMillis()
)

/**
 * H. Social Media Revenue Intelligence:
 * Monitors official country-specific monetization availability & account compliance
 * across YouTube, Facebook Stars, Snapchat, TikTok, and Instagram.
 * Zero VPN / fake region / artificial engagement allowed.
 */
@Entity(tableName = "mm_social_monetization")
data class SocialMonetizationProgramEntity(
    @PrimaryKey val id: String,
    val platformName: String, // YouTube Partner Program, Facebook Stars, Snapchat Creator Monetization, TikTok Creator Rewards, Instagram Monetization
    val officialDocsUrl: String,
    val monitoredCountryCode: String, // e.g., PK, US, UK, AE
    val officiallyEligibleInCountry: Boolean,
    val eligibilitySummary: String,
    val requiredFollowersOrSubs: Int,
    val requiredWatchOrViews: Int,
    val currentAccountFollowers: Int = 0,
    val currentAccountWatchOrViews: Int = 0,
    val twoFactorEnabled: Boolean = true,
    val policyStrikesCount: Int = 0,
    val accountComplianceStatus: String = "NEEDS_DIAGNOSTIC", // ELIGIBLE_AND_COMPLIANT, THRESHOLD_IN_PROGRESS, COUNTRY_RESTRICTED, POLICY_BLOCKED
    val payoutRailForCountry: String,
    val verifiedPayoutUsd: Double = 0.0,
    val lastVerifiedAt: Long = System.currentTimeMillis()
)
