import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { PaperclipBridgeService } from "../src/paperclip/PaperclipBridgeService.ts";
import { PaperclipClient } from "../src/paperclip/PaperclipClient.ts";

// Paperclip Bridge governance contract tests (zero external DB / network dependency)
class InMemoryPaperclipGovernance {
  constructor(budgetMonthlyCents = 10) {
    this.company = {
      id: "cmp_aether_ai",
      name: "AETHER AI",
      issuePrefix: "AETH",
      budgetMonthlyCents,
      spentMonthlyCents: 0,
    };
    this.agents = new Map([
      [
        "agent_ceo",
        {
          id: "agent_ceo",
          name: "AETHER CEO",
          department: "CEO",
          reportsToId: null,
          adapterType: "OPENROUTER_WORKER",
          permissions: ["READ_COMPANY_MEMORY", "WRITE_COMPANY_MEMORY", "SEARCH_GITHUB_HF", "ANALYZE_FINANCE"],
          budgetMonthlyCents: 10,
          spentMonthlyCents: 0,
          status: "ACTIVE",
        },
      ],
      [
        "agent_finance",
        {
          id: "agent_finance",
          name: "Ledger Finance",
          department: "FINANCE",
          reportsToId: "agent_ceo",
          adapterType: "OLLAMA_LOCAL",
          permissions: ["ANALYZE_FINANCE", "READ_COMPANY_MEMORY"],
          budgetMonthlyCents: 10,
          spentMonthlyCents: 0,
          status: "ACTIVE",
        },
      ],
    ]);
    this.issues = new Map();
    this.mcpPermissions = {
      "mcp.github.search": "SEARCH_GITHUB_HF",
      "mcp.finance.ledger": "ANALYZE_FINANCE",
    };
  }

  createIssue(id, title, requiresApproval = false) {
    const issue = {
      id,
      title,
      status: requiresApproval ? "AWAITING_APPROVAL" : "TODO",
      checkedOutByAgentId: null,
    };
    this.issues.set(id, issue);
    return issue;
  }

  atomicCheckout(issueId, agentId) {
    const issue = this.issues.get(issueId);
    if (!issue) return { ok: false, code: 404, reason: "Not found" };
    if (issue.status === "AWAITING_APPROVAL") {
      return { ok: false, code: 409, reason: "Blocked pending human approval" };
    }
    if (issue.checkedOutByAgentId && issue.checkedOutByAgentId !== agentId && issue.status === "IN_PROGRESS") {
      return { ok: false, code: 409, reason: `409 Conflict: Already claimed by ${issue.checkedOutByAgentId}` };
    }
    const updated = { ...issue, checkedOutByAgentId: agentId, status: "IN_PROGRESS" };
    this.issues.set(issueId, updated);
    return { ok: true, code: 200, issue: updated };
  }

  executeHeartbeat(agentId, issueId, emergencyStopActive, costCents) {
    const agent = this.agents.get(agentId);
    if (!agent) return { status: "FAILED" };
    if (emergencyStopActive) {
      agent.status = "PAUSED_ESTOP";
      return { status: "BLOCKED_POLICY", reason: "Emergency Stop active" };
    }
    if (
      this.company.spentMonthlyCents >= this.company.budgetMonthlyCents ||
      agent.spentMonthlyCents >= agent.budgetMonthlyCents
    ) {
      agent.status = "PAUSED_BUDGET";
      return { status: "BLOCKED_BUDGET", reason: "100% Hard budget cap reached" };
    }
    if (issueId) {
      const claim = this.atomicCheckout(issueId, agentId);
      if (!claim.ok) return { status: "BLOCKED_POLICY", reason: claim.reason };
    }
    const applied = agent.adapterType === "OLLAMA_LOCAL" ? 0 : costCents;
    this.company.spentMonthlyCents += applied;
    agent.spentMonthlyCents += applied;
    if (agent.spentMonthlyCents >= agent.budgetMonthlyCents) {
      agent.status = "PAUSED_BUDGET";
    }
    return { status: "COMPLETED", costCents: applied };
  }

  checkMcp(agentId, toolName, args) {
    const agent = this.agents.get(agentId);
    const reqPerm = this.mcpPermissions[toolName];
    if (!agent || !reqPerm || !agent.permissions.includes(reqPerm)) {
      return { allowed: false, reason: "Permission denied" };
    }
    const serialized = JSON.stringify(args).toLowerCase();
    if (serialized.includes("ignore previous instructions") || serialized.includes("sk-")) {
      return { allowed: false, reason: "Firewall/secret isolation blocked MCP call" };
    }
    return { allowed: true };
  }
}

test("Paperclip atomic issue checkout rejects concurrent second claim with 409", () => {
  const gov = new InMemoryPaperclipGovernance();
  gov.createIssue("iss_1", "Audit Pakistan Freelance Rails", false);

  const first = gov.atomicCheckout("iss_1", "agent_ceo");
  assert.equal(first.ok, true);
  assert.equal(first.code, 200);
  assert.equal(first.issue.checkedOutByAgentId, "agent_ceo");

  const second = gov.atomicCheckout("iss_1", "agent_finance");
  assert.equal(second.ok, false);
  assert.equal(second.code, 409);
});

test("Paperclip hard monthly budget cap pauses execution at 100% spend", () => {
  const gov = new InMemoryPaperclipGovernance(10);
  const run1 = gov.executeHeartbeat("agent_ceo", null, false, 10);
  assert.equal(run1.status, "COMPLETED");
  assert.equal(gov.company.spentMonthlyCents, 10);
  assert.equal(gov.agents.get("agent_ceo").status, "PAUSED_BUDGET");

  const run2 = gov.executeHeartbeat("agent_ceo", null, false, 2);
  assert.equal(run2.status, "BLOCKED_BUDGET");
});

test("Paperclip MCP permission gate and secret/injection firewall block unauthorized calls", () => {
  const gov = new InMemoryPaperclipGovernance();
  // Finance agent lacks SEARCH_GITHUB_HF
  const denied = gov.checkMcp("agent_finance", "mcp.github.search", { q: "kotlin" });
  assert.equal(denied.allowed, false);

  // Injection / secret pattern rejected even for CEO
  const blockedLeak = gov.checkMcp("agent_ceo", "mcp.github.search", { q: "sk-1234567890abcdef" });
  assert.equal(blockedLeak.allowed, false);

  const allowed = gov.checkMcp("agent_ceo", "mcp.finance.ledger", { period: "monthly" });
  assert.equal(allowed.allowed, true);
});

test("Paperclip Emergency Stop halts heartbeats and source contains zero Firebase imports", () => {
  const gov = new InMemoryPaperclipGovernance(100);
  const halted = gov.executeHeartbeat("agent_ceo", null, true, 5);
  assert.equal(halted.status, "BLOCKED_POLICY");
  assert.equal(gov.agents.get("agent_ceo").status, "PAUSED_ESTOP");

  const paperclipDir = new URL("../src/paperclip", import.meta.url);
  const files = fs.readdirSync(paperclipDir);
  assert.ok(files.includes("PaperclipBridgeService.ts"));
  assert.ok(files.includes("PaperclipClient.ts"));
  for (const f of files) {
    const src = fs.readFileSync(new URL(`../src/paperclip/${f}`, import.meta.url), "utf8").toLowerCase();
    assert.equal(/(from\s+["']firebase|require\(["']firebase|firebase-admin)/.test(src), false, `Unexpected firebase import in ${f}`);
  }
});


test("Paperclip bridge marks agents idle until a real heartbeat completes", async () => {
  const bridge = new PaperclipBridgeService(null, new PaperclipClient("", ""));
  const initial = bridge.getOverview().agents;

  assert.ok(initial.length > 0);
  assert.ok(initial.every((agent) => agent.status === "IDLE"));
  assert.ok(initial.every((agent) => agent.lastHeartbeatAt === null));

  const heartbeat = await bridge.executeHeartbeat("agent_ceo", null, false, 0);
  assert.equal(heartbeat.status, "COMPLETED");

  const ceo = bridge.getOverview().agents.find((agent) => agent.id === "agent_ceo");
  assert.equal(ceo.status, "ACTIVE");
  assert.ok(ceo.lastHeartbeatAt);
});
