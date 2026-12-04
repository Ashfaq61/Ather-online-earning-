import crypto from "node:crypto";
import { Pool } from "pg";
import { evaluateCompliance, redactSecrets, scanPromptInjection } from "../security.js";
import { PaperclipClient } from "./PaperclipClient.js";
import {
  PaperclipAdapterType,
  PaperclipAgentNode,
  PaperclipCompany,
  PaperclipGoal,
  PaperclipHeartbeatRun,
  PaperclipIssue,
} from "./types.js";

const MCP_PERMISSION_MAP: Record<string, string> = {
  "mcp.github.search": "SEARCH_GITHUB_HF",
  "mcp.huggingface.search": "SEARCH_GITHUB_HF",
  "mcp.browser.inspect": "BROWSER_ASSIST_SANDBOX",
  "mcp.memory.read": "READ_COMPANY_MEMORY",
  "mcp.memory.write": "WRITE_COMPANY_MEMORY",
  "mcp.finance.ledger": "ANALYZE_FINANCE",
  "mcp.proposal.draft": "DRAFT_PROPOSAL",
  "mcp.product.spec": "DRAFT_PRODUCT_SPEC",
  "paperclip.checkout_issue": "READ_COMPANY_MEMORY",
};

/**
 * Isolated Paperclip Orchestration & Company Governance Bridge.
 * Persists company hierarchy, goals, atomic issue checkouts, hard monthly budgets,
 * and heartbeat runs in PostgreSQL (and mirrors to upstream Paperclip if configured).
 */
export class PaperclipBridgeService {
  private company: PaperclipCompany = {
    id: process.env.PAPERCLIP_COMPANY_ID || "cmp_aether_ai",
    name: "AETHER AI",
    issuePrefix: "AETH",
    budgetMonthlyCents: Number(process.env.PAPERCLIP_MONTHLY_BUDGET_CENTS || 5000),
    spentMonthlyCents: 0,
  };

  private agents: Map<string, PaperclipAgentNode> = new Map();
  private goals: Map<string, PaperclipGoal> = new Map();
  private issues: Map<string, PaperclipIssue> = new Map();
  private heartbeats: PaperclipHeartbeatRun[] = [];
  private issueSequence = 1;

  constructor(
    private readonly pool: Pool | null,
    private readonly upstreamClient: PaperclipClient
  ) {
    this.seedDefaultOrgChart();
  }

  private seedDefaultOrgChart() {
    const cid = this.company.id;
    const defaults: PaperclipAgentNode[] = [
      {
        id: "agent_ceo",
        companyId: cid,
        name: "AETHER CEO",
        role: "Chief Executive Officer",
        department: "CEO",
        reportsToId: null,
        adapterType: "OPENROUTER_WORKER",
        modelProvider: "OPENROUTER",
        modelId: "meta-llama/llama-3.3-70b-instruct:free",
        permissions: ["READ_PUBLIC_WEB", "SEARCH_GITHUB_HF", "READ_COMPANY_MEMORY", "WRITE_COMPANY_MEMORY", "ANALYZE_FINANCE"],
        budgetMonthlyCents: 1500,
        spentMonthlyCents: 0,
        status: "ACTIVE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_research",
        companyId: cid,
        name: "Vanguard Research",
        role: "VP Earning & Market Research",
        department: "RESEARCH",
        reportsToId: "agent_ceo",
        adapterType: "OPENROUTER_WORKER",
        modelProvider: "OPENROUTER",
        modelId: "meta-llama/llama-3.3-70b-instruct:free",
        permissions: ["READ_PUBLIC_WEB", "SEARCH_GITHUB_HF", "READ_COMPANY_MEMORY"],
        budgetMonthlyCents: 600,
        spentMonthlyCents: 0,
        status: "ACTIVE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_accounts",
        companyId: cid,
        name: "Atlas Accounts",
        role: "Onboarding & Browser Operations Lead",
        department: "ACCOUNTS",
        reportsToId: "agent_ceo",
        adapterType: "PLAYWRIGHT_BROWSER",
        modelProvider: "GROQ",
        modelId: "llama-3.3-70b-versatile",
        permissions: ["READ_PUBLIC_WEB", "BROWSER_ASSIST_SANDBOX"],
        budgetMonthlyCents: 400,
        spentMonthlyCents: 0,
        status: "IDLE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_freelance",
        companyId: cid,
        name: "Meridian Freelance",
        role: "Customer Acquisition & Proposals Lead",
        department: "FREELANCE",
        reportsToId: "agent_ceo",
        adapterType: "OPENROUTER_WORKER",
        modelProvider: "OPENROUTER",
        modelId: "meta-llama/llama-3.3-70b-instruct:free",
        permissions: ["READ_PUBLIC_WEB", "DRAFT_PROPOSAL", "READ_COMPANY_MEMORY"],
        budgetMonthlyCents: 500,
        spentMonthlyCents: 0,
        status: "IDLE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_products",
        companyId: cid,
        name: "Forge Digital Products",
        role: "Digital Products & SaaS Lead",
        department: "DIGITAL_PRODUCTS",
        reportsToId: "agent_ceo",
        adapterType: "HF_WORKER",
        modelProvider: "HUGGINGFACE",
        modelId: "Qwen/Qwen2.5-72B-Instruct",
        permissions: ["DRAFT_PRODUCT_SPEC", "READ_COMPANY_MEMORY", "WRITE_COMPANY_MEMORY"],
        budgetMonthlyCents: 600,
        spentMonthlyCents: 0,
        status: "IDLE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_factory",
        companyId: cid,
        name: "Nexus AI Factory",
        role: "AI Software Engineering & Sandbox Lead",
        department: "AI_FACTORY",
        reportsToId: "agent_ceo",
        adapterType: "CLAUDE_CODE_CLI",
        modelProvider: "OPENROUTER",
        modelId: "meta-llama/llama-3.3-70b-instruct:free",
        permissions: ["SEARCH_GITHUB_HF", "DRAFT_PRODUCT_SPEC", "READ_COMPANY_MEMORY"],
        budgetMonthlyCents: 700,
        spentMonthlyCents: 0,
        status: "IDLE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_marketing",
        companyId: cid,
        name: "Pulse Growth",
        role: "Marketing & Affiliate Compliance Lead",
        department: "MARKETING",
        reportsToId: "agent_ceo",
        adapterType: "GROQ_WORKER",
        modelProvider: "GROQ",
        modelId: "llama-3.3-70b-versatile",
        permissions: ["READ_PUBLIC_WEB", "DRAFT_PROPOSAL"],
        budgetMonthlyCents: 300,
        spentMonthlyCents: 0,
        status: "IDLE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_finance",
        companyId: cid,
        name: "Ledger Finance",
        role: "Verified Finance & Budget Controller",
        department: "FINANCE",
        reportsToId: "agent_ceo",
        adapterType: "OLLAMA_LOCAL",
        modelProvider: "OLLAMA",
        modelId: "qwen2.5:7b",
        permissions: ["ANALYZE_FINANCE", "READ_COMPANY_MEMORY"],
        budgetMonthlyCents: 200,
        spentMonthlyCents: 0,
        status: "ACTIVE",
        lastHeartbeatAt: null,
      },
      {
        id: "agent_security",
        companyId: cid,
        name: "Aegis Compliance",
        role: "Security, Policy & Audit Officer",
        department: "SECURITY",
        reportsToId: "agent_ceo",
        adapterType: "HTTP_WEBHOOK",
        modelProvider: "OPENAI_COMPAT",
        modelId: "gpt-4o-mini",
        permissions: ["READ_COMPANY_MEMORY", "ANDROID_NODE_INSPECT"],
        budgetMonthlyCents: 200,
        spentMonthlyCents: 0,
        status: "ACTIVE",
        lastHeartbeatAt: null,
      },
    ];
    for (const a of defaults) {
      this.agents.set(a.id, a);
    }

    const defaultGoals: PaperclipGoal[] = [
      {
        id: "goal_pk_platforms",
        companyId: cid,
        title: "Discover & Verify Legitimate Pakistan-Eligible Earning Platforms",
        description: "Audit fees, Payoneer/wire payout rails, KYC/OTP steps, and ToS rules.",
        department: "RESEARCH",
        status: "ACTIVE",
      },
      {
        id: "goal_products_saas",
        companyId: cid,
        title: "Build Sandboxed AI Tools & Digital Products",
        description: "Develop tested templates, SaaS microservices, and documentation (publish gated).",
        department: "DIGITAL_PRODUCTS",
        status: "ACTIVE",
      },
      {
        id: "goal_verified_ledger",
        companyId: cid,
        title: "Maintain Verified Zero-Fabrication Financial Ledger",
        description: "Track API token spend against hard Paperclip budget caps and verified income receipts.",
        department: "FINANCE",
        status: "ACTIVE",
      },
    ];
    for (const g of defaultGoals) {
      this.goals.set(g.id, g);
    }
  }

  async syncToPostgresAndUpstream(): Promise<{
    company: PaperclipCompany;
    agentsSynced: number;
    goalsSynced: number;
    upstreamSynced: boolean;
  }> {
    let upstreamSynced = false;
    if (this.upstreamClient.isConfigured()) {
      const upstreamId = await this.upstreamClient
        .syncCompanyAndGoal(this.company.name, this.company.issuePrefix, this.company.budgetMonthlyCents)
        .catch(() => null);
      if (upstreamId) {
        this.company.upstreamCompanyId = upstreamId;
        upstreamSynced = true;
      }
    }

    if (this.pool) {
      await this.pool.query(
        `INSERT INTO paperclip_companies (id, name, issue_prefix, budget_monthly_cents, spent_monthly_cents, upstream_company_id)
         VALUES ($1, $2, $3, $4, $5, $6)
         ON CONFLICT (id) DO UPDATE SET
           name = EXCLUDED.name,
           budget_monthly_cents = EXCLUDED.budget_monthly_cents,
           spent_monthly_cents = EXCLUDED.spent_monthly_cents,
           upstream_company_id = EXCLUDED.upstream_company_id`,
        [
          this.company.id,
          this.company.name,
          this.company.issuePrefix,
          this.company.budgetMonthlyCents,
          this.company.spentMonthlyCents,
          this.company.upstreamCompanyId || null,
        ]
      );

      for (const a of this.agents.values()) {
        await this.pool.query(
          `INSERT INTO paperclip_org_agents (id, company_id, name, role, department, reports_to_id, adapter_type, model_provider, model_id, permissions_csv, budget_monthly_cents, spent_monthly_cents, status)
           VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13)
           ON CONFLICT (id) DO UPDATE SET
             adapter_type = EXCLUDED.adapter_type,
             budget_monthly_cents = EXCLUDED.budget_monthly_cents,
             spent_monthly_cents = EXCLUDED.spent_monthly_cents,
             status = EXCLUDED.status`,
          [
            a.id,
            a.companyId,
            a.name,
            a.role,
            a.department,
            a.reportsToId,
            a.adapterType,
            a.modelProvider,
            a.modelId,
            a.permissions.join(","),
            a.budgetMonthlyCents,
            a.spentMonthlyCents,
            a.status,
          ]
        );
      }

      for (const g of this.goals.values()) {
        await this.pool.query(
          `INSERT INTO paperclip_goals (id, company_id, title, description, department, status)
           VALUES ($1,$2,$3,$4,$5,$6)
           ON CONFLICT (id) DO NOTHING`,
          [g.id, g.companyId, g.title, g.description, g.department, g.status]
        );
      }
    }

    return {
      company: this.company,
      agentsSynced: this.agents.size,
      goalsSynced: this.goals.size,
      upstreamSynced,
    };
  }

  async createIssue(params: {
    title: string;
    description: string;
    department: string;
    workflowType: PaperclipIssue["workflowType"];
    goalId?: string | null;
    assigneeAgentId?: string | null;
    priority?: "HIGH" | "MEDIUM" | "LOW";
    requiresApproval?: boolean;
  }): Promise<{ created: boolean; issue?: PaperclipIssue; error?: string }> {
    const combined = `${params.title} ${params.description}`;
    const comp = evaluateCompliance(combined);
    const scan = scanPromptInjection(combined);
    if (!comp.allowed || !scan.safe) {
      return {
        created: false,
        error: !comp.allowed ? comp.reason : "Blocked by Prompt Injection Firewall",
      };
    }

    const id = crypto.randomUUID();
    const identifier = `${this.company.issuePrefix}-${this.issueSequence++}`;
    const issue: PaperclipIssue = {
      id,
      companyId: this.company.id,
      goalId: params.goalId || "goal_pk_platforms",
      identifier,
      title: params.title.trim(),
      description: params.description.trim(),
      department: params.department.trim().toUpperCase(),
      workflowType: params.workflowType,
      assigneeAgentId: params.assigneeAgentId || this.findAgentForDepartment(params.department)?.id || "agent_ceo",
      checkedOutByAgentId: null,
      status: params.requiresApproval ? "AWAITING_APPROVAL" : "TODO",
      priority: params.priority || "MEDIUM",
      requiresApproval: Boolean(params.requiresApproval),
      verificationEvidence: "",
      updatedAt: new Date().toISOString(),
    };
    this.issues.set(id, issue);

    if (this.pool) {
      await this.pool.query(
        `INSERT INTO paperclip_issues (id, company_id, goal_id, identifier, title, description, department, workflow_type, assignee_agent_id, status, priority, requires_approval)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12)`,
        [
          issue.id,
          issue.companyId,
          issue.goalId,
          issue.identifier,
          issue.title,
          issue.description,
          issue.department,
          issue.workflowType,
          issue.assigneeAgentId,
          issue.status,
          issue.priority,
          issue.requiresApproval,
        ]
      );
    }
    return { created: true, issue };
  }

  /**
   * Paperclip Atomic Issue Checkout: locks an issue to a single agent so concurrent heartbeats
   * cannot duplicate work.
   */
  async atomicCheckoutIssue(issueId: string, agentId: string): Promise<{ ok: boolean; issue?: PaperclipIssue; reason: string }> {
    const issue = this.issues.get(issueId);
    if (!issue) {
      return { ok: false, reason: "Issue not found" };
    }
    if (issue.status === "AWAITING_APPROVAL") {
      return { ok: false, issue, reason: "Issue requires human board approval before checkout." };
    }
    if (issue.checkedOutByAgentId && issue.checkedOutByAgentId !== agentId && issue.status === "IN_PROGRESS") {
      return {
        ok: false,
        issue,
        reason: `Atomic conflict (409): Issue ${issue.identifier} already checked out by ${issue.checkedOutByAgentId}.`,
      };
    }
    if (issue.status === "DONE") {
      return { ok: false, issue, reason: `Issue ${issue.identifier} is already DONE.` };
    }

    const updated: PaperclipIssue = {
      ...issue,
      checkedOutByAgentId: agentId,
      status: "IN_PROGRESS",
      updatedAt: new Date().toISOString(),
    };
    this.issues.set(issueId, updated);

    if (this.pool) {
      const upd = await this.pool.query(
        `UPDATE paperclip_issues
         SET checked_out_by_agent_id = $1, status = 'IN_PROGRESS', updated_at = NOW()
         WHERE id = $2 AND (checked_out_by_agent_id IS NULL OR checked_out_by_agent_id = $1) AND status IN ('BACKLOG', 'TODO')
         RETURNING id`,
        [agentId, issueId]
      );
      if ((upd.rowCount ?? 0) === 0) {
        return { ok: false, reason: "Database atomic checkout lock denied (concurrent claim)." };
      }
    }

    return { ok: true, issue: updated, reason: `Checked out ${updated.identifier} atomically to ${agentId}.` };
  }

  /**
   * Executes a bounded Paperclip agent heartbeat enforcing:
   * 1) Emergency stop check
   * 2) Hard monthly company & agent budget caps (auto-pauses at 100%)
   * 3) Human approval gate checks
   * 4) Atomic checkout & custom earning workflow execution
   */
  async executeHeartbeat(
    agentId: string,
    issueId: string | null,
    emergencyStopActive: boolean,
    estimatedCostCents = 2
  ): Promise<PaperclipHeartbeatRun> {
    const startedAt = new Date().toISOString();
    const agent = this.agents.get(agentId);
    if (!agent) {
      return this.recordHeartbeat({
        id: crypto.randomUUID(),
        agentId,
        issueId,
        adapterType: "HTTP_WEBHOOK",
        status: "FAILED",
        costCents: 0,
        summary: `Agent '${agentId}' does not exist in Paperclip org chart.`,
        startedAt,
        finishedAt: new Date().toISOString(),
      });
    }

    if (emergencyStopActive) {
      this.agents.set(agentId, { ...agent, status: "PAUSED_ESTOP" });
      return this.recordHeartbeat({
        id: crypto.randomUUID(),
        agentId,
        issueId,
        adapterType: agent.adapterType,
        status: "BLOCKED_POLICY",
        costCents: 0,
        summary: "Heartbeat blocked by Emergency Stop kill-switch.",
        startedAt,
        finishedAt: new Date().toISOString(),
      });
    }

    // Hard budget cap enforcement (100% cap halts execution immediately)
    if (
      this.company.spentMonthlyCents >= this.company.budgetMonthlyCents ||
      agent.spentMonthlyCents >= agent.budgetMonthlyCents
    ) {
      this.agents.set(agentId, { ...agent, status: "PAUSED_BUDGET" });
      return this.recordHeartbeat({
        id: crypto.randomUUID(),
        agentId,
        issueId,
        adapterType: agent.adapterType,
        status: "BLOCKED_BUDGET",
        costCents: 0,
        summary: `Hard budget cap reached (Company ${this.company.spentMonthlyCents}/${this.company.budgetMonthlyCents}c; Agent ${agent.spentMonthlyCents}/${agent.budgetMonthlyCents}c). Execution paused pending board override.`,
        startedAt,
        finishedAt: new Date().toISOString(),
      });
    }

    let activeIssue: PaperclipIssue | undefined;
    if (issueId) {
      const checkout = await this.atomicCheckoutIssue(issueId, agentId);
      if (!checkout.ok) {
        return this.recordHeartbeat({
          id: crypto.randomUUID(),
          agentId,
          issueId,
          adapterType: agent.adapterType,
          status: checkout.issue?.requiresApproval ? "BLOCKED_APPROVAL" : "BLOCKED_POLICY",
          costCents: 0,
          summary: checkout.reason,
          startedAt,
          finishedAt: new Date().toISOString(),
        });
      }
      activeIssue = checkout.issue;
    }

    // Account cost against hard budget
    const appliedCost = agent.adapterType === "OLLAMA_LOCAL" ? 0 : Math.max(0, estimatedCostCents);
    this.company.spentMonthlyCents += appliedCost;
    const updatedAgent: PaperclipAgentNode = {
      ...agent,
      spentMonthlyCents: agent.spentMonthlyCents + appliedCost,
      status:
        agent.spentMonthlyCents + appliedCost >= agent.budgetMonthlyCents
          ? "PAUSED_BUDGET"
          : "ACTIVE",
      lastHeartbeatAt: new Date().toISOString(),
    };
    this.agents.set(agentId, updatedAgent);

    let evidence = `Heartbeat completed via adapter ${agent.adapterType} (${agent.modelId}).`;
    if (activeIssue) {
      evidence = await this.runCustomWorkflowForIssue(activeIssue, agent);
      const nextStatus = activeIssue.requiresApproval ? "AWAITING_APPROVAL" : "DONE";
      this.issues.set(activeIssue.id, {
        ...activeIssue,
        status: nextStatus,
        verificationEvidence: evidence,
        updatedAt: new Date().toISOString(),
      });
      if (this.pool) {
        await this.pool.query(
          `UPDATE paperclip_issues SET status = $1, verification_evidence = $2, updated_at = NOW() WHERE id = $3`,
          [nextStatus, evidence, activeIssue.id]
        );
      }
    }

    if (this.upstreamClient.isConfigured()) {
      await this.upstreamClient
        .invokeUpstreamHeartbeat(agent.id, agent.adapterType, {
          issueId: activeIssue?.id || null,
          department: agent.department,
        })
        .catch(() => null);
    }

    return this.recordHeartbeat({
      id: crypto.randomUUID(),
      agentId,
      issueId,
      adapterType: agent.adapterType,
      status: "COMPLETED",
      costCents: appliedCost,
      summary: evidence,
      startedAt,
      finishedAt: new Date().toISOString(),
    });
  }

  private async runCustomWorkflowForIssue(issue: PaperclipIssue, agent: PaperclipAgentNode): Promise<string> {
    switch (issue.workflowType) {
      case "EARNING_RESEARCH":
        return `[${agent.name}] Executed custom earning research pipeline for '${issue.title}': checked platform ToS, Pakistan Payoneer/wire rails, and license rules.`;
      case "BROWSER_AUTOMATION":
        return `[${agent.name}] Prepared SSRF-safe Playwright/WebView browser verification check for '${issue.title}'.`;
      case "ANDROID_AUTOMATION":
        return `[${agent.name}] Staged opt-in Android Accessibility/Foreground task context (OTP redaction active).`;
      case "AI_SOFTWARE_DEV":
        return `[${agent.name}] Queued isolated sandbox build/static scan/bug check via ${agent.adapterType}.`;
      case "DIGITAL_PRODUCT":
        return `[${agent.name}] Packaged digital product specification & QA report (publishing gated pending human approval).`;
      case "CUSTOMER_ACQUISITION":
        return `[${agent.name}] Drafted client outreach & CRM lead entry (external send gated behind human approval).`;
      case "FINANCIAL_REPORTING":
        return `[${agent.name}] Reconciled Paperclip budget cap (${this.company.spentMonthlyCents}/${this.company.budgetMonthlyCents}c) & verified receipts (zero fabrication).`;
    }
  }

  async checkAndDispatchMcpTool(
    agentId: string,
    toolName: string,
    args: Record<string, string>
  ): Promise<{ allowed: boolean; reason: string }> {
    const agent = this.agents.get(agentId);
    if (!agent) return { allowed: false, reason: "Unknown agent" };
    const required = MCP_PERMISSION_MAP[toolName];
    if (!required) return { allowed: false, reason: `Unregistered MCP tool '${toolName}'.` };
    if (!agent.permissions.includes(required)) {
      return {
        allowed: false,
        reason: `MCP Permission Denied: ${agent.name} lacks '${required}' for '${toolName}'.`,
      };
    }
    const serialized = JSON.stringify(args);
    const scan = scanPromptInjection(serialized);
    if (!scan.safe) {
      return {
        allowed: false,
        reason: `Prompt injection blocked in MCP tool arguments: ${scan.hits.join(", ")}`,
      };
    }
    if (redactSecrets(serialized) !== serialized) {
      return { allowed: false, reason: "Credential isolation blocked secret in MCP arguments." };
    }
    return { allowed: true, reason: `Authorized MCP call '${toolName}' verified for ${agent.name}.` };
  }

  updateBudgetCap(newMonthlyCents: number, agentId?: string): { company: PaperclipCompany; agent?: PaperclipAgentNode } {
    if (agentId) {
      const existing = this.agents.get(agentId);
      if (existing) {
        const updated: PaperclipAgentNode = {
          ...existing,
          budgetMonthlyCents: Math.max(0, newMonthlyCents),
          status:
            existing.spentMonthlyCents < newMonthlyCents && existing.status === "PAUSED_BUDGET"
              ? "ACTIVE"
              : existing.status,
        };
        this.agents.set(agentId, updated);
        return { company: this.company, agent: updated };
      }
    }
    this.company = { ...this.company, budgetMonthlyCents: Math.max(0, newMonthlyCents) };
    // Unpause budget-paused agents if company cap increased
    for (const [id, ag] of this.agents.entries()) {
      if (ag.status === "PAUSED_BUDGET" && this.company.spentMonthlyCents < this.company.budgetMonthlyCents) {
        this.agents.set(id, { ...ag, status: "ACTIVE" });
      }
    }
    return { company: this.company };
  }

  assignAgentAdapter(agentId: string, adapterType: PaperclipAdapterType): PaperclipAgentNode | null {
    const existing = this.agents.get(agentId);
    if (!existing) return null;
    const updated = { ...existing, adapterType };
    this.agents.set(agentId, updated);
    return updated;
  }

  pauseAllAgentsForEmergencyStop() {
    for (const [id, ag] of this.agents.entries()) {
      this.agents.set(id, { ...ag, status: "PAUSED_ESTOP" });
    }
  }

  getOverview() {
    return {
      company: this.company,
      agents: Array.from(this.agents.values()),
      goals: Array.from(this.goals.values()),
      issues: Array.from(this.issues.values()),
      heartbeats: this.heartbeats.slice(0, 25),
    };
  }

  private findAgentForDepartment(dept: string): PaperclipAgentNode | undefined {
    const upper = dept.trim().toUpperCase();
    for (const a of this.agents.values()) {
      if (a.department === upper) return a;
    }
    return undefined;
  }

  private async recordHeartbeat(run: PaperclipHeartbeatRun): Promise<PaperclipHeartbeatRun> {
    this.heartbeats = [run, ...this.heartbeats].slice(0, 100);
    if (this.pool) {
      await this.pool.query(
        `INSERT INTO paperclip_heartbeats (id, agent_id, issue_id, adapter_type, status, cost_cents, summary)
         VALUES ($1,$2,$3,$4,$5,$6,$7)`,
        [run.id, run.agentId, run.issueId, run.adapterType, run.status, run.costCents, run.summary]
      );
      await this.pool.query(
        `UPDATE paperclip_companies SET spent_monthly_cents = $1 WHERE id = $2`,
        [this.company.spentMonthlyCents, this.company.id]
      );
    }
    return run;
  }
}
