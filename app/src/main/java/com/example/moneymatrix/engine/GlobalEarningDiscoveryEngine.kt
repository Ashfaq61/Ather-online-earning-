package com.example.moneymatrix.engine

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.ResearchCitationEntity
import com.example.data.network.OpenSourceResearchClient
import com.example.moneymatrix.data.DiscoveredOpportunityEntity
import java.util.UUID

/**
 * 1. Global Earning Discovery Engine:
 * Continuously discovers legitimate earning opportunities across Pakistan, US, UK, CA, AU,
 * Europe, Middle East, Asia, Africa, and Other supported regions via official platform directories,
 * API marketplaces, GitHub, Hugging Face, affiliate networks, AI contributor hubs, software
 * marketplaces, digital product stores, remote job boards, and usability testing panels.
 *
 * Always stores sourceUrl, discoveryDate, verificationDate, and eligibilityEvidence.
 * Never fabricates earnings or labels an unverified search hit as VERIFIED_OFFICIAL.
 */
class GlobalEarningDiscoveryEngine(
    private val dao: AetherDao,
    private val researchClient: OpenSourceResearchClient,
    private val verificationEngine: PlatformVerificationEngine
) {
    val supportedRegionBuckets = listOf(
        "PK" to "Pakistan",
        "US" to "United States",
        "UK" to "United Kingdom",
        "CA" to "Canada",
        "AU" to "Australia",
        "EU" to "Europe",
        "ME" to "Middle East",
        "ASIA" to "Asia",
        "AF" to "Africa",
        "OTHER" to "Other Supported"
    )

    /**
     * Baseline verified catalog grounded in real public official platforms across categories A-K
     * with honest country restrictions and payment rails.
     */
    suspend fun seedGlobalBaselineCatalogIfEmpty(selectedCountryCode: String = "PK") {
        if (dao.getDiscoveredOpportunitiesOnce().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val baselineSpecs = buildOfficialPlatformSeeds(selectedCountryCode, now)
        baselineSpecs.forEach { (opp, check) ->
            val profile = verificationEngine.verifyAndPersistPlatform(check, performLiveHttpProbe = false)
            dao.upsertDiscoveredOpportunity(
                opp.copy(
                    confidenceLevel = profile.confidenceLevel,
                    verificationDate = profile.lastVerifiedAt
                )
            )
        }
    }

    /**
     * Runs live autonomous discovery across official URLs, GitHub, and Hugging Face
     * with conservative rate limiting (max 3 API queries per sweep).
     */
    suspend fun runLiveDiscoverySweep(
        regionFilter: String = "ALL",
        categoryGroupFilter: String = "ALL",
        selectedCountryCode: String = "PK",
        githubToken: String? = null,
        hfToken: String? = null
    ): DiscoverySweepSummary {
        seedGlobalBaselineCatalogIfEmpty(selectedCountryCode)
        val now = System.currentTimeMillis()
        val newOrUpdated = mutableListOf<DiscoveredOpportunityEntity>()

        // 1. Live GitHub AI/Micro-SaaS/Automation opportunity query
        val ghQuery = when (categoryGroupFilter) {
            "H_AI_SOFTWARE" -> "micro-saas ai automation template"
            "E_AFFILIATE" -> "affiliate link tracker open source"
            "A_AI_ANNOTATION" -> "rlhf annotation evaluation dataset tool"
            else -> "ai automation workflow micro saas"
        }
        val ghRepos = researchClient.searchGitHub(ghQuery, githubToken).getOrDefault(emptyList()).take(3)
        ghRepos.forEach { repo ->
            val cleanId = "opp_gh_${repo.id}"
            dao.insertCitation(
                ResearchCitationEntity(
                    id = "cit_$cleanId",
                    query = ghQuery,
                    sourceUrl = repo.url,
                    title = repo.fullName,
                    licenseName = repo.licenseName,
                    isVerifiedFact = true,
                    evidenceNote = "GitHub live match (${repo.starsOrDownloads} stars, ${repo.licenseName})",
                    outdatedDepsNote = "Pushed ${repo.updatedAt}"
                )
            )
            // Never mark search result VERIFIED_OFFICIAL without manual business validation; mark OFFICIAL_INFORMATION_AVAILABLE
            val opp = DiscoveredOpportunityEntity(
                id = cleanId,
                title = "Build/Commercialize Tool: ${repo.fullName}",
                platformName = "GitHub / Direct SaaS & B2B",
                sourceUrl = repo.url,
                sourceChannel = "GITHUB",
                categoryGroup = "H_AI_SOFTWARE",
                subcategory = "Automation tools",
                regionBucket = if (regionFilter == "ALL") "PK" else regionFilter,
                countryCodesCsv = "PK,US,UK,CA,AU,EU,ME,ASIA,AF,GLOBAL",
                acceptsPakistan = false, // Repository discovery does not prove Pakistan-paid work eligibility.
                discoveryDate = now,
                verificationDate = 0L, // No official payout or eligibility verification has occurred.
                confidenceLevel = PlatformVerificationEngine.CONF_UNVERIFIED,
                eligibilityEvidence = "GitHub repository discovered. This is a possible software-service lead, not a paid job or payout offer. Confirm license, client demand, country/payment eligibility, and terms before work.",
                httpProbeCode = 0, // No official opportunity endpoint was probed.
                assignedAgentRoleId = "mm_agent_ai_services",
                workMode = "API_INTEGRATION",
                expectedRevenueUsd = 0.0, // Honest: no fabricated revenue from repo search
                platformFeePercent = 0.0, // Unknown until a real marketplace/client contract exists.
                estimatedHours = 0.0, // Not estimated from repository popularity.
                paymentDelayDays = 0, // No payment schedule exists for a discovery lead.
                requiredInvestmentUsd = 0.0,
                availableWorkVolume = 2,
                riskLevel = "MEDIUM",
                hasGenuinePaymentHistory = false,
                requiresHumanApproval = true
            )
            newOrUpdated.add(opp)
        }

        // 2. Live Hugging Face AI contributor & model opportunity query
        val hfModels = researchClient.searchHuggingFace("urdu summarization ocr", hfToken)
            .getOrDefault(emptyList())
            .take(2)
        hfModels.forEach { hf ->
            val cleanId = "opp_hf_${hf.id}"
            dao.insertCitation(
                ResearchCitationEntity(
                    id = "cit_$cleanId",
                    query = "urdu summarization ocr",
                    sourceUrl = hf.url,
                    title = hf.fullName,
                    licenseName = hf.licenseName,
                    isVerifiedFact = true,
                    evidenceNote = "Hugging Face live match (${hf.starsOrDownloads} downloads)",
                    outdatedDepsNote = "Updated ${hf.updatedAt}"
                )
            )
            val opp = DiscoveredOpportunityEntity(
                id = cleanId,
                title = "HF API / Urdu Model Service: ${hf.fullName}",
                platformName = "Hugging Face Hub",
                sourceUrl = hf.url,
                sourceChannel = "HUGGINGFACE",
                categoryGroup = "A_AI_ANNOTATION",
                subcategory = "Urdu annotation",
                regionBucket = "PK",
                countryCodesCsv = "PK,US,UK,CA,AU,EU,ME,ASIA,AF,GLOBAL",
                acceptsPakistan = false, // Model discovery does not establish paid-task eligibility.
                discoveryDate = now,
                verificationDate = 0L, // No official payout or eligibility verification has occurred.
                confidenceLevel = PlatformVerificationEngine.CONF_UNVERIFIED,
                eligibilityEvidence = "Hugging Face model discovered. This is a possible model/service-building lead, not a paid contributor task or guaranteed revenue. Check license, inference costs, customer demand, and country/payment terms before commercialization.",
                httpProbeCode = 0, // No official opportunity endpoint was probed.
                assignedAgentRoleId = "mm_agent_ai_services",
                workMode = "API_INTEGRATION",
                expectedRevenueUsd = 0.0,
                platformFeePercent = 0.0, // Unknown until a real marketplace/client contract exists.
                estimatedHours = 0.0, // Not estimated from model popularity.
                paymentDelayDays = 0, // No payment schedule exists for a discovery lead.
                requiredInvestmentUsd = 0.0,
                availableWorkVolume = 2,
                riskLevel = "MEDIUM",
                hasGenuinePaymentHistory = false,
                requiresHumanApproval = true
            )
            newOrUpdated.add(opp)
        }

        // 3. Re-probe up to 3 curated official websites to update verification timestamps
        val existingOpps = dao.getDiscoveredOpportunitiesOnce().take(3)
        var probedCount = 0
        existingOpps.forEach { existing ->
            if (existing.sourceUrl.startsWith("https://")) {
                val probe = researchClient.verifyOfficialPlatformUrl(existing.sourceUrl)
                probedCount++
                val updated = existing.copy(
                    httpProbeCode = probe.httpCode,
                    verificationDate = now,
                    eligibilityEvidence = "${existing.eligibilityEvidence.substringBefore(" | HTTP Probe:")} | HTTP Probe: ${probe.details}",
                    updatedAt = now
                )
                dao.upsertDiscoveredOpportunity(updated)
            }
        }

        if (newOrUpdated.isNotEmpty()) {
            dao.upsertDiscoveredOpportunities(newOrUpdated)
        }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "mm_agent_scout",
                action = "GLOBAL_DISCOVERY_SWEEP",
                target = "$regionFilter/$categoryGroupFilter",
                policyResult = "ALLOWED",
                details = "Live sweep: ${ghRepos.size} GitHub matches, ${hfModels.size} HuggingFace matches, $probedCount official HTTPS probes."
            )
        )

        return DiscoverySweepSummary(
            githubMatches = ghRepos.size,
            huggingFaceMatches = hfModels.size,
            officialSitesProbed = probedCount,
            newOpportunitiesSaved = newOrUpdated.size
        )
    }

    private fun buildOfficialPlatformSeeds(
        selectedCountry: String,
        now: Long
    ): List<Pair<DiscoveredOpportunityEntity, PlatformVerificationEngine.VerificationChecklistInput>> {
        fun mk(
            id: String,
            title: String,
            platform: String,
            url: String,
            channel: String,
            catGroup: String,
            subcat: String,
            region: String,
            countries: List<String>,
            acceptsPk: Boolean,
            agent: String,
            workMode: String,
            availableWork: String,
            skills: String,
            payMethods: List<String>,
            minPayout: Double,
            fees: String,
            schedule: String,
            restrictions: String,
            idReq: Boolean,
            aiWork: String,
            autoPolicy: String,
            terms: String,
            currencies: List<String>,
            taxDocs: String,
            estRev: Double,
            feePct: Double,
            hours: Double,
            delayDays: Int,
            risk: String
        ): Pair<DiscoveredOpportunityEntity, PlatformVerificationEngine.VerificationChecklistInput> {
            val opp = DiscoveredOpportunityEntity(
                id = id,
                title = title,
                platformName = platform,
                sourceUrl = url,
                sourceChannel = channel,
                categoryGroup = catGroup,
                subcategory = subcat,
                regionBucket = region,
                countryCodesCsv = countries.joinToString(","),
                acceptsPakistan = acceptsPk,
                discoveryDate = now,
                verificationDate = now,
                confidenceLevel = PlatformVerificationEngine.CONF_UNVERIFIED,
                eligibilityEvidence = "Candidate platform only. Country eligibility, current task availability, terms, and payout rails require live official verification before use.",
                assignedAgentRoleId = agent,
                workMode = workMode,
                expectedRevenueUsd = 0.0, // No projected income is treated as verified earning.
                actualRevenueUsd = 0.0,
                platformFeePercent = feePct,
                estimatedHours = hours,
                paymentDelayDays = delayDays,
                requiredInvestmentUsd = 0.0,
                availableWorkVolume = 0, // No live task feed has confirmed available work yet.
                riskLevel = risk,
                historicalSuccessRate = 0.0,
                hasGenuinePaymentHistory = false, // Catalog presence is not payment evidence.
                requiresHumanApproval = true,
                requiredSkillsSummary = skills,
                paymentMethodsCsv = payMethods.joinToString(", "),
                minPayoutUsd = minPayout,
                paymentSchedule = schedule
            )
            val check = PlatformVerificationEngine.VerificationChecklistInput(
                platformId = "pv_$id",
                platformName = platform,
                officialUrl = url,
                selectedCountryCode = selectedCountry,
                isGenuineEntity = true,
                acceptsSelectedCountry = selectedCountry == "GLOBAL" || selectedCountry in countries || (selectedCountry == "PK" && acceptsPk),
                registrationOpen = false,
                availableWork = availableWork,
                requiredSkills = skills,
                actualPaymentMethods = payMethods,
                minPayoutUsd = minPayout,
                feesDescription = fees,
                paymentSchedule = schedule,
                countryRestrictions = restrictions,
                requiresIdVerification = idReq,
                permitsAiAssistedWork = aiWork,
                permitsAutomation = autoPolicy,
                termsSummary = terms,
                supportedCountries = countries,
                supportedCurrencies = currencies,
                taxDocumentation = taxDocs,
                hasVerifiedOfficialUrl = false,
                hasOfficialDocsAndTos = false
            )
            return opp to check
        }

        return listOf(
            mk(
                "opp_outlier_ai", "AI Response Ranking, Urdu & STEM Evaluation",
                "Outlier AI (Scale)", "https://outlier.ai", "AI_CONTRIBUTOR",
                "A_AI_ANNOTATION", "Urdu annotation,STEM annotation,AI model evaluation", "OTHER",
                listOf("US", "UK", "CA", "AU", "EU"), false,
                "mm_agent_ai_services", "MANUAL_WORKFLOW",
                "RLHF ranking, Urdu linguistics, math/code STEM grading, authorized red-teaming",
                "English/Urdu fluency, Python/STEM reasoning",
                listOf("PAYONEER", "DIRECT_BANK_TRANSFER", "PAYPAL"), 5.0,
                "No platform commission; Payoneer/FX conversion ~2%", "Weekly Tuesday payouts",
                "Prohibits pasting LLM output directly as human evaluation", true,
                "RESTRICTED", "NO_AUTOMATION", "Strict human authenticity & NDA on client prompts",
                listOf("USD", "PKR"), "W-8BEN / tax residency declaration", 120.0, 2.0, 6.0, 7, "LOW"
            ),
            mk(
                "opp_upwork_global", "Programming, Web Dev, Research & AI Systems",
                "Upwork", "https://www.upwork.com", "FREELANCE_MARKETPLACE",
                "B_FREELANCING", "Upwork,Programming,Website development", "PK",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF", "OTHER"), true,
                "mm_agent_freelance", "AUTHORIZED_BROWSER_WORKFLOW",
                "Full-stack Kotlin/Web dev, AI integration, B2B research, VA contracts",
                "Software engineering, technical writing, client comms",
                listOf("PAYONEER", "PAKISTAN_BANK_IBAN", "DIRECT_BANK_TRANSFER", "WISE"), 1.0,
                "10% freelancer service fee + Connects cost", "Weekly/milestone after 5-10 day security hold",
                "Requires accurate location & single KYC-verified profile", true,
                "DISCLOSURE_REQUIRED", "OFFICIAL_API_ONLY", "Proposals and work must match client contract",
                listOf("USD", "PKR", "GBP", "EUR"), "W-8BEN-E / CNIC verification", 250.0, 10.0, 10.0, 10, "LOW"
            ),
            mk(
                "opp_fiverr_pk", "Fiverr Digital Services & Automation Gigs",
                "Fiverr", "https://www.fiverr.com", "FREELANCE_MARKETPLACE",
                "B_FREELANCING", "Fiverr,Graphic design,Video editing,Content writing", "PK",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF", "OTHER"), true,
                "mm_agent_freelance", "AUTHORIZED_BROWSER_WORKFLOW",
                "Fixed-price gigs: app development, video editing, AI workflow setup",
                "Portfolio delivery & strict SLA response",
                listOf("PAYONEER", "PAKISTAN_BANK_IBAN", "PAYPAL"), 20.0,
                "20% seller service fee", "14-day clearing window after order completion",
                "All communication & payouts must stay on Fiverr", true,
                "DISCLOSURE_REQUIRED", "NO_AUTOMATION", "No off-platform payments or fake reviews",
                listOf("USD", "PKR", "EUR", "GBP"), "Tax form / CNIC KYC", 150.0, 20.0, 8.0, 14, "LOW"
            ),
            mk(
                "opp_utest_qa", "uTest Global App, Browser & Bug Testing",
                "uTest (Applause)", "https://www.utest.com", "PAID_RESEARCH",
                "C_APP_TESTING", "uTest,Android app testing,Bug reporting,QA testing", "PK",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF"), true,
                "mm_agent_reviews", "MANUAL_WORKFLOW",
                "Exploratory Android/Web bug hunts, localization QA, usability cycles",
                "Bug reproduction steps, ADB/logcat capture, clear English",
                listOf("PAYONEER", "PAYPAL"), 10.0,
                "Zero platform cut; Payoneer minimum withdrawal fees apply", "Bi-monthly (15th & end of month)",
                "Requires real hardware device (emulators disallowed unless specified)", true,
                "PERMITTED", "NO_AUTOMATION", "Strict NDA on pre-release builds",
                listOf("USD", "PKR"), "Tax info on payout setup", 65.0, 2.0, 5.0, 15, "LOW"
            ),
            mk(
                "opp_darepk_micro", "DarePK Local Research & Microtasks (Pakistan)",
                "DarePK", "https://www.darepk.com", "OFFICIAL_WEBSITE",
                "D_MICROTASKS", "DarePK,Research surveys,Small business projects", "PK",
                listOf("PK"), true,
                "mm_agent_microtasks", "MANUAL_WORKFLOW",
                "Verified local research surveys, student/SMB micro-gigs, regional tasks",
                "Pakistani market context, data accuracy, Urdu/English",
                listOf("JAZZCASH", "EASYPAISA", "PAKISTAN_BANK_IBAN"), 3.6,
                "Low local rail transfer fee (~0-2%)", "Upon task approval",
                "Pakistan residents only (+92 phone & local wallet)", true,
                "DISCLOSURE_REQUIRED", "NO_AUTOMATION", "No bot submissions; authentic responses only",
                listOf("PKR"), "CNIC / local wallet match", 25.0, 2.0, 4.0, 5, "LOW"
            ),
            mk(
                "opp_partnerstack_aff", "PartnerStack Recurring B2B SaaS Affiliates",
                "PartnerStack", "https://partnerstack.com", "AFFILIATE_NETWORK",
                "E_AFFILIATE", "PartnerStack,Impact,CJ Affiliate,Awin", "US",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF"), true,
                "mm_agent_affiliate", "API_INTEGRATION",
                "B2B SaaS recurring referral commissions (15%-30%)",
                "Technical content, SEO reviews, legitimate SaaS distribution",
                listOf("STRIPE_CONNECT", "PAYONEER", "PAYPAL", "DIRECT_BANK_TRANSFER"), 5.0,
                "0% publisher fee; Stripe/Payoneer FX spread", "Monthly net-15 payout cycle",
                "No incentivized clicks, brand-bidding unless approved, or cookie stuffing", true,
                "PERMITTED", "OFFICIAL_API_ONLY", "Must comply with FTC/affiliate disclosure rules",
                listOf("USD", "CAD", "GBP", "EUR"), "W-8BEN / W-9 required prior to payout", 180.0, 3.0, 10.0, 30, "MEDIUM"
            ),
            mk(
                "opp_gumroad_products", "Gumroad & Payhip Software/Prompt/Template Store",
                "Gumroad / Payhip", "https://gumroad.com", "DIGITAL_PRODUCT_MARKETPLACE",
                "F_DIGITAL_PRODUCTS", "Gumroad,Payhip,Digital templates,Software downloads,AI prompts", "US",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF"), true,
                "mm_agent_digital_products", "OFFICIAL_EXPORT",
                "Sell SaaS kits, Kotlin templates, ebooks, courses, design packs",
                "Original IP product creation, documentation, licensing",
                listOf("PAYONEER", "DIRECT_BANK_TRANSFER", "WISE", "PAYPAL"), 10.0,
                "Gumroad 10% flat + payment processor fee; Payhip 5% free plan", "Weekly payouts after verification hold",
                "Verify Pakistan direct bank/Payoneer payout availability in settings", true,
                "PERMITTED", "OFFICIAL_API_ONLY", "Must own full copyright to digital assets",
                listOf("USD", "PKR", "GBP", "EUR"), "Tax/identity verification required", 140.0, 10.0, 8.0, 7, "LOW"
            ),
            mk(
                "opp_youtube_partner", "YouTube Educational Long-Form & Shorts Monetization",
                "YouTube Studio", "https://studio.youtube.com", "OFFICIAL_WEBSITE",
                "G_CONTENT", "YouTube,Shorts,Original educational videos,Sponsorships", "GLOBAL",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF", "OTHER"), true,
                "mm_agent_content", "OFFICIAL_EXPORT",
                "Original educational explainers, tech tutorials, Shorts, sponsorships, memberships",
                "Original scriptwriting, licensed voice/video editing, SEO",
                listOf("DIRECT_BANK_TRANSFER", "PAKISTAN_BANK_IBAN"), 100.0,
                "YouTube 45% AdSense share on long-form; bank wire fee", "Monthly AdSense cycle (21st-26th)",
                "Zero fake views/subs/watch-time bots; original non-reused content only", true,
                "DISCLOSURE_REQUIRED", "NO_AUTOMATION", "Mandatory synthetic/altered content label when applicable",
                listOf("USD", "PKR", "GBP", "EUR"), "AdSense PIN + US W-8BEN tax form", 110.0, 5.0, 12.0, 30, "MEDIUM"
            ),
            mk(
                "opp_daraz_pk", "Daraz Pakistan Marketplace & Digital/Physical Seller Hub",
                "Daraz Seller Center", "https://sellercenter.daraz.pk", "OFFICIAL_WEBSITE",
                "I_ECOMMERCE", "Daraz,Local online stores,Physical products", "PK",
                listOf("PK", "ASIA"), true,
                "mm_agent_freelance", "AUTHORIZED_BROWSER_WORKFLOW",
                "Verified e-commerce storefront, consumer electronics accessories, local fulfillment",
                "Inventory sourcing, catalog SEO, order SLA management",
                listOf("PAKISTAN_BANK_IBAN", "RAAST"), 5.0,
                "Category commission 4%-18% + payment processing fee", "Bi-weekly local bank settlement",
                "Requires Pakistani CNIC and local bank IBAN matching seller identity", true,
                "PERMITTED", "OFFICIAL_API_ONLY", "Authentic products only; strict counterfeit ban",
                listOf("PKR"), "CNIC / NTN for Daraz Mall", 160.0, 12.0, 14.0, 14, "MEDIUM"
            ),
            mk(
                "opp_preply_edu", "Preply Language (Urdu/English) & Technical Tutoring",
                "Preply", "https://preply.com", "REMOTE_JOBS",
                "J_EDUCATION", "Online tutoring,Language teaching,Technical training", "EU",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF", "OTHER"), true,
                "mm_agent_content", "MANUAL_WORKFLOW",
                "1-on-1 live Urdu, English, coding, math, and technical coaching",
                "Teaching communication, webcam/mic setup, curriculum structure",
                listOf("PAYONEER", "WISE", "PAYPAL"), 5.0,
                "Commission tiers 33% down to 18% based on teaching hours", "Instant payout request after lesson confirmation",
                "Requires genuine tutor ID & intro video", true,
                "PERMITTED", "NO_AUTOMATION", "Live human instruction required",
                listOf("USD", "EUR", "PKR"), "Tutor identity & payout KYC", 95.0, 18.0, 6.0, 3, "LOW"
            ),
            mk(
                "opp_b2b_automation", "B2B Automation Consulting, Stock Media & Micro-SaaS APIs",
                "Direct B2B / RapidAPI / Substack", "https://rapidapi.com/hub", "API_MARKETPLACE",
                "K_ADDITIONAL", "Business automation consulting,Stock media licensing,Newsletter subscriptions", "US",
                listOf("PK", "US", "UK", "CA", "AU", "EU", "ME", "ASIA", "AF"), true,
                "mm_agent_profit_intelligence", "API_INTEGRATION",
                "Managed APIs, n8n/Node automation retainers, technical newsletters",
                "TypeScript/Python APIs, PostgreSQL, documentation",
                listOf("STRIPE_CONNECT", "PAYONEER", "WISE", "DIRECT_BANK_TRANSFER"), 25.0,
                "Marketplace/processor 3%-20%", "Monthly payout schedule",
                "RapidAPI/Stripe requires eligible payout jurisdiction or Payoneer partner", true,
                "PERMITTED", "OFFICIAL_API_ONLY", "Respect client data privacy & open-source licenses",
                listOf("USD", "EUR", "GBP"), "W-8BEN / Business tax profile", 300.0, 10.0, 15.0, 30, "MEDIUM"
            )
        )
    }

    data class DiscoverySweepSummary(
        val githubMatches: Int,
        val huggingFaceMatches: Int,
        val officialSitesProbed: Int,
        val newOpportunitiesSaved: Int
    )
}
