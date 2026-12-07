package com.example.moneymatrix.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 1A. AI Agent Marketplaces:
 * Tracks Atto Marketplace, Execution Market, TaskMarket, Algora, Superteam Earn & verified agent marketplaces.
 * Separates crypto rewards strictly from fiat/PKR settled cash until actually converted & settled.
 */
@Entity(tableName = "mm_v3_agent_marketplace_jobs")
data class V3AgentMarketplaceJobEntity(
    @PrimaryKey val id: String,
    val marketplaceName: String,
    val officialUrl: String,
    val jobTitle: String,
    val category: String,
    val assignedAgentRoleId: String,
    val settlementAsset: String = "USD_FIAT", // USD_FIAT, USDC_CRYPTO, SOL_CRYPTO, ETH_CRYPTO
    val isCryptoSettlement: Boolean = false,
    val separateCryptoWalletRef: String = "",
    val budgetAmount: Double = 0.0,
    val estimatedFeeUsd: Double = 0.0,
    val riskControlStatus: String = "ESCROW_CHECK_REQUIRED", // LOW_RISK_ESCROW, VOLATILITY_LOCKED, REQUIRES_RISK_REVIEW
    val deliverableStatus: String = "DISCOVERED", // DISCOVERED, BUDGET_EVALUATED, DELIVERABLE_PREPARED, AWAITING_APPROVAL, SUBMITTED, SETTLED_CRYPTO_UNCONVERTED, SETTLED_FIAT_CASH, REJECTED
    val convertedPkrSettled: Double = 0.0,
    val countsAsSettledPkrIncome: Boolean = false,
    val verificationStatus: String = "OFFICIAL_INFO_AVAILABLE",
    val requiresHumanApproval: Boolean = true,
    val externalRef: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 1B. Separate Cryptocurrency Wallet & Risk Ledger:
 * Tracks crypto bounty receipts separately from bank/Raast fiat ledger; strictly requires
 * real conversion and bank settlement before counting toward settled PKR income.
 */
@Entity(tableName = "mm_v3_crypto_ledger")
data class V3CryptoLedgerEntity(
    @PrimaryKey val id: String,
    val walletLabel: String,
    val networkChain: String, // SOLANA, BASE, ETHEREUM
    val assetSymbol: String, // USDC, SOL, ETH
    val marketplaceJobId: String,
    val txHash: String,
    val tokenAmount: Double,
    val estimatedUsdAtReceipt: Double,
    val riskFlag: String = "UNCONVERTED_VOLATILITY_HOLD", // UNCONVERTED_VOLATILITY_HOLD, AUTHORIZED_CONVERSION_PENDING, CONVERTED_TO_FIAT_SETTLED
    val convertedFiatUsd: Double = 0.0,
    val convertedSettledPkr: Double = 0.0,
    val countsAsSettledCashIncome: Boolean = false,
    val bankSettlementRef: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

/**
 * 2A. API Business Factory (SaaS REST / AI APIs):
 * Covers Urdu translation, STT, TTS, Image processing, Document extraction,
 * AI research, Business automation, and Developer productivity APIs.
 */
@Entity(tableName = "mm_v3_api_products")
data class V3ApiProductEntity(
    @PrimaryKey val id: String,
    val apiName: String,
    val capabilityType: String, // URDU_TRANSLATION, SPEECH_TO_TEXT, TEXT_TO_SPEECH, IMAGE_PROCESSING, DOCUMENT_EXTRACTION, AI_RESEARCH, BUSINESS_AUTOMATION, DEV_PRODUCTIVITY
    val endpointSlug: String,
    val pricingTierName: String,
    val monthlySubscriptionUsd: Double,
    val perCallCostUsd: Double,
    val rateLimitPerMinute: Int = 60,
    val monthlyQuotaCalls: Int = 50000,
    val callsMeteredThisCycle: Int = 0,
    val activeSubscribersCount: Int = 0,
    val issuedKeysCount: Int = 0,
    val billedRevenueUsd: Double = 0.0,
    val apiStatus: String = "DRAFT", // DRAFT, TESTED, AWAITING_APPROVAL, LIVE_METERED
    val requiresHumanApproval: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 2B. API Customer Keys, Rate Limits, Metering & Invoices:
 */
@Entity(tableName = "mm_v3_api_customer_keys")
data class V3ApiCustomerKeyEntity(
    @PrimaryKey val id: String,
    val apiProductId: String,
    val customerName: String,
    val keyPreviewMasked: String, // mmk_live_••••9a2f (never store raw secret in cleartext table)
    val subscriptionPlan: String,
    val rateLimitRpm: Int = 60,
    val callsUsed: Int = 0,
    val invoiceAmountUsd: Double = 0.0,
    val invoiceStatus: String = "OPEN", // OPEN, PAID, OVERDUE
    val isRevoked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 3. Software Product Factory:
 * Chrome extensions, Android utilities, Productivity tools, AI plugins,
 * Business management software, WordPress plugins, SaaS applications.
 */
@Entity(tableName = "mm_v3_software_products")
data class V3SoftwareProductEntity(
    @PrimaryKey val id: String,
    val productName: String,
    val productFormFactor: String, // CHROME_EXTENSION, ANDROID_UTILITY, PRODUCTIVITY_TOOL, AI_PLUGIN, BUSINESS_MGMT_SW, WORDPRESS_PLUGIN, SAAS_APP
    val versionSemver: String = "1.0.0",
    val licenseModel: String = "COMMERCIAL_SUBSCRIPTION",
    val automatedTestsPassed: Boolean = false,
    val testsPassSummary: String = "",
    val documentationReady: Boolean = false,
    val licensingKeyPolicy: String = "SIGNED_DEVICE_LICENSE",
    val supportTicketsOpen: Int = 0,
    val activeLicensesCount: Int = 0,
    val verifiedSalesUsd: Double = 0.0,
    val releaseStage: String = "BUILDING", // BUILDING, TESTS_PASSED, AWAITING_RELEASE_APPROVAL, PUBLISHED, DEPRECATED
    val assignedAgentRoleId: String = "mm_agent_ai_services",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 4. Local Business Agency (Pakistan & International Markets):
 * Websites, E-commerce stores, WhatsApp Business integrations, Appointment systems,
 * Inventory software, CRM systems, AI customer support, Digital marketing.
 */
@Entity(tableName = "mm_v3_agency_projects")
data class V3AgencyProjectEntity(
    @PrimaryKey val id: String,
    val clientName: String,
    val marketRegion: String = "PK", // PK, INTL
    val serviceOffering: String, // WEBSITE, ECOMMERCE_STORE, WHATSAPP_BUSINESS, APPOINTMENT_SYSTEM, INVENTORY_SOFTWARE, CRM_SYSTEM, AI_SUPPORT, DIGITAL_MARKETING
    val quotationNumber: String,
    val quotedAmountUsd: Double,
    val contractSigned: Boolean = false,
    val requiresHumanApproval: Boolean = true,
    val maintenancePlanMonthlyUsd: Double = 0.0,
    val recurringActive: Boolean = false,
    val projectStage: String = "QUOTED", // QUOTED, AWAITING_CONTRACT_APPROVAL, CONTRACT_APPROVED, IN_DELIVERY, LIVE_MAINTENANCE
    val invoicedUsd: Double = 0.0,
    val collectedUsd: Double = 0.0,
    val assignedAgentRoleId: String = "mm_agent_freelance",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 5. Data & Media Licensing:
 * Original Urdu audio, Licensed photos, Original video footage, Educational datasets,
 * Graphics, Templates, Research guides, Digital assets.
 * Strictly blocks personal information or unauthorized copyrighted material.
 */
@Entity(tableName = "mm_v3_media_licensing")
data class V3MediaLicensingAssetEntity(
    @PrimaryKey val id: String,
    val assetTitle: String,
    val mediaType: String, // URDU_AUDIO, LICENSED_PHOTO, VIDEO_FOOTAGE, EDUCATIONAL_DATASET, GRAPHICS, TEMPLATE, RESEARCH_GUIDE, DIGITAL_ASSET
    val creatorOriginNote: String,
    val licenseTerms: String = "ROYALTY_FREE_COMMERCIAL",
    val provenanceRecordHash: String,
    val copyrightClearVerified: Boolean = false,
    val containsNoUnauthorizedPii: Boolean = false,
    val consentSigned: Boolean = false,
    val pricePerLicenseUsd: Double = 15.0,
    val licensesSoldCount: Int = 0,
    val verifiedLicensingRevenueUsd: Double = 0.0,
    val catalogStatus: String = "PROVENANCE_CHECK", // PROVENANCE_CHECK, AWAITING_APPROVAL, PUBLISHED_FOR_LICENSE, BLOCKED_COMPLIANCE
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 6. Customer Support Business (Multilingual):
 * Urdu, English, Roman Urdu + Chat, Email, Order Tracking, FAQ Automation, CRM, Tickets.
 */
@Entity(tableName = "mm_v3_support_desks")
data class V3SupportDeskAccountEntity(
    @PrimaryKey val id: String,
    val clientBusinessName: String,
    val supportedLanguagesCsv: String = "Urdu,English,Roman Urdu",
    val channelsCsv: String = "Chat,Email,OrderTracking,FAQ,Tickets",
    val monthlyRetainerUsd: Double = 0.0,
    val openTicketsCount: Int = 0,
    val resolvedTicketsCount: Int = 0,
    val csatScore: Double = 0.0,
    val privacyConsentVerified: Boolean = false,
    val piiAccessScopedOnly: Boolean = true,
    val serviceStatus: String = "ONBOARDING_PRIVACY_CHECK", // ONBOARDING_PRIVACY_CHECK, AWAITING_APPROVAL, ACTIVE_MANAGED
    val settledRetainerUsd: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 7. Business Sales & CRM:
 * Leads, clients, sales pipeline, quotes, contracts, invoices, follow-ups,
 * subscriptions, refunds & disputes with binding-agreement approval gating.
 */
@Entity(tableName = "mm_v3_crm_deals")
data class V3CrmDealEntity(
    @PrimaryKey val id: String,
    val clientName: String,
    val contactChannel: String,
    val dealTitle: String,
    val pipelineStage: String = "LEAD", // LEAD, QUOTATION_SENT, CONTRACT_PENDING_APPROVAL, CONTRACT_ACTIVE, INVOICED, SUBSCRIPTION_ACTIVE, DISPUTE_OR_REFUND, WON_SETTLED, LOST
    val quotationUsd: Double = 0.0,
    val invoiceNumber: String = "",
    val contractApprovedByHuman: Boolean = false,
    val bindingAgreementGate: Boolean = true,
    val followUpDueAt: Long = System.currentTimeMillis() + 86_400_000L,
    val subscriptionRecurring: Boolean = false,
    val refundOrDisputeAmountUsd: Double = 0.0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 8. Financial & Legal Compliance Ledger:
 * Country-specific tax records, business expenses, export docs, invoices,
 * refund accounting, currency reconciliation, compliance reminders.
 * Strictly prohibits counting grants, promo credits, or unconverted crypto as settled PKR income.
 */
@Entity(tableName = "mm_v3_financial_legal")
data class V3FinancialLegalRecordEntity(
    @PrimaryKey val id: String,
    val recordCategory: String, // COUNTRY_TAX_RECORD, BUSINESS_EXPENSE, EXPORT_DOC, INVOICE_RECORD, REFUND_ACCOUNTING, CURRENCY_RECONCILIATION, COMPLIANCE_REMINDER
    val countryCode: String = "PK",
    val title: String,
    val referenceNumber: String,
    val sourceAssetType: String = "FIAT_BANK_SETTLED", // FIAT_BANK_SETTLED, GRANT_NON_CASH, PROMO_CREDIT, CRYPTO_UNCONVERTED
    val originalCurrency: String = "USD",
    val originalAmount: Double = 0.0,
    val settledPkrAmount: Double = 0.0,
    val countsAsSettledPkrIncome: Boolean = false,
    val taxRatePct: Double = 0.0,
    val taxDueUsd: Double = 0.0,
    val complianceDueAt: Long = 0L,
    val status: String = "OPEN_REMINDER", // OPEN_REMINDER, FILED, RECONCILED, BLOCKED_UNCONVERTED
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 10. Permanent Opportunity Hunter Registry:
 * Stores verified external opportunities from official sites, marketplaces, GitHub, Hugging Face.
 */
@Entity(tableName = "mm_v3_opportunity_hunts")
data class V3OpportunityHuntEntity(
    @PrimaryKey val id: String,
    val title: String,
    val opportunityType: String, // PAID_TASK, CLIENT_PROJECT, AGENT_MARKETPLACE, SOFTWARE_MARKET, DIGITAL_PRODUCT, AI_BUSINESS, DATA_LICENSING, LOCAL_CONTRACT
    val platformOrSource: String,
    val sourceUrl: String,
    val hunterChannel: String, // OFFICIAL_WEBSITE, GITHUB_API, HUGGINGFACE_API, MARKETPLACE_CATALOG
    val countryEligibility: String = "PK,GLOBAL",
    val paymentEvidence: String,
    val integrationStatus: String = "DISCOVERED", // DISCOVERED, VERIFIED_INTEGRABLE, ACTIVE_INTEGRATED, REJECTED_UNVERIFIED
    val verifiedAuthentic: Boolean = false,
    val estimatedMarginUsd: Double = 0.0,
    val assignedAgentRoleId: String = "mm_agent_scout",
    val discoveredAt: Long = System.currentTimeMillis()
)
