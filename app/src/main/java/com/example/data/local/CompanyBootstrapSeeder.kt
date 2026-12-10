package com.example.data.local

import com.example.ai.AiProviderType

/**
 * Seeds and migrates the structural AETHER AI organization (CEO + 10 functional departments),
 * direct AI provider slots (Firebase-free, no hardcoded keys), and reference platforms.
 * Never seeds fake earnings, fake tasks, fake clients, or simulated completions.
 */
object CompanyBootstrapSeeder {

    val requiredDepartments: List<String> = listOf(
        "RESEARCH",
        "EARNING_RESEARCH",
        "AI_DEVELOPMENT",
        "ENGINEERING",
        "WEB_AUTOMATION",
        "DIGITAL_PRODUCTS",
        "QA",
        "SECURITY",
        "FINANCE",
        "MARKETING"
    )

    suspend fun seedIfEmpty(dao: AetherDao) {
        seedOrMigrate(dao)
    }

    suspend fun seedOrMigrate(dao: AetherDao) {
        migrateLegacyFirebaseRecords(dao)

        val existingAgents = dao.getAgentsOnce().associateBy { it.id }
        val targetAgents = buildCoreAgents()
        val missingAgents = targetAgents.filter { it.id !in existingAgents }
        if (missingAgents.isNotEmpty()) {
            dao.upsertAgents(missingAgents)
        }

        // ACTIVE is a runtime state, not an enabled/available flag. Reconcile stale
        // bootstrap statuses while preserving agents that still own a RUNNING task.
        val coreAgentIds = targetAgents.map { it.id }.toSet()
        val runningAgentIds = dao.getAllTasksOnce()
            .filter { it.status == "RUNNING" }
            .map { it.assignedAgentId }
            .toSet()
        val staleActiveAgents = dao.getAgentsOnce()
            .filter { it.id in coreAgentIds && it.status == "ACTIVE" && it.id !in runningAgentIds }
            .map { it.copy(status = "IDLE") }
        if (staleActiveAgents.isNotEmpty()) {
            dao.upsertAgents(staleActiveAgents)
        }

        val existingSlots = dao.getAllApiSlotsOnce().associateBy { it.id }
        val targetSlots = buildDefaultSlots()
        val missingSlots = targetSlots.filter { it.id !in existingSlots }
        if (missingSlots.isNotEmpty()) {
            dao.upsertApiSlots(missingSlots)
        }

        // Add newly supported platforms to existing installations without overwriting
        // user edits, account connections, verification results, or per-platform settings.
        val existingPlatforms = dao.getPlatformsOnce().associateBy { it.id }
        val missingPlatforms = buildBaselinePlatforms().filter { it.id !in existingPlatforms }
        if (missingPlatforms.isNotEmpty()) {
            dao.upsertPlatforms(missingPlatforms)
        }

        if (dao.getRecentMemoryOnce(1).isEmpty()) {
            dao.insertMemory(
                MemoryEntryEntity(
                    id = "mem_bootstrap_1",
                    category = "STRATEGY",
                    title = "Firebase-Free Direct Intelligence Charter",
                    content = "Aether AI initialized with AETHER CEO + 10 functional specialist departments on direct AI providers (Gemini Direct, OpenRouter, Groq, DeepSeek, Hugging Face, LiteLLM, Ollama). Financial totals remain $0.00 until verified entries are recorded.",
                    confidenceScore = 1.0,
                    evidenceSummary = "System initialization policy"
                )
            )
        }
    }

    suspend fun seedMoneyMatrix(dao: AetherDao, vault: com.example.core.security.KeystoreVault) {
        com.example.moneymatrix.engine.DramaWatchingEngine(dao).seedInitialDramaTasksIfEmpty()
        com.example.moneymatrix.engine.AdsWatchingEngine(dao).seedInitialAdTasksIfEmpty()
        com.example.moneymatrix.engine.ReviewEarningEngine(dao).seedInitialReviewOpportunitiesIfEmpty()
        com.example.moneymatrix.engine.GlobalPlatformDiscoveryEngine(dao).seedInitialGlobalPlatformsIfEmpty()
        com.example.moneymatrix.engine.MoneyMatrixAccountManager(dao, vault).seedInitialAccountsIfEmpty()
        val countryEngine = com.example.moneymatrix.engine.GlobalCountryEngine()
        val profitEngine = com.example.moneymatrix.engine.ProfitIntelligenceEngine(dao, countryEngine)
        com.example.moneymatrix.engine.MoneyMatrixCeoOrchestrator(dao, countryEngine, profitEngine).seedInitialReportsIfEmpty()
        com.example.moneymatrix.engine.GlobalCategoryRegistry(dao).seedCategoriesIfMissing()
        val researchClient = com.example.data.network.OpenSourceResearchClient()
        val verifyEngine = com.example.moneymatrix.engine.PlatformVerificationEngine(dao, researchClient)
        com.example.moneymatrix.engine.GlobalEarningDiscoveryEngine(dao, researchClient, verifyEngine)
            .seedGlobalBaselineCatalogIfEmpty("PK")
        com.example.moneymatrix.engine.RevenueExpansionV2Engine(dao, researchClient)
            .seedExpansionV2IfEmpty("PK")
        com.example.moneymatrix.engine.BusinessExpansionV3Engine(dao, researchClient)
            .seedExpansionV3IfEmpty("PK")
        com.example.moneymatrix.engine.ProfitabilityRankingEngine(dao).recalculateAndPersistRankings("PK")
    }

    private suspend fun migrateLegacyFirebaseRecords(dao: AetherDao) {
        val slots = dao.getAllApiSlotsOnce()
        val migratedSlots = slots.mapNotNull { slot ->
            if (slot.providerType == "GEMINI_FIREBASE" || slot.id == "slot_gemini_firebase") {
                slot.copy(
                    id = if (slot.id == "slot_gemini_firebase") "slot_gemini_direct" else slot.id,
                    label = "Google Gemini Direct API",
                    providerType = AiProviderType.GEMINI_DIRECT.name,
                    baseUrl = AiProviderType.GEMINI_DIRECT.defaultBaseUrl,
                    modelId = AiProviderType.GEMINI_DIRECT.defaultModel,
                    lastTestStatus = "KEY_NOT_CONFIGURED",
                    lastErrorDetail = "",
                    secretAlias = "api_key_slot_gemini_direct"
                )
            } else if (slot.providerType == AiProviderType.HUGGINGFACE.name && slot.isFreeTier) {
                // Hugging Face Inference Providers can consume credits; do not prioritize as free.
                slot.copy(isFreeTier = false)
            } else if (slot.lastTestStatus == "KEY_NOT_SET" || slot.lastTestStatus == "FIREBASE_REQUIRED") {
                slot.copy(lastTestStatus = "KEY_NOT_CONFIGURED")
            } else {
                null
            }
        }
        if (migratedSlots.isNotEmpty()) {
            // If both slot_gemini_firebase and slot_gemini_direct exist, remove old one safely via update or upsert
            slots.filter { it.id == "slot_gemini_firebase" }.forEach { old ->
                dao.deleteApiSlot(old.id)
            }
            dao.upsertApiSlots(migratedSlots)
        }

        val agents = dao.getAgentsOnce()
        val migratedAgents = agents.mapNotNull { agent ->
            if (agent.modelProvider == "GEMINI_FIREBASE") {
                agent.copy(
                    modelProvider = AiProviderType.GEMINI_DIRECT.name,
                    modelId = AiProviderType.GEMINI_DIRECT.defaultModel
                )
            } else null
        }
        if (migratedAgents.isNotEmpty()) {
            dao.upsertAgents(migratedAgents)
        }
    }

    private fun buildCoreAgents(): List<AgentEntity> = listOf(
        AgentEntity(
            id = "agent_ceo",
            name = "AETHER CEO",
            department = "CEO",
            roleTitle = "Central Autonomous Strategist, Task Decomposer & Verifier",
            modelProvider = AiProviderType.GEMINI_DIRECT.name,
            modelId = AiProviderType.GEMINI_DIRECT.defaultModel,
            permissionsCsv = "READ_PUBLIC_WEB,SEARCH_GITHUB_HF,READ_COMPANY_MEMORY,WRITE_COMPANY_MEMORY,ANALYZE_FINANCE",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_research",
            name = "Vanguard Intelligence",
            department = "RESEARCH",
            roleTitle = "Research & Intelligence — Market, GitHub & HF Opportunity Scout",
            modelProvider = AiProviderType.OPENROUTER.name,
            modelId = AiProviderType.OPENROUTER.defaultModel,
            permissionsCsv = "READ_PUBLIC_WEB,SEARCH_GITHUB_HF,READ_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_earning_research",
            name = "Meridian Earning Scout",
            department = "EARNING_RESEARCH",
            roleTitle = "Online Earning Research — Payout Corridors, ToS & Pakistan Eligibility",
            modelProvider = AiProviderType.GEMINI_DIRECT.name,
            modelId = AiProviderType.GEMINI_DIRECT.defaultModel,
            permissionsCsv = "READ_PUBLIC_WEB,DRAFT_PROPOSAL,READ_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_ai_dev",
            name = "Nexus AI Dev",
            department = "AI_DEVELOPMENT",
            roleTitle = "AI Development — Prompts, Agent Pipelines, Evals & Tool Registries",
            modelProvider = AiProviderType.OPENROUTER.name,
            modelId = AiProviderType.OPENROUTER.defaultModel,
            permissionsCsv = "SEARCH_GITHUB_HF,DRAFT_PRODUCT_SPEC,READ_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_engineering",
            name = "Kernel Engineering",
            department = "ENGINEERING",
            roleTitle = "Software Engineering — Backend, CLI, Android Tools & Integrations",
            modelProvider = AiProviderType.DEEPSEEK.name,
            modelId = AiProviderType.DEEPSEEK.defaultModel,
            permissionsCsv = "SEARCH_GITHUB_HF,DRAFT_PRODUCT_SPEC,READ_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_web_automation",
            name = "Navigator Web Auto",
            department = "WEB_AUTOMATION",
            roleTitle = "Web Automation — Supervised Browser Inspection & Form Assist",
            modelProvider = AiProviderType.GROQ.name,
            modelId = AiProviderType.GROQ.defaultModel,
            permissionsCsv = "READ_PUBLIC_WEB,BROWSER_ASSIST_SANDBOX,ANDROID_NODE_INSPECT",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_products",
            name = "Forge Content & Products",
            department = "DIGITAL_PRODUCTS",
            roleTitle = "Content & Digital Products — Templates, Guides & SaaS Deliverables",
            modelProvider = AiProviderType.HUGGINGFACE.name,
            modelId = AiProviderType.HUGGINGFACE.defaultModel,
            permissionsCsv = "DRAFT_PRODUCT_SPEC,READ_COMPANY_MEMORY,WRITE_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_qa",
            name = "Sentinel QA",
            department = "QA",
            roleTitle = "Quality Assurance — Verification, Edge Cases & Regression Checks",
            modelProvider = AiProviderType.GROQ.name,
            modelId = AiProviderType.GROQ.defaultModel,
            permissionsCsv = "READ_COMPANY_MEMORY,SEARCH_GITHUB_HF",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_security",
            name = "Aegis Compliance",
            department = "SECURITY",
            roleTitle = "Security & Compliance — ToS Audit, Scam Defense & Firewall Enforcer",
            modelProvider = AiProviderType.GEMINI_DIRECT.name,
            modelId = AiProviderType.GEMINI_DIRECT.defaultModel,
            permissionsCsv = "READ_COMPANY_MEMORY,ANDROID_NODE_INSPECT",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_finance",
            name = "Ledger Finance",
            department = "FINANCE",
            roleTitle = "Finance & Analytics — Net Ledger, Fees, Margins & Spend Caps",
            modelProvider = AiProviderType.OLLAMA.name,
            modelId = AiProviderType.OLLAMA.defaultModel,
            permissionsCsv = "ANALYZE_FINANCE,READ_COMPANY_MEMORY",
            status = "IDLE"
        ),
        AgentEntity(
            id = "agent_marketing",
            name = "Pulse Growth",
            department = "MARKETING",
            roleTitle = "Marketing & Sales — SEO Positioning, Proposals & Approved Outreach",
            modelProvider = AiProviderType.GROQ.name,
            modelId = AiProviderType.GROQ.defaultModel,
            permissionsCsv = "READ_PUBLIC_WEB,DRAFT_PROPOSAL",
            status = "IDLE"
        )
    )

    private fun buildDefaultSlots(): List<ApiSlotEntity> = listOf(
        ApiSlotEntity(
            id = "slot_gemini_direct",
            label = "Google Gemini Direct API",
            providerType = AiProviderType.GEMINI_DIRECT.name,
            baseUrl = AiProviderType.GEMINI_DIRECT.defaultBaseUrl,
            modelId = AiProviderType.GEMINI_DIRECT.defaultModel,
            priorityOrder = 1,
            isFreeTier = true,
            isEnabled = true,
            lastTestStatus = "KEY_NOT_CONFIGURED",
            secretAlias = "api_key_slot_gemini_direct"
        ),
        ApiSlotEntity(
            id = "slot_openrouter_free",
            label = "OpenRouter",
            providerType = AiProviderType.OPENROUTER.name,
            baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl,
            modelId = AiProviderType.OPENROUTER.defaultModel,
            priorityOrder = 2,
            isFreeTier = true,
            isEnabled = true,
            lastTestStatus = "KEY_NOT_CONFIGURED",
            secretAlias = "api_key_slot_openrouter_free"
        ),
        ApiSlotEntity(
            id = "slot_groq_fast",
            label = "Groq Cloud",
            providerType = AiProviderType.GROQ.name,
            baseUrl = AiProviderType.GROQ.defaultBaseUrl,
            modelId = AiProviderType.GROQ.defaultModel,
            priorityOrder = 3,
            isFreeTier = true,
            isEnabled = true,
            lastTestStatus = "KEY_NOT_CONFIGURED",
            secretAlias = "api_key_slot_groq_fast"
        ),
        ApiSlotEntity(
            id = "slot_hf_router",
            label = "Hugging Face Inference",
            providerType = AiProviderType.HUGGINGFACE.name,
            baseUrl = AiProviderType.HUGGINGFACE.defaultBaseUrl,
            modelId = AiProviderType.HUGGINGFACE.defaultModel,
            priorityOrder = 4,
            isFreeTier = false,
            isEnabled = true,
            lastTestStatus = "KEY_NOT_CONFIGURED",
            secretAlias = "api_key_slot_hf_router"
        ),
        ApiSlotEntity(
            id = "slot_deepseek",
            label = "DeepSeek API",
            providerType = AiProviderType.DEEPSEEK.name,
            baseUrl = AiProviderType.DEEPSEEK.defaultBaseUrl,
            modelId = AiProviderType.DEEPSEEK.defaultModel,
            priorityOrder = 5,
            isFreeTier = false,
            isEnabled = false,
            lastTestStatus = "KEY_NOT_CONFIGURED",
            secretAlias = "api_key_slot_deepseek"
        ),
        ApiSlotEntity(
            id = "slot_ollama_local",
            label = "Ollama Self-Hosted",
            providerType = AiProviderType.OLLAMA.name,
            baseUrl = AiProviderType.OLLAMA.defaultBaseUrl,
            modelId = AiProviderType.OLLAMA.defaultModel,
            priorityOrder = 6,
            isFreeTier = true,
            isEnabled = false,
            lastTestStatus = "NOT_TESTED",
            secretAlias = "api_key_slot_ollama_local"
        )
    )

    private fun buildBaselinePlatforms(): List<PlatformEntity> = listOf(
        PlatformEntity(
            id = "plat_upwork",
            name = "Upwork",
            officialUrl = "https://www.upwork.com",
            category = "Freelancing Marketplace",
            acceptsPakistan = true,
            registrationRequirements = "Government ID / KYC video check, tax form (W-8BEN), skill profile.",
            paymentMethods = "Payoneer, Direct to Local Bank (PKR), Wire Transfer",
            feesDescription = "10% freelancer service fee + withdrawal fees",
            taskAvailability = "Requires live job search",
            earningPotentialNote = "Unverified — depends on niche, portfolio, and Connects budget",
            competitionLevel = "High",
            automationPolicy = "Strict anti-bot policy; human must submit bids, pass CAPTCHA/KYC, and review messages",
            termsSummary = "AI-assisted drafting allowed when work is genuine; automated scraping/auto-bidding prohibited.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_fiverr",
            name = "Fiverr",
            officialUrl = "https://www.fiverr.com",
            category = "Freelancing Marketplace",
            acceptsPakistan = true,
            registrationRequirements = "Phone verification, ID verification, Gig portfolio",
            paymentMethods = "Payoneer, Bank Transfer via Payoneer",
            feesDescription = "20% platform commission",
            taskAvailability = "Inbound gig marketplace",
            earningPotentialNote = "Unverified — requires real delivered orders and buyer reviews",
            competitionLevel = "High",
            automationPolicy = "No automated messaging, fake orders, or artificial reviews",
            termsSummary = "Permits AI services & software gigs when delivered honestly by account owner.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_freelancer",
            name = "Freelancer.com",
            officialUrl = "https://www.freelancer.com",
            category = "Freelancing Marketplace",
            acceptsPakistan = true,
            registrationRequirements = "Email/phone verification, profile, skills and identity checks where requested.",
            paymentMethods = "Verify current Pakistan withdrawal methods and fees in account before accepting work.",
            feesDescription = "Project and withdrawal fees vary; verify current terms.",
            taskAvailability = "Requires live project search",
            earningPotentialNote = "Unverified — depends on portfolio, bids, and client demand",
            competitionLevel = "High",
            automationPolicy = "Human must complete registration, KYC, bids, contracts and client decisions; no fake reviews or spam.",
            termsSummary = "AI may assist genuine work and drafts; account owner remains responsible for submissions.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_facebook_page",
            name = "Facebook Pages",
            officialUrl = "https://www.facebook.com/pages",
            category = "Social Media",
            acceptsPakistan = true,
            registrationRequirements = "User-owned Facebook account and Page role; Meta app permissions for API publishing.",
            paymentMethods = "Monetization eligibility and payout methods vary by country and product.",
            feesDescription = "No general posting fee; ads and monetization have separate terms.",
            taskAvailability = "Page content and audience development",
            earningPotentialNote = "Unverified — reach and monetization eligibility are not guaranteed",
            competitionLevel = "High",
            automationPolicy = "Use official Meta APIs; routine approved posts only; no unsolicited DMs, fake engagement, or paid ads without approval.",
            termsSummary = "Account owner must authorize Page access and review sensitive claims.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_instagram",
            name = "Instagram",
            officialUrl = "https://www.instagram.com",
            category = "Social Media",
            acceptsPakistan = true,
            registrationRequirements = "User-owned account; professional account and Meta permissions may be required for publishing API.",
            paymentMethods = "Creator monetization and payout availability varies by country.",
            feesDescription = "No general posting fee; ads are separate.",
            taskAvailability = "Reels, posts and audience development",
            earningPotentialNote = "Unverified — eligibility and earnings depend on platform rules and audience",
            competitionLevel = "High",
            automationPolicy = "Official APIs only where eligible; approved routine content; no bot likes/follows, spam DMs, or paid ads without approval.",
            termsSummary = "Respect music, image, disclosure and branded-content rights.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_tiktok",
            name = "TikTok",
            officialUrl = "https://www.tiktok.com",
            category = "Social Media",
            acceptsPakistan = true,
            registrationRequirements = "User-owned account; developer app/API approval and publishing scopes may be required.",
            paymentMethods = "Creator monetization availability is country- and program-dependent.",
            feesDescription = "No general organic posting fee; promotions and ads are separate.",
            taskAvailability = "Short-form video publishing",
            earningPotentialNote = "Unverified — monetization programs may not be available in Pakistan",
            competitionLevel = "High",
            automationPolicy = "Use approved TikTok APIs; user authorization required; no fake engagement, spam, or paid promotions without approval.",
            termsSummary = "Follow music licensing, branded-content and community guidelines.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_youtube",
            name = "YouTube",
            officialUrl = "https://www.youtube.com",
            category = "Social Media & Video",
            acceptsPakistan = true,
            registrationRequirements = "Google account, channel ownership and OAuth consent for YouTube Data API.",
            paymentMethods = "AdSense/YouTube Partner Program eligibility and payout setup required.",
            feesDescription = "API quotas apply; monetization revenue share follows current YouTube terms.",
            taskAvailability = "Video publishing, metadata and channel analytics",
            earningPotentialNote = "Unverified — YPP eligibility and revenue are not guaranteed",
            competitionLevel = "High",
            automationPolicy = "Use official YouTube API; upload only user-authorized content; no artificial views/subscribers or misleading metadata.",
            termsSummary = "Respect copyright, synthetic-content disclosure and monetization policies.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_pinterest",
            name = "Pinterest",
            officialUrl = "https://www.pinterest.com",
            category = "Social Media & Discovery",
            acceptsPakistan = true,
            registrationRequirements = "User-owned business account and approved Pinterest API access where needed.",
            paymentMethods = "Direct monetization varies; treat as traffic/referral channel until verified.",
            feesDescription = "Organic publishing has no general fee; ads are separate.",
            taskAvailability = "Pins, product discovery and referral traffic",
            earningPotentialNote = "Unverified — traffic and conversions are not guaranteed",
            competitionLevel = "Medium",
            automationPolicy = "Use official APIs and approved scheduled content; no spam, deceptive links, or paid campaigns without approval.",
            termsSummary = "Disclose affiliate links and respect image/content rights.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_gumroad",
            name = "Gumroad",
            officialUrl = "https://gumroad.com",
            category = "Digital Product Marketplace",
            acceptsPakistan = true,
            registrationRequirements = "Email, payout bank/Payoneer setup where supported",
            paymentMethods = "Payouts via supported bank/Payoneer corridors (verify current PK payout eligibility)",
            feesDescription = "10% flat fee + payment processing",
            taskAvailability = "Self-published digital templates, AI kits, SaaS tools",
            earningPotentialNote = "Unverified — depends on product utility and organic traffic",
            competitionLevel = "Medium",
            automationPolicy = "Human approval required before publishing listings or pricing changes",
            termsSummary = "Supports software, Notion/Android templates, and documentation sales.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_github_sponsors",
            name = "GitHub Marketplace & Sponsors",
            officialUrl = "https://github.com/sponsors",
            category = "Software & AI Tools",
            acceptsPakistan = true,
            registrationRequirements = "GitHub account, 2FA, Wise/Payoneer/payout eligibility check for Pakistan",
            paymentMethods = "Verify current Pakistan payout corridor before relying on Sponsors",
            feesDescription = "0% on individual sponsorships; Marketplace fees vary",
            taskAvailability = "Open-source AI tools, CLI utilities, SaaS apps",
            earningPotentialNote = "Unverified — depends on adoption",
            competitionLevel = "Medium",
            automationPolicy = "GitHub REST API permitted within rate limits; no spam repos or fake stars",
            termsSummary = "Permissive OSS & commercial app listings allowed.",
            verificationStatus = "UNVERIFIED"
        ),
        PlatformEntity(
            id = "plat_huggingface",
            name = "Hugging Face Hub",
            officialUrl = "https://huggingface.co",
            category = "AI Services & Models",
            acceptsPakistan = true,
            registrationRequirements = "Account + access token for Inference API / Spaces",
            paymentMethods = "Consulting / SaaS embeds / HF PRO compute",
            feesDescription = "Free tier Spaces & Inference; paid compute optional",
            taskAvailability = "Live public API searchable in Research",
            earningPotentialNote = "Unverified — useful for AI demos, portfolios, and tool discovery",
            competitionLevel = "Medium",
            automationPolicy = "Official REST API allowed; comply with model licenses",
            termsSummary = "Respect model card licenses (Apache-2.0, MIT, Llama, etc.).",
            verificationStatus = "VERIFIED_ELIGIBLE"
        ),
        PlatformEntity(
            id = "plat_usertesting",
            name = "UserTesting / Research Panels",
            officialUrl = "https://www.usertesting.com",
            category = "User Testing & Research",
            acceptsPakistan = true,
            registrationRequirements = "Practice test, microphone, PayPal/corridor check",
            paymentMethods = "Warning: PayPal unavailable in Pakistan — verify alternative payout before joining",
            feesDescription = "No upfront fee",
            taskAvailability = "Depends on demographic & PayPal availability",
            earningPotentialNote = "Restricted in Pakistan if PayPal-only payout is required",
            competitionLevel = "Medium",
            automationPolicy = "Strictly human-only screen/voice tests; automation prohibited",
            termsSummary = "Do NOT automate tests; verify payout compatibility for Pakistan.",
            verificationStatus = "RESTRICTED"
        )
    )
}
