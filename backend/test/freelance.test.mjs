import test from "node:test";
import assert from "node:assert/strict";
import { checkFreelanceAction, isMarketplaceId, marketplaceStatus } from "../src/freelance/MarketplaceWorkflow.ts";

test("marketplace registry contains only the three configured freelance platforms", () => {
  assert.equal(isMarketplaceId("upwork"), true);
  assert.equal(isMarketplaceId("fiverr"), true);
  assert.equal(isMarketplaceId("freelancer"), true);
  assert.equal(isMarketplaceId("unknown"), false);
});

test("runtime-disabled actions never claim execution", () => {
  const result = checkFreelanceAction({ marketplace: "upwork", action: "READ_CLIENT_MESSAGE", browserRuntimeEnabled: false });
  assert.equal(result.allowed, false);
  assert.equal(result.execution, "BLOCKED_RUNTIME");
});

test("financial and contractual actions require human approval", () => {
  for (const action of ["SUBMIT_PROPOSAL", "CHANGE_RATE", "ACCEPT_CONTRACT", "ACCEPT_MILESTONE", "DELIVER_FILES", "WITHDRAW_FUNDS"]) {
    const result = checkFreelanceAction({ marketplace: "fiverr", action, browserRuntimeEnabled: true });
    assert.equal(result.approvalRequired, true, action);
    assert.equal(result.allowed, false, action);
  }
});

test("status clearly reports disabled browser execution and safe boundaries", () => {
  const status = marketplaceStatus(false);
  assert.equal(status.executionEnabled, false);
  assert.ok(status.neverAutomated.some((item) => item.includes("CAPTCHA")));
});
