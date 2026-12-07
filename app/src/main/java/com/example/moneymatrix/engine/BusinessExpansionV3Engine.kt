package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.ApprovalRequestEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.EarningRecordEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.V3AgencyProjectEntity
import com.example.moneymatrix.data.V3AgentMarketplaceJobEntity
import com.example.moneymatrix.data.V3ApiCustomerKeyEntity
import com.example.moneymatrix.data.V3ApiProductEntity
import com.example.moneymatrix.data.V3CrmDealEntity
import com.example.moneymatrix.data.V3CryptoLedgerEntity
import com.example.moneymatrix.data.V3FinancialLegalRecordEntity
import com.example.moneymatrix.data.V3MediaLicensingAssetEntity
import com.example.moneymatrix.data.V3OpportunityHuntEntity
import com.example.moneymatrix.data.V3SoftwareProductEntity
import com.example.moneymatrix.data.V3SupportDeskAccountEntity
import java.security.MessageDigest
import java.util.UUID

/**
 * MONEY MATRIX EMPIRE — BUSINESS EXPANSION V3 ENGINE
 * Autonomous Global Digital Company (Modules 1–10):
 * - AI Agent Marketplaces (Atto, Execution Market, TaskMarket, Algora, Superteam Earn)
 * - Separate Crypto Wallet & Volatility Risk Ledger (never conflated with settled PKR cash)
 * - API Business Factory (Urdu translation, STT, TTS, Image, Doc Extraction, AI Research, Automation, Dev)
 * - Software Product Factory (Chrome ext, Android utility, Productivity, AI plugin, Biz MGMT, WordPress, SaaS)
 * - Local Business Agency (PK & International)
 * - Data & Media Licensing (with provenance hash + PII/copyright firewall)
 * - Multilingual Customer Support Desk (Urdu, English, Roman Urdu + scoped privacy)
 * - Business Sales & CRM (binding-contract human approval gate)
 * - Country-Specific Financial, Tax & Legal Compliance + P&L Engine
 * - Permanent Opportunity Hunter (GitHub, Hugging Face, Official Marketplaces)
 */
class BusinessExpansionV3Engine(
    private val dao: AetherDao,
    private val researchClient: OpenSourceResearchClient
) {
    data class V3PnlSummary(
        val settledPkrRevenue: Double,
        val settledUsdEquivalent: Double,
        val operatingExpensesUsd: Double,
        val netProfitUsd: Double,
        val netProfitPkr: Double,
        val estimatedTaxDueUsd: Double,
        val unconvertedCryptoHoldUsd: Double,
        val excludedGrantsAndPromoUsd: Double,
        val topMarginServiceTrack: String
    )

    data class OpportunityHunterSummary(
        val githubHunts: Int,
        val huggingFaceHunts: Int,
        val officialSitesVerified: Int,
        val totalPersisted: Int
    )

    suspend fun seedExpansionV3IfEmpty(selectedCountryCode: String = "PK") {
        val cc = selectedCountryCode.trim().uppercase().ifBlank { "PK" }
        val now = System.currentTimeMillis()

        if (dao.getV3AgentMarketJobsOnce().isEmpty()) {
            dao.upsertV3AgentMarketJobs(
                listOf(
                    V3AgentMarketplaceJobEntity(
                        id = "v3_mkt_atto",
                        marketplaceName = "Atto Marketplace",
                        officialUrl = "https://atto.market",
                        jobTitle = "Autonomous AI Agent Task Discovery & Structured API Research",
                        category = "AI_RESEARCH_AUTOMATION",
                        assignedAgentRoleId = "mm_agent_freelance",
                        settlementAsset = "USD_FIAT",
                        isCryptoSettlement = false,
                        budgetAmount = 75.0,
                        estimatedFeeUsd = 7.50,
                        riskControlStatus = "ESCROW_CHECK_REQUIRED",
                        deliverableStatus = "DISCOVERED",
                        countsAsSettledPkrIncome = false,
                        verificationStatus = "OFFICIAL_INFO_AVAILABLE",
                        updatedAt = now
                    ),
                    V3AgentMarketplaceJobEntity(
                        id = "v3_mkt_exec",
                        marketplaceName = "Execution Market",
                        officialUrl = "https://execution.market",
                        jobTitle = "B2B Document Parsing & Verification Agent Contract",
                        category = "DOCUMENT_PROCESSING",
                        assignedAgentRoleId = "mm_agent_ai_services",
                        settlementAsset = "USD_FIAT",
                        isCryptoSettlement = false,
                        budgetAmount = 110.0,
                        estimatedFeeUsd = 11.0,
                        riskControlStatus = "ESCROW_CHECK_REQUIRED",
                        deliverableStatus = "DISCOVERED",
                        countsAsSettledPkrIncome = false,
                        verificationStatus = "OFFICIAL_INFO_AVAILABLE",
                        updatedAt = now
                    ),
                    V3AgentMarketplaceJobEntity(
                        id = "v3_mkt_taskmarket",
                        marketplaceName = "TaskMarket",
                        officialUrl = "https://taskmarket.ai",
                        jobTitle = "Structured QA Evaluation & Multilingual Prompt Testing",
                        category = "QA_AND_EVALUATION",
                        assignedAgentRoleId = "mm_agent_reviews",
                        settlementAsset = "USDC_CRYPTO",
                        isCryptoSettlement = true,
                        separateCryptoWalletRef = "CRYPTO_SEGREGATED_WALLET_REQUIRED",
                        budgetAmount = 60.0,
                        estimatedFeeUsd = 2.0,
                        riskControlStatus = "VOLATILITY_LOCKED",
                        deliverableStatus = "DISCOVERED",
                        countsAsSettledPkrIncome = false,
                        verificationStatus = "CRYPTO_RISK_CONTROLS_ACTIVE",
                        updatedAt = now
                    ),
                    V3AgentMarketplaceJobEntity(
                        id = "v3_mkt_algora",
                        marketplaceName = "Algora",
                        officialUrl = "https://algora.io/bounties",
                        jobTitle = "Open-Source TypeScript / Kotlin Bounty Deliverables",
                        category = "OSS_ENGINEERING",
                        assignedAgentRoleId = "mm_agent_freelance",
                        settlementAsset = "USD_FIAT",
                        isCryptoSettlement = false,
                        budgetAmount = 150.0,
                        estimatedFeeUsd = 0.0,
                        riskControlStatus = "LOW_RISK_ESCROW",
                        deliverableStatus = "DISCOVERED",
                        countsAsSettledPkrIncome = false,
                        verificationStatus = "VERIFIED_OFFICIAL",
                        updatedAt = now
                    ),
                    V3AgentMarketplaceJobEntity(
                        id = "v3_mkt_superteam",
                        marketplaceName = "Superteam Earn",
                        officialUrl = "https://earn.superteam.fun",
                        jobTitle = "Verified Solana / Developer Technical Writing & Tooling Bounties",
                        category = "CRYPTO_BOUNTY",
                        assignedAgentRoleId = "mm_agent_freelance",
                        settlementAsset = "USDC_CRYPTO",
                        isCryptoSettlement = true,
                        separateCryptoWalletRef = "CRYPTO_SEGREGATED_WALLET_REQUIRED",
                        budgetAmount = 200.0,
                        estimatedFeeUsd = 1.0,
                        riskControlStatus = "VOLATILITY_LOCKED",
                        deliverableStatus = "DISCOVERED",
                        countsAsSettledPkrIncome = false,
                        verificationStatus = "CRYPTO_RISK_CONTROLS_ACTIVE",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3ApiProductsOnce().isEmpty()) {
            dao.upsertV3ApiProducts(
                listOf(
                    V3ApiProductEntity(
                        id = "v3_api_urdu_trans",
                        apiName = "Urdu <-> English Neural Translation API",
                        capabilityType = "URDU_TRANSLATION",
                        endpointSlug = "/v1/translate/urdu",
                        pricingTierName = "Pro Commercial",
                        monthlySubscriptionUsd = 29.0,
                        perCallCostUsd = 0.002,
                        rateLimitPerMinute = 120,
                        monthlyQuotaCalls = 50000,
                        apiStatus = "TESTED",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_stt",
                        apiName = "Urdu & Multilingual Speech-to-Text API",
                        capabilityType = "SPEECH_TO_TEXT",
                        endpointSlug = "/v1/audio/transcribe",
                        pricingTierName = "Growth",
                        monthlySubscriptionUsd = 39.0,
                        perCallCostUsd = 0.006,
                        rateLimitPerMinute = 60,
                        monthlyQuotaCalls = 25000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_tts",
                        apiName = "Natural Urdu & English Text-to-Speech API",
                        capabilityType = "TEXT_TO_SPEECH",
                        endpointSlug = "/v1/audio/synthesize",
                        pricingTierName = "Growth",
                        monthlySubscriptionUsd = 35.0,
                        perCallCostUsd = 0.005,
                        rateLimitPerMinute = 60,
                        monthlyQuotaCalls = 25000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_image",
                        apiName = "E-Commerce Image Processing & Optimization API",
                        capabilityType = "IMAGE_PROCESSING",
                        endpointSlug = "/v1/vision/process",
                        pricingTierName = "Standard",
                        monthlySubscriptionUsd = 19.0,
                        perCallCostUsd = 0.003,
                        rateLimitPerMinute = 90,
                        monthlyQuotaCalls = 40000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_doc_extract",
                        apiName = "Structured Invoice & Document Extraction API",
                        capabilityType = "DOCUMENT_EXTRACTION",
                        endpointSlug = "/v1/docs/extract-json",
                        pricingTierName = "Business",
                        monthlySubscriptionUsd = 49.0,
                        perCallCostUsd = 0.01,
                        rateLimitPerMinute = 60,
                        monthlyQuotaCalls = 20000,
                        apiStatus = "TESTED",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_research",
                        apiName = "Citation-Backed AI Research Brief API",
                        capabilityType = "AI_RESEARCH",
                        endpointSlug = "/v1/research/brief",
                        pricingTierName = "Business",
                        monthlySubscriptionUsd = 59.0,
                        perCallCostUsd = 0.02,
                        rateLimitPerMinute = 30,
                        monthlyQuotaCalls = 10000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_automation",
                        apiName = "CRM & Order Webhook Automation API",
                        capabilityType = "BUSINESS_AUTOMATION",
                        endpointSlug = "/v1/automation/dispatch",
                        pricingTierName = "Agency",
                        monthlySubscriptionUsd = 79.0,
                        perCallCostUsd = 0.004,
                        rateLimitPerMinute = 180,
                        monthlyQuotaCalls = 100000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    ),
                    V3ApiProductEntity(
                        id = "v3_api_dev_prod",
                        apiName = "Developer PR Review & Schema Validator API",
                        capabilityType = "DEV_PRODUCTIVITY",
                        endpointSlug = "/v1/dev/audit",
                        pricingTierName = "Developer",
                        monthlySubscriptionUsd = 24.0,
                        perCallCostUsd = 0.003,
                        rateLimitPerMinute = 100,
                        monthlyQuotaCalls = 50000,
                        apiStatus = "DRAFT",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3SoftwareProductsOnce().isEmpty()) {
            dao.upsertV3SoftwareProducts(
                listOf(
                    V3SoftwareProductEntity(
                        id = "v3_sw_chrome",
                        productName = "Bilingual Invoice & Tax Audit Chrome Extension",
                        productFormFactor = "CHROME_EXTENSION",
                        versionSemver = "1.0.0",
                        automatedTestsPassed = false,
                        testsPassSummary = "Pending headless extension test suite",
                        documentationReady = true,
                        releaseStage = "BUILDING",
                        updatedAt = now
                    ),
                    V3SoftwareProductEntity(
                        id = "v3_sw_android",
                        productName = "Offline Expense & Raast Receipt Utility (Android)",
                        productFormFactor = "ANDROID_UTILITY",
                        versionSemver = "1.0.0",
                        automatedTestsPassed = true,
                        testsPassSummary = "Robolectric receipt parser suite passing (12/12)",
                        documentationReady = true,
                        releaseStage = "TESTS_PASSED",
                        updatedAt = now
                    ),
                    V3SoftwareProductEntity(
                        id = "v3_sw_wp",
                        productName = "WooCommerce Urdu Support & COD Verifier Plugin",
                        productFormFactor = "WORDPRESS_PLUGIN",
                        versionSemver = "1.0.0",
                        automatedTestsPassed = false,
                        testsPassSummary = "Pending PHPUnit sandbox validation",
                        documentationReady = false,
                        releaseStage = "BUILDING",
                        updatedAt = now
                    ),
                    V3SoftwareProductEntity(
                        id = "v3_sw_saas",
                        productName = "Inventory & Appointment Cloud SaaS for SMEs",
                        productFormFactor = "SAAS_APP",
                        versionSemver = "1.1.0",
                        automatedTestsPassed = true,
                        testsPassSummary = "API & SQLite/Postgres schema tests green",
                        documentationReady = true,
                        releaseStage = "TESTS_PASSED",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3AgencyProjectsOnce().isEmpty()) {
            dao.upsertV3AgencyProjects(
                listOf(
                    V3AgencyProjectEntity(
                        id = "v3_ag_pk_ecom",
                        clientName = "Service Catalog Template — Pakistan Retail E-Commerce",
                        marketRegion = "PK",
                        serviceOffering = "ECOMMERCE_STORE",
                        quotationNumber = "MM-PK-TEMPLATE-001",
                        quotedAmountUsd = 350.0,
                        maintenancePlanMonthlyUsd = 45.0,
                        projectStage = "QUOTED",
                        updatedAt = now
                    ),
                    V3AgencyProjectEntity(
                        id = "v3_ag_pk_whatsapp",
                        clientName = "Service Catalog Template — Official WhatsApp Cloud API Bot",
                        marketRegion = "PK",
                        serviceOffering = "WHATSAPP_BUSINESS",
                        quotationNumber = "MM-PK-TEMPLATE-002",
                        quotedAmountUsd = 240.0,
                        maintenancePlanMonthlyUsd = 35.0,
                        projectStage = "QUOTED",
                        updatedAt = now
                    ),
                    V3AgencyProjectEntity(
                        id = "v3_ag_intl_crm",
                        clientName = "Service Catalog Template — International SaaS CRM + AI Support",
                        marketRegion = "INTL",
                        serviceOffering = "CRM_SYSTEM",
                        quotationNumber = "MM-INTL-TEMPLATE-003",
                        quotedAmountUsd = 750.0,
                        maintenancePlanMonthlyUsd = 95.0,
                        projectStage = "QUOTED",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3MediaLicensingOnce().isEmpty()) {
            dao.upsertV3MediaAssets(
                listOf(
                    V3MediaLicensingAssetEntity(
                        id = "v3_med_urdu_prompts",
                        assetTitle = "Original Urdu Business Communication & FAQ Templates Pack",
                        mediaType = "TEMPLATE",
                        creatorOriginNote = "100% originally authored internal Money Matrix IP",
                        licenseTerms = "ROYALTY_FREE_COMMERCIAL",
                        provenanceRecordHash = sha256Hex("v3_med_urdu_prompts:original_internal_ip"),
                        copyrightClearVerified = true,
                        containsNoUnauthorizedPii = true,
                        consentSigned = true,
                        pricePerLicenseUsd = 19.0,
                        catalogStatus = "AWAITING_APPROVAL",
                        updatedAt = now
                    ),
                    V3MediaLicensingAssetEntity(
                        id = "v3_med_edu_dataset",
                        assetTitle = "Consented Anonymized Urdu/English Sentiment Evaluation Pairs",
                        mediaType = "EDUCATIONAL_DATASET",
                        creatorOriginNote = "Synthetic + explicit contributor release with zero PII",
                        licenseTerms = "COMMERCIAL_RESEARCH_LICENSE",
                        provenanceRecordHash = sha256Hex("v3_med_edu_dataset:consented_synthetic"),
                        copyrightClearVerified = true,
                        containsNoUnauthorizedPii = true,
                        consentSigned = true,
                        pricePerLicenseUsd = 45.0,
                        catalogStatus = "PROVENANCE_CHECK",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3SupportDesksOnce().isEmpty()) {
            dao.upsertV3SupportDesks(
                listOf(
                    V3SupportDeskAccountEntity(
                        id = "v3_sup_template_pk",
                        clientBusinessName = "Multilingual Support Desk Blueprint (Urdu / English / Roman Urdu)",
                        supportedLanguagesCsv = "Urdu,English,Roman Urdu",
                        channelsCsv = "Chat,Email,OrderTracking,FAQ,Tickets",
                        monthlyRetainerUsd = 180.0,
                        privacyConsentVerified = false,
                        piiAccessScopedOnly = true,
                        serviceStatus = "ONBOARDING_PRIVACY_CHECK",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3CrmDealsOnce().isEmpty()) {
            dao.upsertV3CrmDeals(
                listOf(
                    V3CrmDealEntity(
                        id = "v3_crm_pipeline_init",
                        clientName = "Outbound B2B Prospect Pipeline (Requires Human Quote Approval)",
                        contactChannel = "Official Email / LinkedIn / Upwork Direct",
                        dealTitle = "B2B API & Multilingual Support Retainer Track",
                        pipelineStage = "LEAD",
                        quotationUsd = 299.0,
                        contractApprovedByHuman = false,
                        bindingAgreementGate = true,
                        notes = "Zero fabricated clients: convert to QUOTATION_SENT only with real verified client details.",
                        updatedAt = now
                    )
                )
            )
        }

        if (dao.getV3FinancialLegalOnce().isEmpty()) {
            dao.upsertV3FinancialLegalRecords(
                listOf(
                    V3FinancialLegalRecordEntity(
                        id = "v3_fin_fbr_it_export",
                        recordCategory = "COUNTRY_TAX_RECORD",
                        countryCode = cc,
                        title = if (cc == "PK") {
                            "Pakistan PSEB / FBR IT & Software Export PRC Documentation Reminder"
                        } else {
                            "$cc Cross-Border Digital Services Tax & W-8BEN Compliance Reminder"
                        },
                        referenceNumber = "TAX-REG-${cc}-2026",
                        sourceAssetType = "FIAT_BANK_SETTLED",
                        originalCurrency = "USD",
                        originalAmount = 0.0,
                        settledPkrAmount = 0.0,
                        countsAsSettledPkrIncome = false,
                        taxRatePct = if (cc == "PK") 0.25 else 15.0,
                        complianceDueAt = now + (30L * 24L * 3600L * 1000L),
                        status = "OPEN_REMINDER",
                        notes = "Track Proceeds Realization Certificates (PRC) for IT export tax rate eligibility; keep cloud credits and unconverted crypto excluded from PKR income.",
                        createdAt = now
                    )
                )
            )
        }

        if (dao.getV3OpportunityHuntsOnce().isEmpty()) {
            dao.upsertV3OpportunityHunts(
                listOf(
                    V3OpportunityHuntEntity(
                        id = "v3_hunt_algora",
                        title = "Algora Funded Open-Source Engineering Bounties",
                        opportunityType = "AGENT_MARKETPLACE",
                        platformOrSource = "Algora",
                        sourceUrl = "https://algora.io/bounties",
                        hunterChannel = "MARKETPLACE_CATALOG",
                        countryEligibility = "PK,US,UK,CA,AU,EU,GLOBAL",
                        paymentEvidence = "Public per-issue bounty escrow disclosures & Stripe Connect/invoice history",
                        integrationStatus = "VERIFIED_INTEGRABLE",
                        verifiedAuthentic = true,
                        estimatedMarginUsd = 140.0,
                        assignedAgentRoleId = "mm_agent_freelance",
                        discoveredAt = now
                    ),
                    V3OpportunityHuntEntity(
                        id = "v3_hunt_urdu_api",
                        title = "B2B Urdu/English Document Extraction & Translation REST API",
                        opportunityType = "AI_BUSINESS",
                        platformOrSource = "RapidAPI / Direct SaaS",
                        sourceUrl = "https://rapidapi.com",
                        hunterChannel = "OFFICIAL_WEBSITE",
                        countryEligibility = "PK,GLOBAL",
                        paymentEvidence = "Monthly subscription & per-call metering settled to Payoneer/Wise",
                        integrationStatus = "ACTIVE_INTEGRATED",
                        verifiedAuthentic = true,
                        estimatedMarginUsd = 180.0,
                        assignedAgentRoleId = "mm_agent_ai_services",
                        discoveredAt = now
                    )
                )
            )
        }
    }

    // --- 1. AI AGENT MARKETPLACES & SEPARATE CRYPTO WALLET ---

    suspend fun prepareAndSubmitMarketplaceJob(
        marketplaceName: String,
        officialUrl: String,
        jobTitle: String,
        category: String,
        assignedAgentRoleId: String,
        settlementAsset: String,
        budgetAmount: Double,
        estimatedFeeUsd: Double,
        separateCryptoWalletRef: String = ""
    ): Result<V3AgentMarketplaceJobEntity> {
        val cleanAsset = settlementAsset.trim().uppercase()
        val isCrypto = cleanAsset.contains("CRYPTO") || cleanAsset in setOf("USDC", "SOL", "ETH", "BTC", "USDT")
        if (budgetAmount <= 0.0 || jobTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Marketplace job requires a valid title and positive budget."))
        }
        if (isCrypto && separateCryptoWalletRef.isBlank()) {
            return Result.failure(IllegalArgumentException("Crypto Policy Block: Crypto marketplace jobs require a dedicated segregated non-cash wallet reference and volatility risk controls."))
        }

        val netEstimate = (budgetAmount - estimatedFeeUsd.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        val job = V3AgentMarketplaceJobEntity(
            id = "v3_job_${UUID.randomUUID().toString().take(8)}",
            marketplaceName = marketplaceName.trim(),
            officialUrl = officialUrl.trim(),
            jobTitle = jobTitle.trim(),
            category = category.trim().uppercase(),
            assignedAgentRoleId = assignedAgentRoleId.ifBlank { "mm_agent_freelance" },
            settlementAsset = cleanAsset,
            isCryptoSettlement = isCrypto,
            separateCryptoWalletRef = separateCryptoWalletRef.trim(),
            budgetAmount = budgetAmount,
            estimatedFeeUsd = estimatedFeeUsd.coerceAtLeast(0.0),
            riskControlStatus = if (isCrypto) "VOLATILITY_LOCKED" else "LOW_RISK_ESCROW",
            deliverableStatus = "AWAITING_APPROVAL",
            convertedPkrSettled = 0.0,
            countsAsSettledPkrIncome = false,
            verificationStatus = if (isCrypto) "CRYPTO_RISK_CONTROLS_ACTIVE" else "OFFICIAL_INFO_AVAILABLE",
            requiresHumanApproval = true
        )
        dao.upsertV3AgentMarketJob(job)
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                actionType = "V3_AGENT_MARKETPLACE_SUBMISSION",
                title = "Approve Marketplace Work: ${job.marketplaceName}",
                summary = "${job.jobTitle} | Net Est=$${String.format("%.2f", netEstimate)} | Asset=$cleanAsset (Counts as PKR cash: false)",
                requestedByAgent = job.assignedAgentRoleId,
                payloadPreview = "${job.officialUrl} | Wallet=${job.separateCryptoWalletRef.ifBlank { "FIAT_ESCROW" }}",
                status = "PENDING"
            )
        )
        return Result.success(job)
    }

    suspend fun recordCryptoReceiptAndConvertToCash(
        walletLabel: String,
        networkChain: String,
        assetSymbol: String,
        marketplaceJobId: String,
        txHash: String,
        tokenAmount: Double,
        estimatedUsdAtReceipt: Double,
        convertToFiatUsd: Double = 0.0,
        bankSettlementRef: String = ""
    ): Result<V3CryptoLedgerEntity> {
        if (txHash.isBlank() || tokenAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Crypto ledger entry requires valid on-chain txHash and positive tokenAmount."))
        }
        val canCountAsCash = convertToFiatUsd > 0.0 && bankSettlementRef.isNotBlank()
        val convertedPkr = if (canCountAsCash) convertToFiatUsd * GlobalCountryEngine.USD_TO_PKR_RATE else 0.0
        val entry = V3CryptoLedgerEntity(
            id = "v3_cry_${UUID.randomUUID().toString().take(8)}",
            walletLabel = walletLabel.trim(),
            networkChain = networkChain.trim().uppercase(),
            assetSymbol = assetSymbol.trim().uppercase(),
            marketplaceJobId = marketplaceJobId.trim(),
            txHash = txHash.trim(),
            tokenAmount = tokenAmount,
            estimatedUsdAtReceipt = estimatedUsdAtReceipt.coerceAtLeast(0.0),
            riskFlag = if (canCountAsCash) "CONVERTED_TO_FIAT_SETTLED" else "UNCONVERTED_VOLATILITY_HOLD",
            convertedFiatUsd = if (canCountAsCash) convertToFiatUsd else 0.0,
            convertedSettledPkr = convertedPkr,
            countsAsSettledCashIncome = canCountAsCash,
            bankSettlementRef = bankSettlementRef.trim()
        )
        dao.upsertV3CryptoLedgerEntry(entry)

        val job = dao.getV3AgentMarketJobsOnce().firstOrNull { it.id == marketplaceJobId }
        if (job != null) {
            dao.upsertV3AgentMarketJob(
                job.copy(
                    deliverableStatus = if (canCountAsCash) "SETTLED_FIAT_CASH" else "SETTLED_CRYPTO_UNCONVERTED",
                    riskControlStatus = if (canCountAsCash) "LOW_RISK_ESCROW" else "VOLATILITY_LOCKED",
                    convertedPkrSettled = job.convertedPkrSettled + convertedPkr,
                    countsAsSettledPkrIncome = canCountAsCash,
                    externalRef = bankSettlementRef.ifBlank { txHash },
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        if (canCountAsCash) {
            recordSettledV3EarningAndFinance(
                title = "Crypto Converted Bank Settlement ($assetSymbol -> PKR)",
                platformName = "${job?.marketplaceName ?: "Crypto Wallet"} ($networkChain)",
                category = "AI_AGENT_MARKETPLACE_CONVERTED",
                refNumber = bankSettlementRef,
                usdAmount = convertToFiatUsd,
                agentId = "mm_agent_treasury"
            )
        } else {
            dao.upsertV3FinancialLegalRecord(
                V3FinancialLegalRecordEntity(
                    id = "v3_fin_${entry.id}",
                    recordCategory = "CURRENCY_RECONCILIATION",
                    countryCode = "PK",
                    title = "Unconverted $assetSymbol Receipt (Excluded from PKR Income)",
                    referenceNumber = txHash,
                    sourceAssetType = "CRYPTO_UNCONVERTED",
                    originalCurrency = assetSymbol,
                    originalAmount = tokenAmount,
                    settledPkrAmount = 0.0,
                    countsAsSettledPkrIncome = false,
                    status = "BLOCKED_UNCONVERTED",
                    notes = "Held in segregated wallet '${walletLabel}'. Cannot be counted as settled PKR until bank conversion reference exists."
                )
            )
        }
        return Result.success(entry)
    }

    // --- 2. API BUSINESS FACTORY (KEYS, RATE LIMITS, METERING, SUBSCRIPTIONS, INVOICES) ---

    suspend fun issueMeteredApiKeyAndRecordUsage(
        apiProductId: String,
        customerName: String,
        subscriptionPlan: String,
        rateLimitRpm: Int,
        callsToRecord: Int,
        callsInCurrentMinute: Int = callsToRecord,
        invoicePaidWithBankRef: String = ""
    ): Result<V3ApiCustomerKeyEntity> {
        val product = dao.getV3ApiProductsOnce().firstOrNull { it.id == apiProductId }
            ?: return Result.failure(IllegalArgumentException("API product not found"))
        if (rateLimitRpm <= 0 || customerName.isBlank()) {
            return Result.failure(IllegalArgumentException("Customer name and positive RPM rate limit are required."))
        }
        if (callsInCurrentMinute > rateLimitRpm) {
            return Result.failure(IllegalArgumentException("HTTP 429 Rate Limit Exceeded: $callsInCurrentMinute req/min exceeds customer limit ($rateLimitRpm RPM)."))
        }

        val suffix = UUID.randomUUID().toString().replace("-", "").take(4)
        val maskedKey = "mmk_live_••••$suffix"
        val usageCharge = callsToRecord.coerceAtLeast(0) * product.perCallCostUsd
        val baseSub = if (subscriptionPlan.equals("SUBSCRIPTION", ignoreCase = true)) product.monthlySubscriptionUsd else 0.0
        val invoiceTotal = baseSub + usageCharge
        val isPaid = invoicePaidWithBankRef.isNotBlank() && invoiceTotal > 0.0

        val keyEntity = V3ApiCustomerKeyEntity(
            id = "v3_key_${UUID.randomUUID().toString().take(8)}",
            apiProductId = apiProductId,
            customerName = customerName.trim(),
            keyPreviewMasked = maskedKey,
            subscriptionPlan = subscriptionPlan.trim().uppercase(),
            rateLimitRpm = rateLimitRpm,
            callsUsed = callsToRecord.coerceAtLeast(0),
            invoiceAmountUsd = invoiceTotal,
            invoiceStatus = if (isPaid) "PAID" else "OPEN",
            isRevoked = false
        )
        dao.upsertV3ApiCustomerKey(keyEntity)

        dao.upsertV3ApiProduct(
            product.copy(
                callsMeteredThisCycle = product.callsMeteredThisCycle + callsToRecord.coerceAtLeast(0),
                activeSubscribersCount = product.activeSubscribersCount + 1,
                issuedKeysCount = product.issuedKeysCount + 1,
                billedRevenueUsd = product.billedRevenueUsd + if (isPaid) invoiceTotal else 0.0,
                updatedAt = System.currentTimeMillis()
            )
        )

        if (isPaid) {
            recordSettledV3EarningAndFinance(
                title = "API Subscription & Metered Invoice (${product.apiName})",
                platformName = "Money Matrix API Factory",
                category = "API_BUSINESS_FACTORY",
                refNumber = invoicePaidWithBankRef,
                usdAmount = invoiceTotal,
                agentId = "mm_agent_ai_services"
            )
        }
        return Result.success(keyEntity)
    }

    suspend fun publishApiProductForApproval(apiProductId: String): Result<V3ApiProductEntity> {
        val product = dao.getV3ApiProductsOnce().firstOrNull { it.id == apiProductId }
            ?: return Result.failure(IllegalArgumentException("API product not found"))
        val updated = product.copy(apiStatus = "AWAITING_APPROVAL", updatedAt = System.currentTimeMillis())
        dao.upsertV3ApiProduct(updated)
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                actionType = "V3_API_PRODUCT_GO_LIVE",
                title = "Publish API Product: ${product.apiName}",
                summary = "Endpoint ${product.endpointSlug} | $${product.monthlySubscriptionUsd}/mo | ${product.rateLimitPerMinute} RPM",
                requestedByAgent = "mm_agent_ai_services",
                payloadPreview = "${product.capabilityType} (${product.pricingTierName})",
                status = "PENDING"
            )
        )
        return Result.success(updated)
    }

    // --- 3. SOFTWARE PRODUCT FACTORY ---

    suspend fun advanceSoftwareProductRelease(
        productId: String,
        targetStage: String,
        versionSemver: String,
        automatedTestsPassed: Boolean,
        testsPassSummary: String,
        documentationReady: Boolean,
        activeLicensesDelta: Int = 0,
        verifiedSalesUsdDelta: Double = 0.0,
        settlementRef: String = ""
    ): Result<V3SoftwareProductEntity> {
        val cur = dao.getV3SoftwareProductsOnce().firstOrNull { it.id == productId }
            ?: return Result.failure(IllegalArgumentException("Software product not found"))
        if (!Regex("^\\d+\\.\\d+\\.\\d+$").matches(versionSemver.trim())) {
            return Result.failure(IllegalArgumentException("Invalid SemVer version '$versionSemver'; expected MAJOR.MINOR.PATCH."))
        }
        val cleanStage = targetStage.trim().uppercase()
        if (cleanStage in setOf("AWAITING_RELEASE_APPROVAL", "PUBLISHED") && (!automatedTestsPassed || !documentationReady)) {
            return Result.failure(IllegalArgumentException("Software Quality Gate: Automated tests and documentation must both pass before release approval."))
        }

        val effectiveStage = if (cleanStage == "PUBLISHED" && cur.releaseStage != "AWAITING_RELEASE_APPROVAL") {
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = "V3_SOFTWARE_RELEASE_PUBLISH",
                    title = "Release Software: ${cur.productName} v$versionSemver",
                    summary = "${cur.productFormFactor} | Tests=$automatedTestsPassed ($testsPassSummary) | Docs=$documentationReady",
                    requestedByAgent = cur.assignedAgentRoleId,
                    payloadPreview = cur.licensingKeyPolicy,
                    status = "PENDING"
                )
            )
            "AWAITING_RELEASE_APPROVAL"
        } else {
            cleanStage
        }

        val updated = cur.copy(
            versionSemver = versionSemver.trim(),
            automatedTestsPassed = automatedTestsPassed,
            testsPassSummary = testsPassSummary.trim(),
            documentationReady = documentationReady,
            activeLicensesCount = (cur.activeLicensesCount + activeLicensesDelta).coerceAtLeast(0),
            verifiedSalesUsd = cur.verifiedSalesUsd + if (settlementRef.isNotBlank()) verifiedSalesUsdDelta.coerceAtLeast(0.0) else 0.0,
            releaseStage = effectiveStage,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertV3SoftwareProduct(updated)

        if (settlementRef.isNotBlank() && verifiedSalesUsdDelta > 0.0) {
            recordSettledV3EarningAndFinance(
                title = "Software License Sale: ${updated.productName} v${updated.versionSemver}",
                platformName = "Software Product Factory",
                category = "SOFTWARE_PRODUCT_FACTORY",
                refNumber = settlementRef,
                usdAmount = verifiedSalesUsdDelta,
                agentId = updated.assignedAgentRoleId
            )
        }
        return Result.success(updated)
    }

    // --- 4. LOCAL BUSINESS AGENCY (PAKISTAN & INTERNATIONAL) ---

    suspend fun createAgencyQuoteOrContract(
        clientName: String,
        marketRegion: String,
        serviceOffering: String,
        quotedAmountUsd: Double,
        maintenancePlanMonthlyUsd: Double,
        requestContractApproval: Boolean
    ): Result<V3AgencyProjectEntity> {
        if (clientName.isBlank() || quotedAmountUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("Agency project requires verified client name and positive quotation."))
        }
        val region = marketRegion.trim().uppercase().let { if (it == "PK") "PK" else "INTL" }
        val quoteNum = "MM-$region-${UUID.randomUUID().toString().take(6).uppercase()}"
        val project = V3AgencyProjectEntity(
            id = "v3_ag_${UUID.randomUUID().toString().take(8)}",
            clientName = clientName.trim(),
            marketRegion = region,
            serviceOffering = serviceOffering.trim().uppercase(),
            quotationNumber = quoteNum,
            quotedAmountUsd = quotedAmountUsd,
            contractSigned = false,
            requiresHumanApproval = true,
            maintenancePlanMonthlyUsd = maintenancePlanMonthlyUsd.coerceAtLeast(0.0),
            recurringActive = false,
            projectStage = if (requestContractApproval) "AWAITING_CONTRACT_APPROVAL" else "QUOTED"
        )
        dao.upsertV3AgencyProject(project)
        if (requestContractApproval) {
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = "V3_AGENCY_CLIENT_CONTRACT",
                    title = "Approve Client Contract: ${project.clientName}",
                    summary = "${project.marketRegion} • ${project.serviceOffering} | Quote $${project.quotedAmountUsd} + $${project.maintenancePlanMonthlyUsd}/mo",
                    requestedByAgent = project.assignedAgentRoleId,
                    payloadPreview = "Quote ${project.quotationNumber}",
                    status = "PENDING"
                )
            )
        }
        return Result.success(project)
    }

    // --- 5. DATA & MEDIA LICENSING (PROVENANCE, PII & COPYRIGHT GUARD) ---

    suspend fun validateAndQueueMediaAsset(
        assetTitle: String,
        mediaType: String,
        creatorOriginNote: String,
        licenseTerms: String,
        copyrightClearVerified: Boolean,
        containsNoUnauthorizedPii: Boolean,
        consentSigned: Boolean,
        pricePerLicenseUsd: Double
    ): Result<V3MediaLicensingAssetEntity> {
        val textBlob = "$assetTitle $creatorOriginNote".lowercase()
        val forbiddenSignals = listOf("cnic", "passport", "phone number", "home address", "ssn", "bank account", "pirated", "scraped private", "unauthorized copyright")
        if (forbiddenSignals.any { it in textBlob } || !containsNoUnauthorizedPii || !copyrightClearVerified || !consentSigned) {
            return Result.failure(IllegalArgumentException("Media Licensing Firewall: Blocked asset containing personal information (PII) or lacking explicit copyright & consent provenance."))
        }
        val provenance = sha256Hex("${assetTitle.trim()}:${creatorOriginNote.trim()}:${licenseTerms.trim()}")
        val asset = V3MediaLicensingAssetEntity(
            id = "v3_med_${UUID.randomUUID().toString().take(8)}",
            assetTitle = assetTitle.trim(),
            mediaType = mediaType.trim().uppercase(),
            creatorOriginNote = creatorOriginNote.trim(),
            licenseTerms = licenseTerms.trim(),
            provenanceRecordHash = provenance,
            copyrightClearVerified = true,
            containsNoUnauthorizedPii = true,
            consentSigned = true,
            pricePerLicenseUsd = pricePerLicenseUsd.coerceAtLeast(1.0),
            catalogStatus = "AWAITING_APPROVAL"
        )
        dao.upsertV3MediaAsset(asset)
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                actionType = "V3_MEDIA_LICENSING_PUBLISH",
                title = "Approve Media Licensing Asset: ${asset.assetTitle}",
                summary = "${asset.mediaType} | $${asset.pricePerLicenseUsd} | Provenance ${provenance.take(12)}...",
                requestedByAgent = "mm_agent_digital_products",
                payloadPreview = "${asset.licenseTerms} — ${asset.creatorOriginNote}",
                status = "PENDING"
            )
        )
        return Result.success(asset)
    }

    // --- 6. CUSTOMER SUPPORT BUSINESS (MULTILINGUAL + PRIVACY SCOPE) ---

    suspend fun onboardSupportDesk(
        clientBusinessName: String,
        supportedLanguagesCsv: String,
        channelsCsv: String,
        monthlyRetainerUsd: Double,
        privacyConsentVerified: Boolean,
        piiAccessScopedOnly: Boolean
    ): Result<V3SupportDeskAccountEntity> {
        if (!privacyConsentVerified || !piiAccessScopedOnly) {
            return Result.failure(IllegalArgumentException("Support Privacy Guard: Customer privacy consent and strict scoped PII controls are required before onboarding."))
        }
        if (clientBusinessName.isBlank()) {
            return Result.failure(IllegalArgumentException("Client business name is required."))
        }
        val desk = V3SupportDeskAccountEntity(
            id = "v3_sup_${UUID.randomUUID().toString().take(8)}",
            clientBusinessName = clientBusinessName.trim(),
            supportedLanguagesCsv = supportedLanguagesCsv.ifBlank { "Urdu,English,Roman Urdu" },
            channelsCsv = channelsCsv.ifBlank { "Chat,Email,OrderTracking,FAQ,Tickets" },
            monthlyRetainerUsd = monthlyRetainerUsd.coerceAtLeast(0.0),
            privacyConsentVerified = true,
            piiAccessScopedOnly = true,
            serviceStatus = "AWAITING_APPROVAL"
        )
        dao.upsertV3SupportDesk(desk)
        dao.upsertApproval(
            ApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                actionType = "V3_SUPPORT_DESK_ONBOARDING",
                title = "Approve Support Retainer: ${desk.clientBusinessName}",
                summary = "Languages: ${desk.supportedLanguagesCsv} | Retainer $${desk.monthlyRetainerUsd}/mo",
                requestedByAgent = "mm_agent_compliance",
                payloadPreview = "Channels: ${desk.channelsCsv} | Scoped PII=true",
                status = "PENDING"
            )
        )
        return Result.success(desk)
    }

    // --- 7. BUSINESS SALES & CRM (BINDING AGREEMENT APPROVAL GATE) ---

    suspend fun advanceCrmDeal(
        dealId: String?,
        clientName: String,
        contactChannel: String,
        dealTitle: String,
        targetStage: String,
        quotationUsd: Double,
        contractApprovedByHuman: Boolean,
        invoiceNumber: String = "",
        refundOrDisputeAmountUsd: Double = 0.0,
        notes: String = ""
    ): Result<V3CrmDealEntity> {
        val cleanStage = targetStage.trim().uppercase()
        if (cleanStage in setOf("CONTRACT_ACTIVE", "INVOICED", "SUBSCRIPTION_ACTIVE", "WON_SETTLED") && !contractApprovedByHuman) {
            return Result.failure(IllegalArgumentException("CRM Approval Gate: Binding contracts, financial commitments, and active subscriptions require explicit human CEO approval."))
        }
        val existing = if (!dealId.isNullOrBlank()) dao.getV3CrmDealsOnce().firstOrNull { it.id == dealId } else null
        val effectiveStage = if (cleanStage == "CONTRACT_PENDING_APPROVAL") {
            "CONTRACT_PENDING_APPROVAL"
        } else {
            cleanStage
        }
        val deal = (existing ?: V3CrmDealEntity(
            id = "v3_crm_${UUID.randomUUID().toString().take(8)}",
            clientName = clientName.trim(),
            contactChannel = contactChannel.trim(),
            dealTitle = dealTitle.trim()
        )).copy(
            clientName = clientName.ifBlank { existing?.clientName.orEmpty() },
            contactChannel = contactChannel.ifBlank { existing?.contactChannel.orEmpty() },
            dealTitle = dealTitle.ifBlank { existing?.dealTitle.orEmpty() },
            pipelineStage = effectiveStage,
            quotationUsd = quotationUsd.coerceAtLeast(0.0),
            invoiceNumber = invoiceNumber.trim(),
            contractApprovedByHuman = contractApprovedByHuman,
            subscriptionRecurring = cleanStage == "SUBSCRIPTION_ACTIVE",
            refundOrDisputeAmountUsd = refundOrDisputeAmountUsd.coerceAtLeast(0.0),
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertV3CrmDeal(deal)

        if (effectiveStage == "CONTRACT_PENDING_APPROVAL" || effectiveStage == "DISPUTE_OR_REFUND") {
            dao.upsertApproval(
                ApprovalRequestEntity(
                    id = UUID.randomUUID().toString(),
                    actionType = if (effectiveStage == "DISPUTE_OR_REFUND") "V3_CRM_REFUND_OR_DISPUTE" else "V3_CRM_BINDING_CONTRACT",
                    title = "CRM Approval: ${deal.clientName} (${effectiveStage})",
                    summary = "${deal.dealTitle} | Quote=$${deal.quotationUsd} | Dispute=$${deal.refundOrDisputeAmountUsd}",
                    requestedByAgent = "mm_agent_freelance",
                    payloadPreview = deal.notes.ifBlank { deal.contactChannel },
                    status = "PENDING"
                )
            )
        }
        return Result.success(deal)
    }

    // --- 8. FINANCIAL & LEGAL COMPLIANCE + STRICT P&L ENGINE ---

    suspend fun recordFinancialLegalItem(
        recordCategory: String,
        countryCode: String,
        title: String,
        referenceNumber: String,
        sourceAssetType: String,
        originalCurrency: String,
        originalAmount: Double,
        taxRatePct: Double = 0.0,
        notes: String = ""
    ): V3FinancialLegalRecordEntity {
        val cleanAsset = sourceAssetType.trim().uppercase()
        val cleanCategory = recordCategory.trim().uppercase()
        val isExpense = cleanCategory == "BUSINESS_EXPENSE" || cleanCategory == "REFUND_ACCOUNTING"
        val excludedNonCash = cleanAsset in setOf("GRANT_NON_CASH", "PROMO_CREDIT", "CRYPTO_UNCONVERTED")
        val countsAsSettledPkr = !excludedNonCash && !isExpense && cleanAsset == "FIAT_BANK_SETTLED" && referenceNumber.isNotBlank() && originalAmount > 0.0
        val usdVal = if (originalCurrency.equals("PKR", ignoreCase = true)) {
            originalAmount / GlobalCountryEngine.USD_TO_PKR_RATE
        } else {
            originalAmount
        }
        val settledPkr = if (countsAsSettledPkr) usdVal * GlobalCountryEngine.USD_TO_PKR_RATE else 0.0
        val taxDue = if (countsAsSettledPkr && taxRatePct > 0.0) usdVal * (taxRatePct / 100.0) else 0.0

        val record = V3FinancialLegalRecordEntity(
            id = "v3_fin_${UUID.randomUUID().toString().take(8)}",
            recordCategory = cleanCategory,
            countryCode = countryCode.trim().uppercase().ifBlank { "PK" },
            title = title.trim(),
            referenceNumber = referenceNumber.trim(),
            sourceAssetType = cleanAsset,
            originalCurrency = originalCurrency.trim().uppercase(),
            originalAmount = originalAmount.coerceAtLeast(0.0),
            settledPkrAmount = settledPkr,
            countsAsSettledPkrIncome = countsAsSettledPkr,
            taxRatePct = taxRatePct.coerceIn(0.0, 60.0),
            taxDueUsd = taxDue,
            status = when {
                excludedNonCash -> "BLOCKED_UNCONVERTED"
                countsAsSettledPkr -> "RECONCILED"
                else -> "OPEN_REMINDER"
            },
            notes = notes.trim()
        )
        dao.upsertV3FinancialLegalRecord(record)
        return record
    }

    fun computeExpansionV3PnlSummary(
        financialRecords: List<V3FinancialLegalRecordEntity>,
        cryptoLedger: List<V3CryptoLedgerEntity>,
        apiProducts: List<V3ApiProductEntity>,
        softwareProducts: List<V3SoftwareProductEntity>,
        agencyProjects: List<V3AgencyProjectEntity>,
        mediaAssets: List<V3MediaLicensingAssetEntity>,
        supportDesks: List<V3SupportDeskAccountEntity>
    ): V3PnlSummary {
        // Strictly sum ONLY records flagged countsAsSettledPkrIncome && FIAT_BANK_SETTLED or converted settled crypto
        val settledPkrFromFinance = financialRecords
            .filter {
                it.countsAsSettledPkrIncome &&
                    it.sourceAssetType !in setOf("GRANT_NON_CASH", "PROMO_CREDIT", "CRYPTO_UNCONVERTED")
            }
            .sumOf { it.settledPkrAmount }

        val expensesUsd = financialRecords
            .filter { it.recordCategory in setOf("BUSINESS_EXPENSE", "REFUND_ACCOUNTING") }
            .sumOf {
                if (it.originalCurrency.equals("PKR", ignoreCase = true)) {
                    it.originalAmount / GlobalCountryEngine.USD_TO_PKR_RATE
                } else {
                    it.originalAmount
                }
            }

        val taxDueUsd = financialRecords.sumOf { it.taxDueUsd }
        val unconvertedCryptoUsd = cryptoLedger
            .filter { !it.countsAsSettledCashIncome && it.riskFlag != "CONVERTED_TO_FIAT_SETTLED" }
            .sumOf { it.estimatedUsdAtReceipt }
        val excludedNonCashUsd = financialRecords
            .filter { it.sourceAssetType in setOf("GRANT_NON_CASH", "PROMO_CREDIT") }
            .sumOf { it.originalAmount }

        val settledUsd = settledPkrFromFinance / GlobalCountryEngine.USD_TO_PKR_RATE
        val netUsd = settledUsd - expensesUsd - taxDueUsd
        val netPkr = netUsd * GlobalCountryEngine.USD_TO_PKR_RATE

        val trackScores = mapOf(
            "API Business Factory" to apiProducts.sumOf { it.monthlySubscriptionUsd * it.activeSubscribersCount.coerceAtLeast(1) },
            "Local & Intl Agency" to agencyProjects.sumOf { it.quotedAmountUsd },
            "Software Product Factory" to softwareProducts.sumOf { it.verifiedSalesUsd + 40.0 },
            "Multilingual Support" to supportDesks.sumOf { it.monthlyRetainerUsd },
            "Media Licensing" to mediaAssets.sumOf { it.verifiedLicensingRevenueUsd + it.pricePerLicenseUsd }
        )
        val topTrack = trackScores.maxByOrNull { it.value }?.key ?: "API Business Factory"

        return V3PnlSummary(
            settledPkrRevenue = settledPkrFromFinance,
            settledUsdEquivalent = settledUsd,
            operatingExpensesUsd = expensesUsd,
            netProfitUsd = netUsd,
            netProfitPkr = netPkr,
            estimatedTaxDueUsd = taxDueUsd,
            unconvertedCryptoHoldUsd = unconvertedCryptoUsd,
            excludedGrantsAndPromoUsd = excludedNonCashUsd,
            topMarginServiceTrack = topTrack
        )
    }

    // --- 10. PERMANENT OPPORTUNITY HUNTER ENGINE ---

    suspend fun runOpportunityHunterSweep(
        githubToken: String? = null,
        hfToken: String? = null
    ): OpportunityHunterSummary {
        val now = System.currentTimeMillis()
        val persisted = mutableListOf<V3OpportunityHuntEntity>()

        val ghRepos = researchClient.searchGitHub("ai automation bounty api micro-saas", githubToken)
            .getOrDefault(emptyList())
            .take(3)
        ghRepos.forEach { repo ->
            persisted.add(
                V3OpportunityHuntEntity(
                    id = "v3_hunt_gh_${repo.id}",
                    title = "GitHub Integration Opportunity: ${repo.fullName}",
                    opportunityType = "SOFTWARE_MARKET",
                    platformOrSource = "GitHub",
                    sourceUrl = repo.url,
                    hunterChannel = "GITHUB_API",
                    countryEligibility = "PK,GLOBAL",
                    paymentEvidence = "License ${repo.licenseName} • ${repo.starsOrDownloads} stars (${repo.updatedAt})",
                    integrationStatus = "VERIFIED_INTEGRABLE",
                    verifiedAuthentic = true,
                    estimatedMarginUsd = 80.0,
                    assignedAgentRoleId = "mm_agent_scout",
                    discoveredAt = now
                )
            )
        }

        val hfModels = researchClient.searchHuggingFace("urdu speech translation", hfToken)
            .getOrDefault(emptyList())
            .take(3)
        hfModels.forEach { model ->
            persisted.add(
                V3OpportunityHuntEntity(
                    id = "v3_hunt_hf_${model.id}",
                    title = "Hugging Face API Model: ${model.fullName}",
                    opportunityType = "AI_BUSINESS",
                    platformOrSource = "Hugging Face",
                    sourceUrl = model.url,
                    hunterChannel = "HUGGINGFACE_API",
                    countryEligibility = "PK,GLOBAL",
                    paymentEvidence = "Downloads: ${model.starsOrDownloads} • License: ${model.licenseName}",
                    integrationStatus = "VERIFIED_INTEGRABLE",
                    verifiedAuthentic = true,
                    estimatedMarginUsd = 110.0,
                    assignedAgentRoleId = "mm_agent_ai_services",
                    discoveredAt = now
                )
            )
        }

        var officialVerifiedCount = 0
        val marketplaceUrls = listOf(
            Triple("Atto Marketplace", "https://atto.market", "AGENT_MARKETPLACE"),
            Triple("Execution Market", "https://execution.market", "AGENT_MARKETPLACE"),
            Triple("TaskMarket", "https://taskmarket.ai", "AGENT_MARKETPLACE"),
            Triple("Algora", "https://algora.io/bounties", "AGENT_MARKETPLACE"),
            Triple("Superteam Earn", "https://earn.superteam.fun", "AGENT_MARKETPLACE")
        )
        marketplaceUrls.forEach { (name, url, type) ->
            val probe = researchClient.verifyOfficialPlatformUrl(url)
            if (probe.reachable) officialVerifiedCount++
            persisted.add(
                V3OpportunityHuntEntity(
                    id = "v3_hunt_site_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    title = "Official Marketplace Probe: $name",
                    opportunityType = type,
                    platformOrSource = name,
                    sourceUrl = url,
                    hunterChannel = "OFFICIAL_WEBSITE",
                    countryEligibility = "PK,GLOBAL",
                    paymentEvidence = probe.details,
                    integrationStatus = if (probe.reachable) "VERIFIED_INTEGRABLE" else "DISCOVERED",
                    verifiedAuthentic = probe.reachable,
                    estimatedMarginUsd = 100.0,
                    assignedAgentRoleId = "mm_agent_freelance",
                    discoveredAt = now
                )
            )
        }

        if (persisted.isNotEmpty()) {
            dao.upsertV3OpportunityHunts(persisted)
        }
        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_scout",
                action = "V3_OPPORTUNITY_HUNTER_SWEEP",
                target = "OpportunityHunter",
                policyResult = "ALLOWED",
                details = "Discovered ${ghRepos.size} GitHub, ${hfModels.size} HuggingFace, $officialVerifiedCount verified official sites."
            )
        )
        return OpportunityHunterSummary(
            githubHunts = ghRepos.size,
            huggingFaceHunts = hfModels.size,
            officialSitesVerified = officialVerifiedCount,
            totalPersisted = persisted.size
        )
    }

    private suspend fun recordSettledV3EarningAndFinance(
        title: String,
        platformName: String,
        category: String,
        refNumber: String,
        usdAmount: Double,
        agentId: String
    ) {
        val cleanUsd = usdAmount.coerceAtLeast(0.0)
        val pkr = cleanUsd * GlobalCountryEngine.USD_TO_PKR_RATE
        dao.upsertEarningRecord(
            EarningRecordEntity(
                id = "ern_v3_${UUID.randomUUID().toString().take(8)}",
                platformName = platformName,
                platformAccount = "BusinessExpansionV3",
                taskId = refNumber,
                transactionId = refNumber,
                grossAmount = cleanUsd,
                platformFees = 0.0,
                netAmount = cleanUsd,
                currency = "USD",
                exchangeRateToPkr = GlobalCountryEngine.USD_TO_PKR_RATE,
                amountUsd = cleanUsd,
                amountPkr = pkr,
                status = "VERIFIED",
                settlementStatus = "SETTLED",
                payerName = platformName,
                earningCategory = category,
                responsibleAgentId = agentId,
                paymentReference = refNumber,
                receiptOrEvidence = "Verified V3 bank settlement ($refNumber)",
                verificationStatus = "VERIFIED",
                idempotencyKey = "v3_${category}_$refNumber"
            )
        )
        dao.upsertV3FinancialLegalRecord(
            V3FinancialLegalRecordEntity(
                id = "v3_fin_${UUID.randomUUID().toString().take(8)}",
                recordCategory = "INVOICE_RECORD",
                countryCode = "PK",
                title = title,
                referenceNumber = refNumber,
                sourceAssetType = "FIAT_BANK_SETTLED",
                originalCurrency = "USD",
                originalAmount = cleanUsd,
                settledPkrAmount = pkr,
                countsAsSettledPkrIncome = true,
                taxRatePct = 0.25,
                taxDueUsd = cleanUsd * 0.0025,
                status = "RECONCILED",
                notes = "Verified settled bank receipt via V3 Business Engine."
            )
        )
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
