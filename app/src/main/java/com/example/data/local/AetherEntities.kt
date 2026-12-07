package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "agents")
data class AgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val department: String,
    val roleTitle: String,
    val modelProvider: String,
    val modelId: String,
    val permissionsCsv: String,
    val status: String, // ACTIVE, IDLE, PAUSED, SANDBOX
    val tasksCompleted: Int = 0,
    val tasksFailed: Int = 0,
    val qualityScore: Double = 1.0,
    val isCustomCreated: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val department: String,
    val assignedAgentId: String,
    val status: String, // QUEUED, RUNNING, AWAITING_APPROVAL, COMPLETED, FAILED, RECOVERING, PAUSED
    val priority: Int = 2,
    val verificationEvidence: String = "",
    val errorMessage: String = "",
    val requiresApproval: Boolean = false,
    val approvalCategory: String = "NONE",
    val dependsOnIdsCsv: String = "",
    val deadlineAt: Long? = null,
    val checkpointStep: Int = 0,
    val checkpointData: String = "",
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val nextRetryAt: Long = 0L,
    val resultSummary: String = "",
    val policyTier: String = "A_SAFE_AUTONOMOUS",
    val estimatedCostUsd: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "platforms")
data class PlatformEntity(
    @PrimaryKey val id: String,
    val name: String,
    val officialUrl: String,
    val category: String,
    val acceptsPakistan: Boolean,
    val registrationRequirements: String,
    val paymentMethods: String,
    val feesDescription: String,
    val taskAvailability: String,
    val earningPotentialNote: String,
    val competitionLevel: String,
    val automationPolicy: String,
    val termsSummary: String,
    val verificationStatus: String, // UNVERIFIED, VERIFIED_ELIGIBLE, RESTRICTED
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "digital_products")
data class DigitalProductEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val description: String,
    val artifactSpec: String,
    val testStatus: String, // UNTESTED, PASSED, FAILED
    val listingStatus: String, // DRAFT, AWAITING_APPROVAL, PUBLISHED
    val priceUsd: Double = 0.0,
    val version: String = "0.1.0",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "client_leads")
data class ClientLeadEntity(
    @PrimaryKey val id: String,
    val clientName: String,
    val platformName: String,
    val projectTitle: String,
    val stage: String, // DISCOVERED, PROPOSAL_DRAFTED, AWAITING_APPROVAL, SUBMITTED, ACTIVE, DELIVERED
    val proposalDraft: String,
    val budgetNote: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "finance_entries")
data class FinanceEntryEntity(
    @PrimaryKey val id: String,
    val entryType: String, // INCOME_VERIFIED, INCOME_PENDING, EXPENSE
    val amountUsd: Double,
    val sourcePlatform: String,
    val description: String,
    val evidenceRef: String,
    val isApproved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_entries")
data class MemoryEntryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val content: String,
    val confidenceScore: Double,
    val evidenceSummary: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "approval_requests")
data class ApprovalRequestEntity(
    @PrimaryKey val id: String,
    val actionType: String,
    val title: String,
    val summary: String,
    val requestedByAgent: String,
    val payloadPreview: String,
    val status: String, // PENDING, APPROVED, REJECTED
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actor: String,
    val action: String,
    val target: String,
    val policyResult: String, // ALLOWED, BLOCKED, APPROVAL_REQUIRED
    val details: String,
    val policyTier: String = "A_SAFE_AUTONOMOUS",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "api_slots")
data class ApiSlotEntity(
    @PrimaryKey val id: String,
    val label: String,
    val providerType: String,
    val baseUrl: String,
    val modelId: String,
    val priorityOrder: Int,
    val isFreeTier: Boolean,
    val isEnabled: Boolean,
    val lastTestStatus: String = "NOT_TESTED",
    val lastTestLatencyMs: Long = 0L,
    val requestsCount: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val secretAlias: String,
    val lastSuccessAtMs: Long = 0L,
    val lastErrorDetail: String = "",
    val successCount: Int = 0,
    val errorCount: Int = 0,
    val discoveredModelsSummary: String = ""
)

@Entity(tableName = "tool_registry")
data class ToolRegistryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val sourceUrl: String,
    val licenseName: String,
    val version: String,
    val description: String,
    val compatibilityNote: String,
    val testPassed: Boolean = false,
    val permissionsCsv: String = "",
    val dependenciesCsv: String = "",
    val healthStatus: String = "UNVERIFIED",
    val lastCheckedAt: Long = 0L,
    val securityReviewNote: String = "",
    val prUrlOrBranch: String = "",
    val ciSandboxRunId: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_history")
data class BrowserHistoryEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val actionType: String,
    val targetSelector: String,
    val verificationResult: String,
    val verifiedSuccess: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sender: String,
    val agentName: String,
    val content: String,
    val modelUsed: String,
    val isNotice: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

// --- EXTENSION ENTITIES (PARTS 20 - 32) ---

@Entity(tableName = "agent_messages")
data class AgentMessageEntity(
    @PrimaryKey val id: String,
    val fromAgent: String,
    val toAgent: String,
    val protocol: String, // MCP, A2A
    val messageType: String, // TOOL_DISCOVERY, TOOL_CALL, ASSIST_REQUEST, DELEGATION, RESULT, STATUS
    val payload: String,
    val permissionChecked: Boolean,
    val allowed: Boolean,
    val supervisedByCeo: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "trace_spans")
data class TraceSpanEntity(
    @PrimaryKey val id: String,
    val traceId: String,
    val parentSpanId: String,
    val agentName: String,
    val stage: String,
    val modelUsed: String,
    val tokensIn: Int,
    val tokensOut: Int,
    val costUsd: Double,
    val durationMs: Long,
    val status: String, // OK, ERROR, BLOCKED, NOTICE
    val errorDetail: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "research_citations")
data class ResearchCitationEntity(
    @PrimaryKey val id: String,
    val query: String,
    val sourceUrl: String,
    val title: String,
    val licenseName: String,
    val isVerifiedFact: Boolean,
    val evidenceNote: String,
    val outdatedDepsNote: String = "",
    val researchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sandbox_projects")
data class SandboxProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val branchName: String,
    val codeSummary: String,
    val testResult: String,
    val staticCheckResult: String,
    val vulnerabilityCheck: String,
    val status: String, // SANDBOX_DRAFT, TEST_FAILED, READY_FOR_APPROVAL, APPROVED_DEPLOYED, ROLLED_BACK
    val rollbackSnapshot: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "benchmark_runs")
data class BenchmarkRunEntity(
    @PrimaryKey val id: String,
    val agentId: String,
    val agentVersion: String,
    val accuracyScore: Double,
    val securityScore: Double,
    val hallucinationRate: Double,
    val costEfficiencyScore: Double,
    val passed: Boolean,
    val notes: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val sha256Checksum: String,
    val recordCount: Int,
    val encrypted: Boolean,
    val verifiedRestore: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "support_tickets")
data class SupportTicketEntity(
    @PrimaryKey val id: String,
    val customerName: String,
    val productOrProject: String,
    val subject: String,
    val status: String, // OPEN, DRAFTED, RESOLVED, REFUND_REVIEW
    val draftReply: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cycle_runs")
data class CycleRunEntity(
    @PrimaryKey val id: String,
    val stepNumber: Int,
    val stepName: String,
    val status: String, // PENDING, RUNNING, COMPLETED, BLOCKED, AWAITING_APPROVAL
    val evidence: String,
    val updatedAt: Long = System.currentTimeMillis()
)

// --- REAL EARNINGS, BANKING & WITHDRAWAL ENTITIES ---

@Entity(tableName = "payment_accounts")
data class PaymentAccountEntity(
    @PrimaryKey val id: String,
    val providerType: String, // JAZZCASH, EASYPAISA, RAAST, PAKISTAN_BANK, PAYONEER, WISE, PAYPAL, OTHER
    val accountLabel: String,
    val encryptedAccountNumber: String,
    val maskedIdentifier: String,
    val bankOrProviderName: String,
    val currency: String = "USD",
    val isVerified: Boolean = false,
    val verificationNotes: String = "",
    val isDefault: Boolean = false,
    val accountHolderName: String = "",
    val raastId: String = "",
    val iban: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "earning_records")
data class EarningRecordEntity(
    @PrimaryKey val id: String,
    val platformName: String,
    val platformAccount: String,
    val taskId: String,
    val transactionId: String,
    val grossAmount: Double,
    val platformFees: Double,
    val netAmount: Double,
    val currency: String = "USD",
    val exchangeRateToPkr: Double = 278.50,
    val amountUsd: Double,
    val amountPkr: Double,
    val status: String, // ESTIMATED, IN_PROGRESS, SUBMITTED, APPROVED, PENDING_PAYOUT, PAID, WITHDRAWABLE, WITHDRAWN, REJECTED
    val dateReceived: Long? = null,
    val paymentReference: String = "",
    val receiptOrEvidence: String = "",
    val verificationStatus: String = "UNVERIFIED", // UNVERIFIED, PENDING_REVIEW, VERIFIED, MISMATCH_FLAGGED
    val payerName: String = "",
    val earningCategory: String = "",
    val responsibleAgentId: String = "",
    val settlementStatus: String = "PENDING", // PENDING, VERIFIED, SETTLED, WITHDRAWN, DISPUTED, REVERSED
    val verificationDate: Long? = null,
    val idempotencyKey: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "withdrawal_requests")
data class WithdrawalRequestEntity(
    @PrimaryKey val id: String,
    val platformName: String,
    val receivingAccountId: String,
    val receivingAccountMasked: String,
    val receivingProvider: String,
    val grossAmountUsd: Double,
    val feeAmountUsd: Double,
    val netAmountUsd: Double,
    val exchangeRateToPkr: Double = 278.50,
    val netAmountPkr: Double,
    val status: String, // REQUESTED, UNDER_REVIEW, APPROVED, PROCESSING, COMPLETED, PAID, FAILED, REJECTED, CANCELLED, REVERSED
    val requestReference: String,
    val processingTimeEst: String = "1-3 Business Days",
    val minRequirementUsd: Double = 10.0,
    val receiptRef: String = "",
    val failureReason: String = "",
    val taxAmountUsd: Double = 0.0,
    val idempotencyKey: String = "",
    val approvedBy: String = "",
    val approvalNotes: String = "",
    val providerTransactionId: String = "",
    val requestedAt: Long = System.currentTimeMillis(),
    val confirmedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payment_receipts")
data class PaymentReceiptEntity(
    @PrimaryKey val id: String,
    val earningId: String? = null,
    val withdrawalId: String? = null,
    val transactionRef: String,
    val receiptType: String, // PDF, SCREENSHOT, INVOICE, STATEMENT
    val fileName: String,
    val fileUriOrPath: String,
    val sha256Hash: String,
    val confirmedDate: Long = System.currentTimeMillis(),
    val actualNetReceived: Double,
    val currency: String = "USD",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reconciliation_records")
data class ReconciliationRecordEntity(
    @PrimaryKey val id: String,
    val itemType: String, // EARNING, WITHDRAWAL, BANK_DEPOSIT, PLATFORM_STATEMENT
    val referenceId: String,
    val platformOrProvider: String,
    val externalReference: String,
    val reportedAmount: Double,
    val actualReceivedAmount: Double,
    val discrepancyAmount: Double,
    val currency: String = "USD",
    val reconciliationStatus: String, // MATCHED, PARTIALLY_MATCHED, MISSING, DUPLICATE, DISPUTED, REQUIRES_REVIEW, SETTLED
    val discrepancyReason: String = "",
    val evidenceRef: String = "",
    val auditedByAgent: String = "mm_agent_profit_intelligence",
    val reconciledAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "payment_provider_configs")
data class PaymentProviderConfigEntity(
    @PrimaryKey val providerKey: String, // JAZZCASH, EASYPAISA, RAAST, PAYONEER, PAKISTAN_BANK
    val displayName: String,
    val isEnabled: Boolean = false,
    val isSandboxMode: Boolean = true,
    val merchantIdOrEmail: String = "",
    val apiKeyOrPasswordAlias: String = "",
    val webhookSecretAlias: String = "",
    val endpointUrl: String = "",
    val connectionStatus: String = "UNCONFIGURED", // UNCONFIGURED, CONFIG_SAVED, SANDBOX_READY, LIVE_VERIFIED, ERROR
    val onboardingRequirements: String = "",
    val lastDiagnosticsNote: String = "",
    val lastTestedAt: Long = 0L
)

@Entity(tableName = "financial_alerts")
data class FinancialAlertEntity(
    @PrimaryKey val id: String,
    val alertType: String, // NEW_PAYMENT_DETECTED, PAYMENT_VERIFIED, PAYMENT_SETTLED, PAYMENT_MISSING, DISCREPANCY_FLAGGED, WITHDRAWAL_REQUESTED, WITHDRAWAL_APPROVED, WITHDRAWAL_PROCESSING, WITHDRAWAL_COMPLETED, WITHDRAWAL_FAILED, SUSPICIOUS_ACTIVITY, PROVIDER_ERROR
    val title: String,
    val message: String,
    val severity: String, // INFO, SUCCESS, WARNING, CRITICAL
    val relatedEntityId: String = "",
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "double_entry_ledger")
data class DoubleEntryLedgerEntity(
    @PrimaryKey val id: String,
    val transactionRef: String,
    val debitAccount: String, // ASSETS:WITHDRAWABLE_CASH, ASSETS:RESERVED_WITHDRAWALS, EXPENSES:PLATFORM_FEES
    val creditAccount: String, // REVENUE:ADS_WATCHING, LIABILITIES:PAYOUT_PAYABLE
    val amount: Double,
    val currency: String = "USD",
    val description: String,
    val sourceId: String,
    val timestamp: Long = System.currentTimeMillis()
)

// --- AUTONOMOUS CEO, SELF-HEALING, RESEARCH & GITHUB CI/CD ENTITIES (DB v5) ---

@Entity(tableName = "healing_incidents")
data class HealingIncidentEntity(
    @PrimaryKey val id: String,
    val component: String,
    val category: String, // CRASH, API_ERROR, AGENT_FAILURE, NETWORK, DATABASE, WORKER, STORAGE_MEMORY, CONFIG, GITHUB_CI, SCHEDULE
    val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
    val errorMessage: String,
    val diagnosticDetails: String = "",
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val backoffDelayMs: Long = 0L,
    val status: String, // DETECTED, RECOVERING, VERIFIED_RECOVERED, ESCALATED_FAILED
    val recoveryAction: String = "",
    val healthCheckVerified: Boolean = false,
    val localizedReport: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
)

@Entity(tableName = "decision_records")
data class CeoDecisionEntity(
    @PrimaryKey val id: String,
    val cycleId: String,
    val stage: String, // OBSERVE, RESEARCH, ANALYZE, PLAN, ASSIGN, EXECUTE, TEST, MEASURE, LEARN, IMPROVE
    val objective: String,
    val reasoning: String,
    val epistemicTag: String, // VERIFIED_FACT, ESTIMATE, PREDICTION, UNKNOWN, FAILED_ASSUMPTION
    val assumptions: String = "",
    val evidence: String = "",
    val outcome: String = "PENDING", // PENDING, SUCCEEDED, FAILED, ADAPTED
    val lessonLearned: String = "",
    val confidenceScore: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "market_opportunities")
data class MarketOpportunityEntity(
    @PrimaryKey val id: String,
    val domain: String,
    val platformName: String,
    val officialUrl: String,
    val demandSignal: String,
    val targetCustomers: String,
    val competitors: String,
    val pricingAndFees: String,
    val pakistanEligibility: String,
    val payoutRails: String,
    val requiredSkillsTools: String,
    val estimatedDevCostUsd: String,
    val risksAndScamWarnings: String,
    val evidenceUrls: String,
    val nextAction: String,
    val epistemicTag: String, // VERIFIED_FACT, ESTIMATE, UNKNOWN
    val discoveredAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "github_ci_runs")
data class GitHubCiRunEntity(
    @PrimaryKey val id: String,
    val repository: String,
    val branch: String,
    val workflowName: String,
    val runId: Long,
    val commitSha: String,
    val status: String,
    val conclusion: String,
    val htmlUrl: String,
    val artifactUrl: String = "",
    val apkType: String = "DEBUG", // DEBUG, RELEASE
    val verifiedSha1: String = "",
    val verifiedSha256: String = "",
    val errorLogSummary: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

// --- PHASE 2: RELEASE HISTORY, TRUSTED SIGNING IDENTITY & TOOL VERSION HISTORY (DB v7) ---

@Entity(tableName = "release_history")
data class ReleaseHistoryEntity(
    @PrimaryKey val id: String,
    val runId: Long,
    val versionName: String,
    val versionCode: Long,
    val releaseDateMs: Long,
    val releaseDateIso: String,
    val commitSha: String,
    val applicationId: String,
    val sha1: String,
    val sha256: String,
    val buildResult: String,
    val artifactLink: String,
    val fingerprintMatchesRuntime: Boolean,
    val sourceJson: String = "",
    val verifiedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "trusted_signing_identities")
data class TrustedSigningIdentityEntity(
    @PrimaryKey val id: String = "primary_app_signer",
    val applicationId: String,
    val sha1Normalized: String,
    val sha256Normalized: String,
    val firstVerifiedAt: Long,
    val lastVerifiedAt: Long,
    val releaseBlocked: Boolean = false,
    val pendingCandidateSha1: String = "",
    val pendingCandidateSha256: String = "",
    val lastStatusMessage: String = ""
)

@Entity(tableName = "tool_version_history")
data class ToolVersionHistoryEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val toolName: String,
    val version: String,
    val permissionsCsv: String,
    val dependenciesCsv: String,
    val licenseName: String,
    val healthStatus: String,
    val securityReviewNote: String,
    val prBranch: String,
    val testsPassed: Boolean,
    val recordedAt: Long = System.currentTimeMillis()
)
