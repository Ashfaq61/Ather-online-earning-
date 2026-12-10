import test from "node:test";
import assert from "node:assert/strict";
import {
  detectManualApprovalBarrier,
  getAgentRuntimeDiagnostics,
  isAgentDomainAllowed,
  validateAgentTask,
} from "../src/agentRuntime.ts";

test("agent runtime is disabled and execution remains unavailable by default", () => {
  const status = getAgentRuntimeDiagnostics({});
  assert.equal(status.status, "DISABLED");
  assert.equal(status.executionAvailable, false);
});

test("task contract requires explicit valid allow-listed domains", () => {
  assert.equal(validateAgentTask({ task: "Research public docs", allowedDomains: ["example.com"] }).valid, true);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: [] }).valid, false);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: ["127.0.0.1"] }).valid, false);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: ["printer.local"] }).valid, false);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: ["service.internal"] }).valid, false);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: ["dev.localhost"] }).valid, false);
  assert.equal(validateAgentTask({ task: "Research", allowedDomains: ["*.example.com"] }).valid, false);
  assert.equal(validateAgentTask({ task: "x".repeat(2001), allowedDomains: ["example.com"] }).valid, false);
});

test("domain policy allows exact/subdomains and blocks private targets", () => {
  assert.equal(isAgentDomainAllowed("https://docs.example.com/guide", ["example.com"]), true);
  assert.equal(isAgentDomainAllowed("https://evil-example.com", ["example.com"]), false);
  assert.equal(isAgentDomainAllowed("http://127.0.0.1", ["example.com"]), false);
  assert.equal(isAgentDomainAllowed("file:///etc/passwd", ["example.com"]), false);
  assert.equal(isAgentDomainAllowed("http://192.168.1.10", ["example.com"]), false);
  assert.equal(isAgentDomainAllowed("http://printer.local", ["local"]), false);
  assert.equal(isAgentDomainAllowed("http://metadata.google.internal", ["internal"]), false);
  assert.equal(isAgentDomainAllowed("http://dev.localhost", ["localhost"]), false);
  assert.equal(isAgentDomainAllowed("https://docs.example.com./guide", ["example.com"]), true);
  assert.equal(isAgentDomainAllowed("https://example.com.evil.test", ["example.com"]), false);
  assert.equal(isAgentDomainAllowed("https://sub.example.com", ["*.example.com"]), false);
});

test("sensitive browser steps stop for manual user action", () => {
  assert.match(detectManualApprovalBarrier("Please sign in to continue") || "", /user/i);
  assert.match(detectManualApprovalBarrier("Enter your one-time code") || "", /OTP/i);
  assert.equal(detectManualApprovalBarrier("Read the public documentation"), null);
});

test("URL allow-list blocks IP literals, credential URLs, and nonstandard ports", () => {
  for (const url of [
    "http://10.0.0.8",
    "http://172.16.0.1",
    "http://[::1]",
    "http://[fd00::1]",
    "http://[fe80::1]",
    "https://user:pass@docs.example.com",
    "http://docs.example.com:8080",
  ]) {
    assert.equal(isAgentDomainAllowed(url, ["example.com"]), false, url);
  }
  assert.equal(isAgentDomainAllowed("https://docs.example.com:443/guide", ["example.com"]), true);
});
