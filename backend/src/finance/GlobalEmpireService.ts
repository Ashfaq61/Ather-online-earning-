import { Pool } from "pg";
import crypto from "node:crypto";

export type PlatformConfidenceLevel =
  | "VERIFIED_OFFICIAL"
  | "OFFICIAL_INFORMATION_AVAILABLE"
  | "ELIGIBILITY_REQUIRES_CHECK"
  | "UNVERIFIED"
  | "SUSPICIOUS"
  | "REJECTED";

export interface GlobalCategoryDef {
  id: string;
  groupCode: string;
  displayName: string;
  subcategories: string[];
  primaryAgentRoleId: string;
  isLegacyCanonical: boolean;
}

export interface OpportunityRankInput {
  id: string;
  platformName: string;
  countryCodes: string[];
  acceptsPakistan: boolean;
  hasGenuinePaymentHistory: boolean;
  expectedRevenueUsd: number;
  actualRevenueUsd: number;
  platformFeePercent: number;
  operatingExpenseUsd: number;
  apiCostUsd: number;
  taxPercent: number;
  availableWorkVolume: number;
  requiredInvestmentUsd: number;
  paymentDelayDays: number;
  riskLevel: "LOW" | "MEDIUM" | "HIGH";
}

export class GlobalEmpireService {
  constructor(private readonly pool: Pool | null) {}

  getConfiguredCategories(): GlobalCategoryDef[] {
    return [
      { id: "cat_a_ai_annotation", groupCode: "A_AI_ANNOTATION", displayName: "A. AI Data Annotation", subcategories: ["Urdu annotation", "English annotation", "Image labeling", "Video labeling", "Audio transcription", "AI response ranking", "AI model evaluation", "STEM annotation", "Translation", "Red-teaming within authorized guidelines"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_b_freelancing", groupCode: "B_FREELANCING", displayName: "B. Freelancing", subcategories: ["Fiverr", "Upwork", "Programming", "Graphic design", "Video editing", "Website development", "Research", "Content writing", "Virtual assistance"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_c_app_testing", groupCode: "C_APP_TESTING", displayName: "C. App & Website Testing", subcategories: ["uTest", "Authorized usability testing", "Bug reporting", "Browser testing", "Android app testing", "QA testing"], primaryAgentRoleId: "mm_agent_reviews", isLegacyCanonical: false },
      { id: "cat_d_microtasks", groupCode: "D_MICROTASKS", displayName: "D. Microtasks", subcategories: ["DarePK", "Research surveys", "Authorized data collection", "Small business projects", "Image and audio tasks"], primaryAgentRoleId: "mm_agent_microtasks", isLegacyCanonical: false },
      { id: "cat_e_affiliate", groupCode: "E_AFFILIATE", displayName: "E. Affiliate Marketing", subcategories: ["Amazon Associates", "Impact", "PartnerStack", "CJ Affiliate", "Awin", "Verified partner programs"], primaryAgentRoleId: "mm_agent_affiliate", isLegacyCanonical: false },
      { id: "cat_f_digital_products", groupCode: "F_DIGITAL_PRODUCTS", displayName: "F. Digital Products", subcategories: ["Gumroad", "Etsy", "Payhip", "Digital templates", "Ebooks", "Online courses", "Graphics", "AI prompts", "Software downloads"], primaryAgentRoleId: "mm_agent_digital_products", isLegacyCanonical: false },
      { id: "cat_g_content", groupCode: "G_CONTENT", displayName: "G. Content Monetization", subcategories: ["YouTube", "Shorts", "Original educational videos", "Sponsorships", "UGC", "Creator memberships"], primaryAgentRoleId: "mm_agent_content", isLegacyCanonical: false },
      { id: "cat_h_ai_software", groupCode: "H_AI_SOFTWARE", displayName: "H. AI Software Business", subcategories: ["Micro-SaaS", "AI chatbot development", "Automation tools", "Subscription software", "API services", "AI agents for businesses"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_i_ecommerce", groupCode: "I_ECOMMERCE", displayName: "I. E-Commerce", subcategories: ["Daraz", "Authorized international marketplaces", "Digital downloads", "Print-on-demand", "Physical products", "Local online stores"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_j_education", groupCode: "J_EDUCATION", displayName: "J. Education", subcategories: ["Online tutoring", "Language teaching", "Technical training", "Course creation"], primaryAgentRoleId: "mm_agent_content", isLegacyCanonical: false },
      { id: "cat_k_additional", groupCode: "K_ADDITIONAL", displayName: "K. Additional Revenue Models", subcategories: ["Stock media licensing", "Newsletter subscriptions", "Website advertising", "B2B research", "Business automation consulting", "Video production services", "Digital agency services"], primaryAgentRoleId: "mm_agent_profit_intelligence", isLegacyCanonical: false },
      { id: "cat_l_physical_ai", groupCode: "L_PHYSICAL_AI", displayName: "L. Physical AI Data Collection", subcategories: ["First-person robotics video", "Household task recording", "Shop/retail recording", "Workshop/mechanical", "Agriculture data", "Urdu & Punjabi transcription", "NexOrbit"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_m_cybersecurity", groupCode: "M_CYBERSECURITY", displayName: "M. Cybersecurity Revenue", subcategories: ["HackerOne", "Bugcrowd", "Immunefi", "Authorized VDPs", "Paid security audits"], primaryAgentRoleId: "mm_agent_scam_defense", isLegacyCanonical: false },
      { id: "cat_n_agent_marketplace", groupCode: "N_AGENT_MARKETPLACE", displayName: "N. AI Agent Marketplace", subcategories: ["Research services", "Document processing", "Software development", "Data analysis", "Business automation", "Customer support automation", "API services"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_o_compute_gpu", groupCode: "O_COMPUTE_GPU", displayName: "O. Compute & GPU Rental", subcategories: ["Vast.ai", "Salad", "Workstation GPU economics", "Hardware eligibility"], primaryAgentRoleId: "mm_agent_profit_intelligence", isLegacyCanonical: false },
      { id: "cat_p_game_testing", groupCode: "P_GAME_TESTING", displayName: "P. Game Testing", subcategories: ["PlaytestCloud", "GameTester", "Android playtesting", "PC playtesting"], primaryAgentRoleId: "mm_agent_reviews", isLegacyCanonical: false },
      { id: "cat_q_oss_bounties", groupCode: "Q_OSS_BOUNTIES", displayName: "Q. Open-Source Bounties", subcategories: ["GitHub issue bounties", "BountyHub", "Algora OSS", "OSS Fund", "make.fun"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_r_grants_credits", groupCode: "R_GRANTS_CREDITS", displayName: "R. Grants & Startup Credits", subcategories: ["Google for Startups", "Microsoft for Startups", "AI/OSS grants", "Accelerators"], primaryAgentRoleId: "mm_agent_finance_settlement", isLegacyCanonical: false },
      { id: "cat_s_social_intel", groupCode: "S_SOCIAL_INTEL", displayName: "S. Social Media Revenue Intel", subcategories: ["YouTube Partner Program", "Facebook Stars", "Snapchat Creator", "TikTok Creator Rewards", "Instagram Subscriptions"], primaryAgentRoleId: "mm_agent_content", isLegacyCanonical: false },
      { id: "cat_t_v3_agent_marketplace", groupCode: "T_V3_AGENT_MARKETPLACE", displayName: "T. AI Agent Marketplaces", subcategories: ["Atto Marketplace", "Execution Market", "TaskMarket", "Algora", "Superteam Earn"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_u_api_factory", groupCode: "U_API_FACTORY", displayName: "U. API Business Factory", subcategories: ["Urdu translation", "STT", "TTS", "Image processing", "Document extraction", "AI research", "Business automation", "Dev productivity"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_v_software_factory", groupCode: "V_SOFTWARE_FACTORY", displayName: "V. Software Product Factory", subcategories: ["Chrome extensions", "Android utilities", "WordPress plugins", "SaaS apps"], primaryAgentRoleId: "mm_agent_ai_services", isLegacyCanonical: false },
      { id: "cat_w_local_agency", groupCode: "W_LOCAL_AGENCY", displayName: "W. Local & Intl Agency", subcategories: ["Websites", "E-Commerce", "WhatsApp Business", "CRM", "Inventory software"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_x_media_licensing", groupCode: "X_MEDIA_LICENSING", displayName: "X. Data & Media Licensing", subcategories: ["Urdu audio", "Licensed photos", "Video footage", "Educational datasets"], primaryAgentRoleId: "mm_agent_digital_products", isLegacyCanonical: false },
      { id: "cat_y_multilingual_support", groupCode: "Y_MULTILINGUAL_SUPPORT", displayName: "Y. Multilingual Support", subcategories: ["Urdu", "English", "Roman Urdu", "Chat", "Tickets"], primaryAgentRoleId: "mm_agent_compliance", isLegacyCanonical: false },
      { id: "cat_z_sales_crm", groupCode: "Z_SALES_CRM", displayName: "Z. Business Sales & CRM", subcategories: ["Leads", "Quotes", "Approval-gated contracts", "Invoices", "Subscriptions"], primaryAgentRoleId: "mm_agent_freelance", isLegacyCanonical: false },
      { id: "cat_aa_finance_legal", groupCode: "AA_FINANCE_LEGAL", displayName: "AA. Financial & Legal", subcategories: ["Country tax records", "P&L", "Export docs", "Compliance"], primaryAgentRoleId: "mm_agent_treasury", isLegacyCanonical: false },
      { id: "cat_ab_opportunity_hunter", groupCode: "AB_OPPORTUNITY_HUNTER", displayName: "AB. Opportunity Hunter", subcategories: ["Official sites", "GitHub", "Hugging Face", "Marketplaces"], primaryAgentRoleId: "mm_agent_scout", isLegacyCanonical: false },
    ];
  }

  evaluatePlatformConfidence(input: {
    isGenuine: boolean;
    upfrontFeeRequired: boolean;
    acceptsSelectedCountry: boolean;
    hasOfficialUrlVerified: boolean;
    hasOfficialDocsAndTos: boolean;
    registrationOpen: boolean;
    actualPaymentMethods: string[];
    suspiciousSignals?: string[];
  }): PlatformConfidenceLevel {
    if (!input.isGenuine || input.upfrontFeeRequired) return "REJECTED";
    if ((input.suspiciousSignals?.length ?? 0) > 0 || input.actualPaymentMethods.length === 0) return "SUSPICIOUS";
    if (!input.hasOfficialUrlVerified && !input.hasOfficialDocsAndTos) return "UNVERIFIED";
    if (!input.acceptsSelectedCountry) return "ELIGIBILITY_REQUIRES_CHECK";
    if (input.hasOfficialUrlVerified && input.hasOfficialDocsAndTos && input.registrationOpen) {
      return "VERIFIED_OFFICIAL";
    }
    return "OFFICIAL_INFORMATION_AVAILABLE";
  }

  rankOpportunities(items: OpportunityRankInput[], selectedCountry = "PK") {
    const cc = selectedCountry.toUpperCase();
    return items
      .map((opp) => {
        const fee = opp.expectedRevenueUsd * (opp.platformFeePercent / 100);
        const taxable = Math.max(0, opp.expectedRevenueUsd - fee - opp.operatingExpenseUsd - opp.apiCostUsd);
        const tax = taxable * (opp.taxPercent / 100);
        const projectedNetUsd = Math.max(0, taxable - tax);
        const eligible = cc === "GLOBAL" || opp.countryCodes.includes(cc) || opp.countryCodes.includes("GLOBAL") || (cc === "PK" && opp.acceptsPakistan);
        const hasHistory = opp.hasGenuinePaymentHistory || opp.actualRevenueUsd > 0;
        const riskBonus = opp.riskLevel === "LOW" ? 100 : opp.riskLevel === "MEDIUM" ? 50 : 10;

        const rankScore =
          (eligible ? 1_000_000 : 0) +
          (hasHistory ? 100_000 : 0) +
          Math.min(5000, projectedNetUsd) * 10 +
          Math.min(3, Math.max(1, opp.availableWorkVolume)) * 50 -
          opp.requiredInvestmentUsd * 5 -
          opp.paymentDelayDays * 1.5 +
          riskBonus;

        return {
          ...opp,
          eligibleForSelectedCountry: eligible,
          projectedNetUsd: Number(projectedNetUsd.toFixed(2)),
          rankScore: Number(rankScore.toFixed(2)),
          disclaimer: "Estimate only — no guaranteed income.",
        };
      })
      .sort((a, b) => b.rankScore - a.rankScore);
  }

  validateContentPolicy(text: string): { allowed: boolean; reason?: string } {
    const lower = text.toLowerCase();
    const blocked = ["fake view", "buy subscriber", "watch time bot", "click bot", "auto view"];
    if (blocked.some((b) => lower.includes(b))) {
      return { allowed: false, reason: "Prohibited fake engagement / view manipulation detected." };
    }
    return { allowed: true };
  }

  evaluatePhysicalAiCompliance(consentSigned: boolean, piiRedacted: boolean) {
    if (!consentSigned) {
      return { allowed: false, reason: "Explicit participant consent is mandatory before submitting Physical AI footage." };
    }
    if (!piiRedacted) {
      return { allowed: false, reason: "Personal information (faces, IDs, license plates) must be redacted before submission." };
    }
    return { allowed: true, reason: "Consent verified and PII redaction passed." };
  }

  evaluateSecurityScope(
    targetDomain: string,
    authRef: string,
    reportText: string,
    authorizedScopeDomains: string[]
  ) {
    const cleanDomain = targetDomain.trim().toLowerCase();
    const cleanRef = authRef.trim();
    if (!cleanDomain || !cleanRef) {
      return { allowed: false, reason: "Authorized target domain and explicit authorization reference are required." };
    }
    const lowerText = `${targetDomain} ${reportText}`.toLowerCase();
    const prohibited = ["exploit payload", "dump database", "exfiltrate", "unauthorized", "ransomware", "ddos", "brute force"];
    if (prohibited.some((term) => lowerText.includes(term))) {
      return { allowed: false, reason: "Prohibited exploitation/exfiltration action blocked by Ethical Security policy." };
    }
    const inScope = authorizedScopeDomains.some((d) => {
      const rule = d.trim().toLowerCase();
      if (!rule) return false;
      if (rule.startsWith("*.")) {
        return cleanDomain.endsWith(rule.slice(1));
      }
      return cleanDomain === rule;
    });
    if (!inScope) {
      return { allowed: false, reason: `Domain '${targetDomain}' is outside authorized program scope.` };
    }
    return { allowed: true, reason: "In-scope authorized security report eligible for human CEO approval." };
  }

  evaluateComputeGpuProfitability(input: {
    nodeLabel: string;
    deviceClass: string;
    gpuModel: string;
    vramGb: number;
    hasDiscreteCudaGpu: boolean;
    powerDrawWatts: number;
    electricityRatePerKwhUsd: number;
    grossHourlyRateUsd: number;
    platformFeePct: number;
    estimatedUptimePct: number;
    countryEligible: boolean;
  }) {
    if (input.deviceClass === "ANDROID_PHONE") {
      return {
        nodeLabel: input.nodeLabel,
        verdict: "BLOCKED_UNSUITABLE_HARDWARE",
        estimatedNetMonthlyUsd: 0,
        reason: "Standard Android smartphones are strictly blocked for GPU/compute rental due to battery, thermal, and non-CUDA constraints.",
      };
    }
    if (!input.hasDiscreteCudaGpu || input.vramGb < 6) {
      return {
        nodeLabel: input.nodeLabel,
        verdict: "BLOCKED_UNSUITABLE_HARDWARE",
        estimatedNetMonthlyUsd: 0,
        reason: "Hardware lacks a discrete CUDA-capable GPU with >= 6GB VRAM.",
      };
    }
    const hoursPerMonth = 730 * Math.min(1, Math.max(0.1, input.estimatedUptimePct));
    const grossMonthly = hoursPerMonth * input.grossHourlyRateUsd;
    const afterFeeMonthly = grossMonthly * (1 - input.platformFeePct / 100);
    const electricityMonthly = (input.powerDrawWatts / 1000) * hoursPerMonth * input.electricityRatePerKwhUsd;
    const netMonthly = afterFeeMonthly - electricityMonthly;
    const verdict = !input.countryEligible
      ? "UNPROFITABLE_AT_POWER_RATE"
      : netMonthly > 5.0
        ? "RECOMMENDED_PROFITABLE"
        : "UNPROFITABLE_AT_POWER_RATE";

    return {
      nodeLabel: input.nodeLabel,
      verdict,
      grossMonthlyUsd: Number(grossMonthly.toFixed(2)),
      electricityMonthlyUsd: Number(electricityMonthly.toFixed(2)),
      estimatedNetMonthlyUsd: Number(netMonthly.toFixed(2)),
      reason: verdict === "RECOMMENDED_PROFITABLE"
        ? `Projected net $${netMonthly.toFixed(2)}/mo after electricity ($${electricityMonthly.toFixed(2)}) & ${input.platformFeePct}% fee.`
        : `Net monthly profitability ($${netMonthly.toFixed(2)}) too low or country ineligible.`,
    };
  }

  summarizeGrantsVsCash(
    grants: Array<{
      fundingCategory: "CASH_GRANT" | "CLOUD_CREDITS" | "NON_CASH_SUPPORT" | "EQUITY_BASED_FUNDING";
      awardValueUsd: number;
      actualCashReceivedUsd: number;
      countsAsWithdrawableCash?: boolean;
    }>
  ) {
    let withdrawableCashGrantsUsd = 0;
    let cloudCreditsNonCashUsd = 0;
    let nonCashSupportUsd = 0;
    let equityFundingUsd = 0;
    for (const g of grants) {
      if (g.fundingCategory === "CASH_GRANT") {
        withdrawableCashGrantsUsd += g.actualCashReceivedUsd;
      } else if (g.fundingCategory === "CLOUD_CREDITS") {
        cloudCreditsNonCashUsd += g.awardValueUsd;
      } else if (g.fundingCategory === "NON_CASH_SUPPORT") {
        nonCashSupportUsd += g.awardValueUsd;
      } else if (g.fundingCategory === "EQUITY_BASED_FUNDING") {
        equityFundingUsd += g.awardValueUsd;
      }
    }
    return {
      withdrawableCashGrantsUsd: Number(withdrawableCashGrantsUsd.toFixed(2)),
      cloudCreditsNonCashUsd: Number(cloudCreditsNonCashUsd.toFixed(2)),
      nonCashSupportUsd: Number(nonCashSupportUsd.toFixed(2)),
      equityFundingUsd: Number(equityFundingUsd.toFixed(2)),
      cloudCreditsNeverCountAsCash: true,
    };
  }

  evaluateSocialEligibility(input: {
    countryCode: string;
    platformName: string;
    officiallyEligibleInCountry: boolean;
    vpnOrSpoofAttempted: boolean;
  }) {
    if (input.vpnOrSpoofAttempted) {
      return {
        allowed: false,
        status: "POLICY_VIOLATION_BLOCKED",
        reason: "VPN country spoofing, fake locations, or artificial engagement are strictly prohibited.",
      };
    }
    return {
      allowed: input.officiallyEligibleInCountry,
      status: input.officiallyEligibleInCountry ? "ELIGIBLE_COUNTRY_COMPLIANT" : "INELIGIBLE_IN_COUNTRY",
      reason: input.officiallyEligibleInCountry
        ? `${input.platformName} officially supports ${input.countryCode.toUpperCase()} creators.`
        : `${input.platformName} does not officially support ${input.countryCode.toUpperCase()} monetization.`,
    };
  }

  async recordDailyOperationSweep(countryCode = "PK") {
    const runId = `daily_${crypto.randomUUID().slice(0, 8)}`;
    const dateLabel = new Date().toISOString().slice(0, 10);
    if (this.pool) {
      await this.pool.query(
        `INSERT INTO daily_operation_runs (id, run_date_label, opportunities_discovered, platforms_reverified, tasks_discovered, active_jobs_monitored, rejected_work_detected, earnings_reconciled_count, recommended_next_actions, status)
         VALUES ($1, $2, 0, 0, 0, 0, 0, 0, $3, 'COMPLETED')`,
        [runId, dateLabel, `Refresh rankings for ${countryCode} and review pending human approvals.`]
      );
    }
    return { id: runId, runDateLabel: dateLabel, countryCode, status: "COMPLETED" };
  }

  // --- BUSINESS EXPANSION V3 GOVERNANCE & P&L ---

  evaluateCryptoToCashSettlement(input: {
    assetSymbol: string;
    tokenAmount: number;
    convertedFiatUsd: number;
    bankSettlementRef: string;
    pkrRate?: number;
  }) {
    const rate = input.pkrRate ?? 278.5;
    const settled = input.convertedFiatUsd > 0 && input.bankSettlementRef.trim().length > 0;
    return {
      assetSymbol: input.assetSymbol.toUpperCase(),
      tokenAmount: input.tokenAmount,
      riskFlag: settled ? "CONVERTED_TO_FIAT_SETTLED" : "UNCONVERTED_VOLATILITY_HOLD",
      countsAsSettledCashIncome: settled,
      convertedSettledPkr: settled ? Number((input.convertedFiatUsd * rate).toFixed(2)) : 0,
    };
  }

  meterApiCustomerUsage(input: {
    rateLimitRpm: number;
    callsInCurrentMinute: number;
    callsUsed: number;
    perCallCostUsd: number;
    isRevoked: boolean;
  }) {
    if (input.isRevoked) {
      return { allowed: false, statusCode: 403, reason: "API key has been revoked." };
    }
    if (input.callsInCurrentMinute > input.rateLimitRpm) {
      return { allowed: false, statusCode: 429, reason: "Rate limit (RPM) exceeded." };
    }
    const meteredCostUsd = Number((Math.max(0, input.callsUsed) * input.perCallCostUsd).toFixed(4));
    return { allowed: true, statusCode: 200, meteredCostUsd };
  }

  evaluateMediaLicensingProvenance(input: {
    assetTitle: string;
    creatorOriginNote: string;
    copyrightClearVerified: boolean;
    containsNoUnauthorizedPii: boolean;
    consentSigned: boolean;
  }) {
    const text = `${input.assetTitle} ${input.creatorOriginNote}`.toLowerCase();
    const blockedTerms = ["cnic", "passport", "phone number", "home address", "pirated", "unauthorized"];
    const hasBlockedTerm = blockedTerms.some((t) => text.includes(t));
    if (hasBlockedTerm || !input.copyrightClearVerified || !input.containsNoUnauthorizedPii || !input.consentSigned) {
      return { allowed: false, status: "BLOCKED_COMPLIANCE", provenanceHash: "" };
    }
    const hash = crypto.createHash("sha256").update(`${input.assetTitle}:${input.creatorOriginNote}`).digest("hex");
    return { allowed: true, status: "AWAITING_APPROVAL", provenanceHash: hash };
  }

  evaluateCrmContractGate(targetStage: string, contractApprovedByHuman: boolean) {
    const binding = ["CONTRACT_ACTIVE", "INVOICED", "SUBSCRIPTION_ACTIVE", "WON_SETTLED"];
    if (binding.includes(targetStage.toUpperCase()) && !contractApprovedByHuman) {
      return { allowed: false, reason: "Human CEO contract approval required before binding commitment." };
    }
    return { allowed: true, reason: "CRM stage permitted." };
  }

  computeV3SettledPkrPnl(
    records: Array<{
      recordCategory: string;
      sourceAssetType: "FIAT_BANK_SETTLED" | "GRANT_NON_CASH" | "PROMO_CREDIT" | "CRYPTO_UNCONVERTED";
      originalAmountUsd: number;
      taxRatePct?: number;
      settledPkrRate?: number;
    }>
  ) {
    const rate = 278.5;
    let settledUsd = 0;
    let expensesUsd = 0;
    let excludedNonCashUsd = 0;
    let taxDueUsd = 0;

    for (const r of records) {
      const cat = r.recordCategory.toUpperCase();
      if (cat === "BUSINESS_EXPENSE" || cat === "REFUND_ACCOUNTING") {
        expensesUsd += r.originalAmountUsd;
      } else if (r.sourceAssetType === "FIAT_BANK_SETTLED") {
        settledUsd += r.originalAmountUsd;
        taxDueUsd += r.originalAmountUsd * ((r.taxRatePct ?? 0) / 100);
      } else {
        excludedNonCashUsd += r.originalAmountUsd;
      }
    }

    const netUsd = settledUsd - expensesUsd - taxDueUsd;
    return {
      settledUsd: Number(settledUsd.toFixed(2)),
      settledPkr: Number((settledUsd * rate).toFixed(2)),
      expensesUsd: Number(expensesUsd.toFixed(2)),
      taxDueUsd: Number(taxDueUsd.toFixed(2)),
      netProfitUsd: Number(netUsd.toFixed(2)),
      netProfitPkr: Number((netUsd * rate).toFixed(2)),
      excludedNonCashAndCryptoUsd: Number(excludedNonCashUsd.toFixed(2)),
    };
  }
}
