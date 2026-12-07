package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.moneymatrix.data.GlobalCategoryEntity

/**
 * 2. Configurable Earning Category Registry:
 * Preserves all 16 canonical Money Matrix categories intact while dynamically extending
 * the ecosystem with the 11 Global Autonomous Earning 2026 families (A through K).
 */
class GlobalCategoryRegistry(
    private val dao: AetherDao
) {
    val legacyCanonical16: List<String> = listOf(
        "DRAMA_WATCHING",
        "VIDEO_WATCHING",
        "ADS_WATCHING",
        "PAID_SURVEYS",
        "PRODUCT_TESTING",
        "APP_TESTING",
        "WEBSITE_TESTING",
        "PAID_REVIEWS",
        "MICROTASKS",
        "FREELANCING",
        "AFFILIATE_MARKETING",
        "DIGITAL_PRODUCTS",
        "AI_SERVICES",
        "CONTENT_CREATION",
        "REMOTE_JOBS",
        "REFERRAL_PROGRAMS"
    )

    fun defaultCategoryEntities(now: Long = System.currentTimeMillis()): List<GlobalCategoryEntity> {
        val legacy = legacyCanonical16.map { code ->
            GlobalCategoryEntity(
                id = "cat_legacy_${code.lowercase()}",
                groupCode = "LEGACY_16",
                displayName = code.replace('_', ' ').lowercase()
                    .split(' ')
                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } },
                subcategoriesCsv = code,
                primaryAgentRoleId = when (code) {
                    "DRAMA_WATCHING", "VIDEO_WATCHING" -> "mm_agent_drama"
                    "ADS_WATCHING" -> "mm_agent_ads"
                    "PAID_REVIEWS" -> "mm_agent_reviews"
                    "PAID_SURVEYS" -> "mm_agent_surveys"
                    "MICROTASKS" -> "mm_agent_microtasks"
                    "FREELANCING", "REMOTE_JOBS" -> "mm_agent_freelance"
                    "AFFILIATE_MARKETING", "REFERRAL_PROGRAMS" -> "mm_agent_affiliate"
                    "DIGITAL_PRODUCTS" -> "mm_agent_digital_products"
                    "AI_SERVICES" -> "mm_agent_ai_services"
                    "CONTENT_CREATION" -> "mm_agent_content"
                    "PRODUCT_TESTING", "APP_TESTING", "WEBSITE_TESTING" -> "mm_agent_reviews"
                    else -> "mm_agent_scout"
                },
                isLegacyCanonical = true,
                isEnabled = true,
                discoveryKeywordsCsv = code.lowercase().replace('_', ' '),
                updatedAt = now
            )
        }

        val expanded2026 = listOf(
            GlobalCategoryEntity(
                id = "cat_a_ai_annotation",
                groupCode = "A_AI_ANNOTATION",
                displayName = "A. AI Data Annotation",
                subcategoriesCsv = "Urdu annotation,English annotation,Image labeling,Video labeling,Audio transcription,AI response ranking,AI model evaluation,STEM annotation,Translation,Red-teaming within authorized guidelines",
                primaryAgentRoleId = "mm_agent_ai_services",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "rlhf,urdu annotation,ai evaluation,stem annotation,outlier,alignerr",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_b_freelancing",
                groupCode = "B_FREELANCING",
                displayName = "B. Freelancing",
                subcategoriesCsv = "Fiverr,Upwork,Programming,Graphic design,Video editing,Website development,Research,Content writing,Virtual assistance",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "fiverr,upwork,kotlin,web dev,research,virtual assistant",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_c_app_testing",
                groupCode = "C_APP_TESTING",
                displayName = "C. App & Website Testing",
                subcategoriesCsv = "uTest,Authorized usability testing,Bug reporting,Browser testing,Android app testing,QA testing",
                primaryAgentRoleId = "mm_agent_reviews",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "utest,usability testing,android qa testing,bug bounty",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_d_microtasks",
                groupCode = "D_MICROTASKS",
                displayName = "D. Microtasks",
                subcategoriesCsv = "DarePK,Research surveys,Authorized data collection,Small business projects,Image and audio tasks",
                primaryAgentRoleId = "mm_agent_microtasks",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "darepk,microtask,data collection,surveys,audio capture",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_e_affiliate",
                groupCode = "E_AFFILIATE",
                displayName = "E. Affiliate Marketing",
                subcategoriesCsv = "Amazon Associates,Impact,PartnerStack,CJ Affiliate,Awin,Verified SaaS partner programs",
                primaryAgentRoleId = "mm_agent_affiliate",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "partnerstack,impact affiliate,amazon associates,cj affiliate,awin",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_f_digital_products",
                groupCode = "F_DIGITAL_PRODUCTS",
                displayName = "F. Digital Products",
                subcategoriesCsv = "Gumroad,Etsy,Payhip,Digital templates,Ebooks,Online courses,Graphics,AI prompts,Software downloads",
                primaryAgentRoleId = "mm_agent_digital_products",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "gumroad,payhip,etsy digital,notion template,prompt pack",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_g_content",
                groupCode = "G_CONTENT",
                displayName = "G. Content Monetization",
                subcategoriesCsv = "YouTube,Shorts,Original educational videos,Sponsorships,UGC,Creator memberships",
                primaryAgentRoleId = "mm_agent_content",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "youtube partner,shorts,educational video,ugc creator,memberships",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_h_ai_software",
                groupCode = "H_AI_SOFTWARE",
                displayName = "H. AI Software Business",
                subcategoriesCsv = "Micro-SaaS,AI chatbot development,Automation tools,Subscription software,API services,AI agents for businesses",
                primaryAgentRoleId = "mm_agent_ai_services",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "micro saas,ai chatbot,n8n automation,api service,b2b agent",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_i_ecommerce",
                groupCode = "I_ECOMMERCE",
                displayName = "I. E-Commerce",
                subcategoriesCsv = "Daraz,Authorized international marketplaces,Digital downloads,Print-on-demand,Physical products,Local online stores",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "daraz seller,print on demand,shopify,digital downloads",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_j_education",
                groupCode = "J_EDUCATION",
                displayName = "J. Education",
                subcategoriesCsv = "Online tutoring,Language teaching,Technical training,Course creation",
                primaryAgentRoleId = "mm_agent_content",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "preply,online tutoring,technical training,urdu language tutor",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_k_additional",
                groupCode = "K_ADDITIONAL",
                displayName = "K. Additional Revenue Models",
                subcategoriesCsv = "Stock media licensing,Newsletter subscriptions,Website advertising,B2B research,Business automation consulting,Video production services,Digital agency services",
                primaryAgentRoleId = "mm_agent_profit_intelligence",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "stock licensing,substack newsletter,b2b research,automation consulting,agency",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_l_physical_ai",
                groupCode = "L_PHYSICAL_AI",
                displayName = "L. Physical AI Data Collection",
                subcategoriesCsv = "First-person video,Household tasks,Shop/retail,Workshop mechanical,Agriculture/farming,Urdu/Punjabi transcription,Image/video annotation",
                primaryAgentRoleId = "mm_agent_ai_services",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "nexorbit,egocentric video,robotics data,urdu transcription,punjabi speech",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_m_cybersecurity",
                groupCode = "M_CYBERSECURITY",
                displayName = "M. Cybersecurity Revenue",
                subcategoriesCsv = "HackerOne,Bugcrowd,Immunefi,Authorized VDP,Paid security audits,Security testing contracts",
                primaryAgentRoleId = "mm_agent_scam_investigator",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "hackerone,bugcrowd,immunefi,vdp,security audit",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_n_ai_marketplace",
                groupCode = "N_AI_MARKETPLACE",
                displayName = "N. AI Agent Marketplace",
                subcategoriesCsv = "Research services,Document processing,Software development,Data analysis,Business automation,Support automation,API services",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "agent marketplace,api services,document automation,b2b research",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_o_compute_gpu",
                groupCode = "O_COMPUTE_GPU",
                displayName = "O. Compute & GPU Rental",
                subcategoriesCsv = "Vast.ai,Salad,CUDA workstation evaluation,Power & net profitability check",
                primaryAgentRoleId = "mm_agent_profit_intelligence",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "vast.ai,salad gpu,cuda compute rental",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_p_game_testing",
                groupCode = "P_GAME_TESTING",
                displayName = "P. Game Testing",
                subcategoriesCsv = "PlaytestCloud,GameTester,Android playtests,PC beta QA,Feedback submission",
                primaryAgentRoleId = "mm_agent_reviews",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "playtestcloud,gametester,game qa,beta playtest",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_q_oss_bounties",
                groupCode = "Q_OSS_BOUNTIES",
                displayName = "Q. Open-Source Bounties",
                subcategoriesCsv = "GitHub issue bounties,BountyHub,Algora OSS,OSS Fund,make.fun coding challenges",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "github bounty,algora,bountyhub,make.fun,oss fund",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_r_grants_credits",
                groupCode = "R_GRANTS_CREDITS",
                displayName = "R. Grants & Startup Credits",
                subcategoriesCsv = "Google for Startups,Microsoft for Startups,Cloud credits,AI research grants,OSS grants,Accelerators",
                primaryAgentRoleId = "mm_agent_treasury",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "google startups credits,microsoft founders hub,nlnet grant,startup credits",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_s_social_intel",
                groupCode = "S_SOCIAL_INTEL",
                displayName = "S. Social Media Revenue Intel",
                subcategoriesCsv = "YouTube Partner Program,Facebook Stars,Snapchat Creator,TikTok Rewards,Instagram Monetization",
                primaryAgentRoleId = "mm_agent_content",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "youtube partner pakistan,facebook stars eligibility,tiktok rewards countries",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_t_v3_agent_marketplace",
                groupCode = "T_V3_AGENT_MARKETPLACE",
                displayName = "T. AI Agent Marketplaces & Crypto Controls",
                subcategoriesCsv = "Atto Marketplace,Execution Market,TaskMarket,Algora,Superteam Earn,Segregated Crypto Wallet",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "atto marketplace,execution market,taskmarket,algora,superteam earn",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_u_api_factory",
                groupCode = "U_API_FACTORY",
                displayName = "U. API Business Factory",
                subcategoriesCsv = "Urdu translation API,Speech-to-text,Text-to-speech,Image processing,Document extraction,AI research,Business automation,Dev productivity",
                primaryAgentRoleId = "mm_agent_ai_services",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "urdu translation api,stt api,tts api,document extraction api,metered rest api",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_v_software_factory",
                groupCode = "V_SOFTWARE_FACTORY",
                displayName = "V. Software Product Factory",
                subcategoriesCsv = "Chrome extensions,Android utilities,Productivity tools,AI plugins,Business management software,WordPress plugins,SaaS apps",
                primaryAgentRoleId = "mm_agent_ai_services",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "chrome extension,android utility,wordpress plugin,micro saas,semver",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_w_local_agency",
                groupCode = "W_LOCAL_AGENCY",
                displayName = "W. Local & Intl Business Agency",
                subcategoriesCsv = "Websites,E-commerce stores,WhatsApp Business,Appointment systems,Inventory software,CRM,AI support,Digital marketing",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "pakistan web agency,whatsapp business integration,ecommerce store,inventory crm",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_x_media_licensing",
                groupCode = "X_MEDIA_LICENSING",
                displayName = "X. Data & Media Licensing",
                subcategoriesCsv = "Original Urdu audio,Licensed photos,Video footage,Educational datasets,Graphics,Templates,Research guides",
                primaryAgentRoleId = "mm_agent_digital_products",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "media licensing,urdu audio licensing,educational dataset,royalty free provenance",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_y_multilingual_support",
                groupCode = "Y_MULTILINGUAL_SUPPORT",
                displayName = "Y. Multilingual Support Business",
                subcategoriesCsv = "Urdu support,English support,Roman Urdu support,Chat,Email,Order tracking,FAQ automation,Tickets",
                primaryAgentRoleId = "mm_agent_compliance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "urdu customer support,roman urdu support,omnichannel ticketing",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_z_sales_crm",
                groupCode = "Z_SALES_CRM",
                displayName = "Z. Business Sales & CRM",
                subcategoriesCsv = "Lead discovery,Sales pipeline,Quotations,Approval-gated contracts,Invoices,Subscriptions,Refunds & disputes",
                primaryAgentRoleId = "mm_agent_freelance",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "b2b sales pipeline,crm quotations,subscription invoicing,contract approval",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_aa_finance_legal",
                groupCode = "AA_FINANCE_LEGAL",
                displayName = "AA. Financial, Tax & Legal",
                subcategoriesCsv = "Country tax records,Business expenses,P&L calculation,Export docs,Currency reconciliation,Compliance reminders",
                primaryAgentRoleId = "mm_agent_treasury",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "pakistan fbr it export,pseb prc,p&l reconciliation,compliance reminder",
                updatedAt = now
            ),
            GlobalCategoryEntity(
                id = "cat_ab_opportunity_hunter",
                groupCode = "AB_OPPORTUNITY_HUNTER",
                displayName = "AB. Permanent Opportunity Hunter",
                subcategoriesCsv = "Official websites,Agent marketplaces,GitHub API,Hugging Face API,Software markets,Local contracts",
                primaryAgentRoleId = "mm_agent_scout",
                isLegacyCanonical = false,
                isEnabled = true,
                discoveryKeywordsCsv = "opportunity hunter,github search,huggingface search,verified payment evidence",
                updatedAt = now
            )
        )
        return legacy + expanded2026
    }

    suspend fun seedCategoriesIfMissing() {
        val existing = dao.getGlobalCategoriesOnce().associateBy { it.id }
        val defaults = defaultCategoryEntities()
        val missing = defaults.filter { it.id !in existing }
        if (missing.isNotEmpty()) {
            dao.upsertGlobalCategories(missing)
        }
    }

    suspend fun registerCustomCategory(
        displayName: String,
        groupCode: String,
        subcategoriesCsv: String,
        agentRoleId: String,
        keywordsCsv: String
    ): GlobalCategoryEntity {
        val cleanId = "cat_custom_${displayName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24)}"
        val entity = GlobalCategoryEntity(
            id = cleanId,
            groupCode = groupCode.ifBlank { "K_ADDITIONAL" },
            displayName = displayName.trim(),
            subcategoriesCsv = subcategoriesCsv.trim(),
            primaryAgentRoleId = agentRoleId.ifBlank { "mm_agent_scout" },
            isLegacyCanonical = false,
            isEnabled = true,
            discoveryKeywordsCsv = keywordsCsv.trim()
        )
        dao.upsertGlobalCategory(entity)
        return entity
    }

    suspend fun setCategoryEnabled(categoryId: String, enabled: Boolean) {
        val current = dao.getGlobalCategoriesOnce().firstOrNull { it.id == categoryId } ?: return
        dao.upsertGlobalCategory(current.copy(isEnabled = enabled, updatedAt = System.currentTimeMillis()))
    }
}
