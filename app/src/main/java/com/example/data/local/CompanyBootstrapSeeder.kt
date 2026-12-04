package com.example.data.local

import com.example.ai.AiProviderType

/**
 * Seeds ONLY structural organization agents, default provider slots (no hardcoded keys),
 * and unverified Pakistan-eligible platform reference entries.
 * Never seeds fake earnings, fake tasks, fake clients, or simulated completions.
 */
object CompanyBootstrapSeeder {

    suspend fun seedIfEmpty(dao: AetherDao) {
        if (dao.getAgentsOnce().isNotEmpty()) return

        val coreAgents = listOf(
            AgentEntity(
                id = "agent_ceo",
                name = "AETHER CEO",
                department = "CEO",
                roleTitle = "Central Autonomous Strategist & Verifier",
                modelProvider = AiProviderType.GEMINI_FIREBASE.name,
                modelId = "gemini-4-hydrogen",
                permissionsCsv = "READ_PUBLIC_WEB,SEARCH_GITHUB_HF,READ_COMPANY_MEMORY,WRITE_COMPANY_MEMORY,ANALYZE_FINANCE",
                status = "ACTIVE"
            ),
            AgentEntity(
                id = "agent_research",
                name = "Vanguard Research",
                department = "RESEARCH",
                roleTitle = "Market, GitHub & Hugging Face Opportunity Scout",
                modelProvider = AiProviderType.OPENROUTER.name,
                modelId = "meta-llama/llama-3.3-70b-instruct:free",
                permissionsCsv = "READ_PUBLIC_WEB,SEARCH_GITHUB_HF,READ_COMPANY_MEMORY",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_accounts",
                name = "Atlas Accounts",
                department = "ACCOUNTS",
                roleTitle = "Profile Prep, OAuth & Human-Assisted Onboarding",
                modelProvider = AiProviderType.GROQ.name,
                modelId = "llama-3.3-70b-versatile",
                permissionsCsv = "READ_PUBLIC_WEB,BROWSER_ASSIST_SANDBOX",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_freelance",
                name = "Meridian Freelance",
                department = "FREELANCE",
                roleTitle = "Job Analysis, Proposal Drafting & QA Verification",
                modelProvider = AiProviderType.OPENROUTER.name,
                modelId = "meta-llama/llama-3.3-70b-instruct:free",
                permissionsCsv = "READ_PUBLIC_WEB,DRAFT_PROPOSAL,READ_COMPANY_MEMORY",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_products",
                name = "Forge Digital Products",
                department = "DIGITAL_PRODUCTS",
                roleTitle = "Templates, SaaS Specs, Docs & Release Prep",
                modelProvider = AiProviderType.HUGGINGFACE.name,
                modelId = "Qwen/Qwen2.5-72B-Instruct",
                permissionsCsv = "DRAFT_PRODUCT_SPEC,READ_COMPANY_MEMORY,WRITE_COMPANY_MEMORY",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_factory",
                name = "Nexus AI Factory",
                department = "AI_FACTORY",
                roleTitle = "Specialist Agent Builder & Tool Registry Engineer",
                modelProvider = AiProviderType.OPENROUTER.name,
                modelId = "meta-llama/llama-3.3-70b-instruct:free",
                permissionsCsv = "SEARCH_GITHUB_HF,DRAFT_PRODUCT_SPEC,READ_COMPANY_MEMORY",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_marketing",
                name = "Pulse Growth",
                department = "MARKETING",
                roleTitle = "SEO Content, Audience Research & Affiliate Compliance",
                modelProvider = AiProviderType.GROQ.name,
                modelId = "llama-3.3-70b-versatile",
                permissionsCsv = "READ_PUBLIC_WEB,DRAFT_PROPOSAL",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_finance",
                name = "Ledger Finance",
                department = "FINANCE",
                roleTitle = "Verified Income, Expense & Margin Forecaster",
                modelProvider = AiProviderType.OLLAMA.name,
                modelId = "qwen2.5:7b",
                permissionsCsv = "ANALYZE_FINANCE,READ_COMPANY_MEMORY",
                status = "IDLE"
            ),
            AgentEntity(
                id = "agent_security",
                name = "Aegis Compliance",
                department = "SECURITY",
                roleTitle = "ToS Verification, Fraud Prevention & Audit Enforcer",
                modelProvider = AiProviderType.GEMINI_FIREBASE.name,
                modelId = "gemini-3.5-flash-lite",
                permissionsCsv = "READ_COMPANY_MEMORY,ANDROID_NODE_INSPECT",
                status = "ACTIVE"
            )
        )
        dao.upsertAgents(coreAgents)

        val defaultSlots = listOf(
            ApiSlotEntity(
                id = "slot_gemini_firebase",
                label = "Google Gemini (Firebase AI Logic)",
                providerType = AiProviderType.GEMINI_FIREBASE.name,
                baseUrl = AiProviderType.GEMINI_FIREBASE.defaultBaseUrl,
                modelId = AiProviderType.GEMINI_FIREBASE.defaultModel,
                priorityOrder = 1,
                isFreeTier = true,
                isEnabled = true,
                lastTestStatus = "FIREBASE_REQUIRED",
                secretAlias = ""
            ),
            ApiSlotEntity(
                id = "slot_openrouter_free",
                label = "OpenRouter Free Tier",
                providerType = AiProviderType.OPENROUTER.name,
                baseUrl = AiProviderType.OPENROUTER.defaultBaseUrl,
                modelId = AiProviderType.OPENROUTER.defaultModel,
                priorityOrder = 2,
                isFreeTier = true,
                isEnabled = true,
                lastTestStatus = "KEY_NOT_SET",
                secretAlias = "api_key_slot_openrouter_free"
            ),
            ApiSlotEntity(
                id = "slot_groq_fast",
                label = "Groq Inference",
                providerType = AiProviderType.GROQ.name,
                baseUrl = AiProviderType.GROQ.defaultBaseUrl,
                modelId = AiProviderType.GROQ.defaultModel,
                priorityOrder = 3,
                isFreeTier = true,
                isEnabled = true,
                lastTestStatus = "KEY_NOT_SET",
                secretAlias = "api_key_slot_groq_fast"
            ),
            ApiSlotEntity(
                id = "slot_hf_router",
                label = "Hugging Face Router",
                providerType = AiProviderType.HUGGINGFACE.name,
                baseUrl = AiProviderType.HUGGINGFACE.defaultBaseUrl,
                modelId = AiProviderType.HUGGINGFACE.defaultModel,
                priorityOrder = 4,
                isFreeTier = true,
                isEnabled = true,
                lastTestStatus = "KEY_NOT_SET",
                secretAlias = "api_key_slot_hf_router"
            ),
            ApiSlotEntity(
                id = "slot_ollama_local",
                label = "Ollama Self-Hosted",
                providerType = AiProviderType.OLLAMA.name,
                baseUrl = AiProviderType.OLLAMA.defaultBaseUrl,
                modelId = AiProviderType.OLLAMA.defaultModel,
                priorityOrder = 5,
                isFreeTier = true,
                isEnabled = false,
                lastTestStatus = "NOT_TESTED",
                secretAlias = "api_key_slot_ollama_local"
            )
        )
        dao.upsertApiSlots(defaultSlots)

        // Baseline directory of legitimate platforms — explicitly marked UNVERIFIED until user/research verifies live terms.
        val baselinePlatforms = listOf(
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
                registrationRequirements = "GitHub account, 2FA, Stripe/Wise/payout eligibility check for Pakistan",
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
                paymentMethods = "Note: PayPal is unavailable in Pakistan — verify alternative payout support first",
                feesDescription = "No upfront fee",
                taskAvailability = "Depends on demographic & PayPal availability",
                earningPotentialNote = "Restricted in Pakistan if PayPal-only payout is required",
                competitionLevel = "Medium",
                automationPolicy = "Strictly human-only screen/voice tests; automation prohibited",
                termsSummary = "Do NOT automate tests; verify payout compatibility for Pakistan.",
                verificationStatus = "RESTRICTED"
            )
        )
        dao.upsertPlatforms(baselinePlatforms)

        dao.insertMemory(
            MemoryEntryEntity(
                id = "mem_bootstrap_1",
                category = "STRATEGY",
                title = "Zero-Fabrication Operating Charter",
                content = "Aether AI initialized with 9 organizational agents. Financial totals remain $0.00 until verified entries are recorded. Every external outreach, publish action, and transaction requires explicit human approval.",
                confidenceScore = 1.0,
                evidenceSummary = "System initialization policy"
            )
        )
    }
}
