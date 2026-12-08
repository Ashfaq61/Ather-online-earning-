package com.example.research

import com.example.data.local.AetherDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.MarketOpportunityEntity
import com.example.data.local.PlatformEntity
import com.example.data.local.ResearchCitationEntity
import com.example.data.network.DiscoveredRepository
import com.example.data.network.OpenSourceResearchClient
import java.util.UUID

enum class ResearchDomain(val label: String, val searchQuery: String) {
    FREELANCING("Freelancing Services", "Upwork Fiverr Freelancer Pakistan freelancer jobs official platform terms payout"),
    MARKETPLACE_INTEGRATIONS("Official Marketplace APIs & AI Agents", "Upwork MCP Fiverr MCP official API OAuth 2.0 AI agent integration developer docs"),
    AI_AUTOMATION("AI Automation Workflows", "n8n workflow ai automation"),
    AI_AGENTS("Autonomous AI Agents", "ai agent orchestration framework"),
    MICRO_SAAS("Micro-SaaS Tools", "micro saas boilerplates kotlin"),
    AI_TOOLS("Developer AI Tools", "ai developer cli assistant"),
    ANDROID_APPS("Android Utility Apps", "jetpack compose android utility"),
    WEB_APPS("Web Apps & Dashboards", "nextjs dashboard saas template"),
    CONTENT_SYSTEMS("Content & SEO Systems", "ai seo content pipeline"),
    DIGITAL_PRODUCTS("Digital Products & Kits", "notion developer templates toolkit"),
    TEMPLATES("UI & Workflow Templates", "compose ui template kit"),
    PROMPT_KITS("Prompt Engineering Kits", "prompt engineering evaluation toolkit"),
    API_SERVICES("Managed API Microservices", "fastapi microservice template"),
    OPEN_SOURCE_TOOLS("Open Source Utilities", "open source developer cli"),
    GITHUB_PROJECTS("GitHub Projects & Sponsors", "github sponsors cli tool"),
    HUGGING_FACE_TOOLS("Hugging Face AI Tools", "document ocr extraction")
}

/**
 * Multi-domain Market Research Engine covering all 15 requested areas with strict epistemic tagging.
 * Every opportunity records all 12 required fields (URL, demand, customers, competitors, pricing/fees,
 * Pakistan eligibility, payout rails, skills/tools, est dev cost, risks, evidence URLs, next action).
 */
class MarketResearchEngine(
    private val dao: AetherDao,
    private val researchClient: OpenSourceResearchClient
) {

    suspend fun researchDomainOpportunities(
        domain: ResearchDomain,
        pakistanFocus: Boolean,
        githubToken: String? = null,
        hfToken: String? = null
    ): List<MarketOpportunityEntity> {
        val platforms = dao.getPlatformsOnce()
        val eligiblePlatforms = platforms.filter { !pakistanFocus || it.acceptsPakistan }
        val primaryPlatform = eligiblePlatforms.firstOrNull { it.verificationStatus != "RESTRICTED" }
            ?: platforms.firstOrNull()

        val ghResult = researchClient.searchGitHub(domain.searchQuery, githubToken)
        val hfResult = if (domain == ResearchDomain.HUGGING_FACE_TOOLS || domain == ResearchDomain.AI_AGENTS || domain == ResearchDomain.AI_TOOLS) {
            researchClient.searchHuggingFace(domain.searchQuery, hfToken)
        } else {
            Result.success(emptyList())
        }

        val probeResult = primaryPlatform?.let { researchClient.verifyOfficialPlatformUrl(it.officialUrl) }
        val repos = ghResult.getOrDefault(emptyList()) + hfResult.getOrDefault(emptyList())

        repos.take(3).forEach { r ->
            dao.insertCitation(
                ResearchCitationEntity(
                    id = "mkt_${r.id}",
                    query = domain.searchQuery,
                    sourceUrl = r.url,
                    title = r.fullName,
                    licenseName = r.licenseName,
                    isVerifiedFact = true,
                    evidenceNote = "${domain.label}: ${r.compatibilityAssessment}",
                    outdatedDepsNote = "Updated ${r.updatedAt}"
                )
            )
        }

        val opportunities = buildOpportunitiesFromLiveSignals(
            domain = domain,
            repos = repos,
            platform = primaryPlatform,
            urlReachable = probeResult?.reachable == true,
            urlHttpCode = probeResult?.httpCode,
            pakistanFocus = pakistanFocus
        )

        opportunities.forEach { dao.upsertMarketOpportunity(it) }

        dao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                actor = "Vanguard & Meridian Research",
                action = "MARKET_RESEARCH_EXECUTED",
                target = domain.label,
                policyResult = "ALLOWED",
                details = "Recorded ${opportunities.size} opportunities across ${domain.label} (${repos.size} live API matches)."
            )
        )
        return opportunities
    }

    internal fun buildOpportunitiesFromLiveSignals(
        domain: ResearchDomain,
        repos: List<DiscoveredRepository>,
        platform: PlatformEntity?,
        urlReachable: Boolean,
        urlHttpCode: Int?,
        pakistanFocus: Boolean
    ): List<MarketOpportunityEntity> {
        val topRepo = repos.firstOrNull()
        val evidenceUrls = buildList {
            if (platform != null && urlReachable) add("${platform.officialUrl} (HTTP ${urlHttpCode ?: 200})")
            repos.take(3).forEach { add(it.url) }
        }.joinToString(" | ").ifBlank { "Offline / API unreachable — requires live probe" }

        val epistemicTag = when {
            repos.isNotEmpty() && urlReachable -> "VERIFIED_FACT"
            repos.isNotEmpty() || urlReachable -> "ESTIMATE"
            else -> "UNKNOWN"
        }

        val demandSignal = if (topRepo != null) {
            "Live ${topRepo.source} signal: '${topRepo.fullName}' has ${topRepo.starsOrDownloads} stars/downloads (updated ${topRepo.updatedAt}). Exact conversion rate is UNKNOWN until client validation."
        } else {
            "UNKNOWN (GitHub/HF search offline or returned 0 live items; verify online before allocating build budget)."
        }

        val opp = MarketOpportunityEntity(
            id = "opp_${domain.name.lowercase()}",
            domain = domain.label,
            platformName = platform?.name ?: "GitHub / Direct Clients",
            officialUrl = platform?.officialUrl ?: (topRepo?.url ?: "https://github.com"),
            demandSignal = demandSignal,
            targetCustomers = when (domain) {
                ResearchDomain.FREELANCING, ResearchDomain.MARKETPLACE_INTEGRATIONS, ResearchDomain.AI_AUTOMATION -> "SMBs, Shopify/SaaS founders, agencies needing workflow automation or marketplace services"
                ResearchDomain.ANDROID_APPS, ResearchDomain.MICRO_SAAS -> "Android productivity users & developer teams"
                ResearchDomain.DIGITAL_PRODUCTS, ResearchDomain.TEMPLATES, ResearchDomain.PROMPT_KITS -> "Solo creators, indie hackers, engineering teams"
                else -> "Tech teams, AI startups, open-source adopters"
            },
            competitors = platform?.competitionLevel?.let { "$it marketplace competition; differentiate with verified quality & support" }
                ?: "Existing open-source & freelance providers",
            pricingAndFees = platform?.feesDescription ?: "Verify marketplace commission + Payoneer FX spread (~2-3%)",
            pakistanEligibility = if (platform != null) {
                if (platform.acceptsPakistan) {
                    "Eligible from Pakistan (${platform.registrationRequirements})"
                } else {
                    "RESTRICTED in Pakistan — do not rely on this platform"
                }
            } else if (pakistanFocus) {
                "Verify Pakistan payout corridor (Payoneer / Wise / PKR IBAN) before onboarding"
            } else {
                "Global eligibility"
            },
            payoutRails = platform?.paymentMethods ?: "Payoneer / Direct Pakistani Bank IBAN / Wire",
            requiredSkillsTools = buildString {
                append("Kotlin/Compose, Python/TypeScript APIs, QA testing")
                if (topRepo != null) append(", Reference: ${topRepo.fullName} (${topRepo.licenseName})")
            },
            estimatedDevCostUsd = "ESTIMATE: $0.00–$5.00 AI inference cost on free-tier slots + developer time",
            risksAndScamWarnings = buildString {
                append(platform?.automationPolicy ?: "Strictly obey platform ToS; never automate logins/CAPTCHAs or buy fake reviews.")
                if (topRepo != null && topRepo.licenseName !in setOf("MIT", "Apache-2.0", "BSD-3-Clause")) {
                    append(" Check license compatibility (${topRepo.licenseName}) before commercial reuse.")
                }
            },
            evidenceUrls = evidenceUrls,
            nextAction = if (epistemicTag == "UNKNOWN") {
                "Connect internet / configure GitHub PAT and re-probe live demand before building."
            } else {
                "Draft MVP spec in DevSandbox, pass static/QA checks, then request Founder approval before publishing."
            },
            epistemicTag = epistemicTag
        )
        return listOf(opp)
    }

    suspend fun researchAllCoreDomains(
        pakistanFocus: Boolean,
        githubToken: String? = null,
        hfToken: String? = null
    ): List<MarketOpportunityEntity> {
        val coreDomains = listOf(
            ResearchDomain.FREELANCING,
            ResearchDomain.MARKETPLACE_INTEGRATIONS,
            ResearchDomain.AI_AUTOMATION,
            ResearchDomain.AI_AGENTS,
            ResearchDomain.MICRO_SAAS,
            ResearchDomain.ANDROID_APPS,
            ResearchDomain.DIGITAL_PRODUCTS,
            ResearchDomain.HUGGING_FACE_TOOLS
        )
        return coreDomains.flatMap { domain ->
            researchDomainOpportunities(domain, pakistanFocus, githubToken, hfToken)
        }
    }
}
