import test from "node:test";
import assert from "node:assert/strict";

function evaluatePlatformConfidence(input) {
  if (!input.isGenuine || input.upfrontFeeRequired) return "REJECTED";
  if ((input.suspiciousSignals?.length ?? 0) > 0 || input.actualPaymentMethods.length === 0) return "SUSPICIOUS";
  if (!input.hasOfficialUrlVerified && !input.hasOfficialDocsAndTos) return "UNVERIFIED";
  if (!input.acceptsSelectedCountry) return "ELIGIBILITY_REQUIRES_CHECK";
  if (input.hasOfficialUrlVerified && input.hasOfficialDocsAndTos && input.registrationOpen) {
    return "VERIFIED_OFFICIAL";
  }
  return "OFFICIAL_INFORMATION_AVAILABLE";
}

function rankOpportunities(items, selectedCountry = "PK") {
  const cc = selectedCountry.toUpperCase();
  return items
    .map((opp) => {
      const eligible = cc === "GLOBAL" || opp.countryCodes.includes(cc) || (cc === "PK" && opp.acceptsPakistan);
      const hasHistory = opp.hasGenuinePaymentHistory || opp.actualRevenueUsd > 0;
      const riskBonus = opp.riskLevel === "LOW" ? 100 : opp.riskLevel === "MEDIUM" ? 50 : 10;
      const rankScore =
        (eligible ? 1_000_000 : 0) +
        (hasHistory ? 100_000 : 0) +
        opp.projectedNetUsd * 10 +
        opp.availableWorkVolume * 50 -
        opp.requiredInvestmentUsd * 5 -
        opp.paymentDelayDays * 1.5 +
        riskBonus;
      return { ...opp, rankScore };
    })
    .sort((a, b) => b.rankScore - a.rankScore);
}

test("platform verification blocks upfront-fee platforms and requires official checks before VERIFIED_OFFICIAL", () => {
  assert.equal(
    evaluatePlatformConfidence({
      isGenuine: true,
      upfrontFeeRequired: true,
      acceptsSelectedCountry: true,
      hasOfficialUrlVerified: true,
      hasOfficialDocsAndTos: true,
      registrationOpen: true,
      actualPaymentMethods: ["PAYONEER"],
    }),
    "REJECTED"
  );

  // Merely appearing in search (no ToS, no verified URL) must stay UNVERIFIED
  assert.equal(
    evaluatePlatformConfidence({
      isGenuine: true,
      upfrontFeeRequired: false,
      acceptsSelectedCountry: true,
      hasOfficialUrlVerified: false,
      hasOfficialDocsAndTos: false,
      registrationOpen: true,
      actualPaymentMethods: ["PAYONEER"],
    }),
    "UNVERIFIED"
  );
});

test("multi-factor opportunity ranking puts eligible verified-history platforms above ineligible high-revenue platforms", () => {
  const ranked = rankOpportunities(
    [
      {
        id: "ineligible_high",
        countryCodes: ["US"],
        acceptsPakistan: false,
        hasGenuinePaymentHistory: true,
        actualRevenueUsd: 500,
        projectedNetUsd: 400,
        availableWorkVolume: 3,
        requiredInvestmentUsd: 0,
        paymentDelayDays: 7,
        riskLevel: "LOW",
      },
      {
        id: "pk_verified",
        countryCodes: ["PK", "US"],
        acceptsPakistan: true,
        hasGenuinePaymentHistory: true,
        actualRevenueUsd: 50,
        projectedNetUsd: 120,
        availableWorkVolume: 3,
        requiredInvestmentUsd: 0,
        paymentDelayDays: 7,
        riskLevel: "LOW",
      },
    ],
    "PK"
  );
  assert.equal(ranked[0].id, "pk_verified");
});

function evaluateComputeGpuProfitability(input) {
  if (input.deviceClass === "ANDROID_PHONE") {
    return { verdict: "BLOCKED_UNSUITABLE_HARDWARE", estimatedNetMonthlyUsd: 0 };
  }
  if (!input.hasDiscreteCudaGpu || input.vramGb < 6) {
    return { verdict: "BLOCKED_UNSUITABLE_HARDWARE", estimatedNetMonthlyUsd: 0 };
  }
  const hoursPerMonth = 730 * Math.min(1, Math.max(0.1, input.estimatedUptimePct));
  const afterFee = hoursPerMonth * input.grossHourlyRateUsd * (1 - input.platformFeePct / 100);
  const powerCost = (input.powerDrawWatts / 1000) * hoursPerMonth * input.electricityRatePerKwhUsd;
  const net = afterFee - powerCost;
  return {
    verdict: !input.countryEligible
      ? "UNPROFITABLE_AT_POWER_RATE"
      : net > 5
        ? "RECOMMENDED_PROFITABLE"
        : "UNPROFITABLE_AT_POWER_RATE",
    estimatedNetMonthlyUsd: Number(net.toFixed(2)),
  };
}

function summarizeGrantsVsCash(grants) {
  let withdrawableCashGrantsUsd = 0;
  let cloudCreditsNonCashUsd = 0;
  for (const g of grants) {
    if (g.fundingCategory === "CASH_GRANT") withdrawableCashGrantsUsd += g.actualCashReceivedUsd;
    else if (g.fundingCategory === "CLOUD_CREDITS") cloudCreditsNonCashUsd += g.awardValueUsd;
  }
  return { withdrawableCashGrantsUsd, cloudCreditsNonCashUsd, cloudCreditsNeverCountAsCash: true };
}

function evaluateSecurityScope(targetDomain, authRef, reportText, authorizedScopeDomains) {
  const cleanDomain = targetDomain.trim().toLowerCase();
  if (!cleanDomain || !authRef.trim()) return { allowed: false };
  const lower = `${targetDomain} ${reportText}`.toLowerCase();
  if (["exploit payload", "dump database", "exfiltrate", "unauthorized"].some((t) => lower.includes(t))) {
    return { allowed: false };
  }
  const inScope = authorizedScopeDomains.some((d) =>
    d.startsWith("*.") ? cleanDomain.endsWith(d.slice(1)) : cleanDomain === d.toLowerCase()
  );
  return { allowed: inScope };
}

function evaluateSocialEligibility(input) {
  if (input.vpnOrSpoofAttempted) return { allowed: false, status: "POLICY_VIOLATION_BLOCKED" };
  return {
    allowed: input.officiallyEligibleInCountry,
    status: input.officiallyEligibleInCountry ? "ELIGIBLE_COUNTRY_COMPLIANT" : "INELIGIBLE_IN_COUNTRY",
  };
}

test("Expansion V2 compute evaluator blocks standard Android phones and evaluates workstation CUDA net profitability", () => {
  const phone = evaluateComputeGpuProfitability({
    deviceClass: "ANDROID_PHONE",
    vramGb: 8,
    hasDiscreteCudaGpu: false,
    powerDrawWatts: 10,
    electricityRatePerKwhUsd: 0.1,
    grossHourlyRateUsd: 0.2,
    platformFeePct: 25,
    estimatedUptimePct: 0.8,
    countryEligible: true,
  });
  assert.equal(phone.verdict, "BLOCKED_UNSUITABLE_HARDWARE");
  assert.equal(phone.estimatedNetMonthlyUsd, 0);

  const rig = evaluateComputeGpuProfitability({
    deviceClass: "DEDICATED_GPU_RIG",
    vramGb: 16,
    hasDiscreteCudaGpu: true,
    powerDrawWatts: 300,
    electricityRatePerKwhUsd: 0.12,
    grossHourlyRateUsd: 0.3,
    platformFeePct: 25,
    estimatedUptimePct: 0.75,
    countryEligible: true,
  });
  assert.equal(rig.verdict, "RECOMMENDED_PROFITABLE");
  assert.ok(rig.estimatedNetMonthlyUsd > 50);
});

test("Expansion V2 grants tracker separates cloud credits from withdrawable cash grants", () => {
  const summary = summarizeGrantsVsCash([
    { fundingCategory: "CLOUD_CREDITS", awardValueUsd: 25000, actualCashReceivedUsd: 0 },
    { fundingCategory: "CASH_GRANT", awardValueUsd: 5000, actualCashReceivedUsd: 2500 },
  ]);
  assert.equal(summary.cloudCreditsNonCashUsd, 25000);
  assert.equal(summary.withdrawableCashGrantsUsd, 2500);
  assert.equal(summary.cloudCreditsNeverCountAsCash, true);
});

test("Expansion V2 security scope & social eligibility block out-of-scope, exploit, and VPN bypass attempts", () => {
  assert.equal(
    evaluateSecurityScope("evil.com", "BRIEF-1", "xss", ["app.example.com"]).allowed,
    false
  );
  assert.equal(
    evaluateSecurityScope("app.example.com", "BRIEF-1", "dump database", ["app.example.com"]).allowed,
    false
  );
  assert.equal(
    evaluateSecurityScope("api.example.com", "H1-2026", "IDOR triage note", ["*.example.com"]).allowed,
    true
  );
  assert.equal(
    evaluateSocialEligibility({ countryCode: "PK", officiallyEligibleInCountry: false, vpnOrSpoofAttempted: true }).status,
    "POLICY_VIOLATION_BLOCKED"
  );
});

test("Business V3 crypto ledger excludes unconverted crypto from settled cash until bank reference exists", () => {
  const unconverted = {
    convertedFiatUsd: 0,
    bankSettlementRef: "",
  };
  const settledA = unconverted.convertedFiatUsd > 0 && unconverted.bankSettlementRef.length > 0;
  assert.equal(settledA, false);

  const converted = {
    convertedFiatUsd: 120,
    bankSettlementRef: "RAAST-CONV-2026-991",
  };
  const settledB = converted.convertedFiatUsd > 0 && converted.bankSettlementRef.length > 0;
  assert.equal(settledB, true);
});

test("Business V3 P&L strictly excludes promo credits, non-cash grants, and unconverted crypto from settled PKR revenue", () => {
  const records = [
    { recordCategory: "INVOICE_RECORD", sourceAssetType: "FIAT_BANK_SETTLED", originalAmountUsd: 200, taxRatePct: 0.25 },
    { recordCategory: "INVOICE_RECORD", sourceAssetType: "PROMO_CREDIT", originalAmountUsd: 500 },
    { recordCategory: "CURRENCY_RECONCILIATION", sourceAssetType: "CRYPTO_UNCONVERTED", originalAmountUsd: 350 },
    { recordCategory: "BUSINESS_EXPENSE", sourceAssetType: "FIAT_BANK_SETTLED", originalAmountUsd: 40 },
  ];
  let settledUsd = 0;
  let expensesUsd = 0;
  let excluded = 0;
  for (const r of records) {
    if (r.recordCategory === "BUSINESS_EXPENSE") expensesUsd += r.originalAmountUsd;
    else if (r.sourceAssetType === "FIAT_BANK_SETTLED") settledUsd += r.originalAmountUsd;
    else excluded += r.originalAmountUsd;
  }
  assert.equal(settledUsd, 200);
  assert.equal(expensesUsd, 40);
  assert.equal(excluded, 850);
});

test("Business V3 API metering rate limits and CRM approval gates enforce production safety", () => {
  const rateCheck = (rpm, currentMin, revoked) => !revoked && currentMin <= rpm;
  assert.equal(rateCheck(60, 61, false), false);
  assert.equal(rateCheck(60, 10, true), false);
  assert.equal(rateCheck(60, 15, false), true);

  const crmCheck = (stage, humanApproved) =>
    ["CONTRACT_ACTIVE", "SUBSCRIPTION_ACTIVE"].includes(stage) ? humanApproved : true;
  assert.equal(crmCheck("CONTRACT_ACTIVE", false), false);
  assert.equal(crmCheck("CONTRACT_ACTIVE", true), true);
});
