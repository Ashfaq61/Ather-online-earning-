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
