import express from "express";
import cron from "node-cron";
import { Pool } from "pg";
import { chromium } from "playwright";
import crypto from "node:crypto";
import fs from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { execFile } from "node:child_process";
import { promisify } from "node:util";
import dotenv from "dotenv";
import {
  evaluateCompliance,
  redactSecrets,
  resolveSandboxPathSafe,
  scanPromptInjection,
} from "./security.js";
import { PaperclipClient } from "./paperclip/PaperclipClient.js";
import { PaperclipBridgeService } from "./paperclip/PaperclipBridgeService.js";
import { PaperclipAdapterType, PaperclipIssue } from "./paperclip/types.js";
import { PaymentEmpireService } from "./finance/PaymentEmpireService.js";
import { GlobalEmpireService } from "./finance/GlobalEmpireService.js";

dotenv.config();

const execFileAsync = promisify(execFile);

const app = express();
app.disable("x-powered-by");
app.use(express.json({ limit: "1mb" }));

const port = Number(process.env.PORT || 8080);
const host = process.env.BIND_HOST || "127.0.0.1";
const adminToken = process.env.AETHER_ADMIN_TOKEN || "";
const pool = process.env.DATABASE_URL
  ? new Pool({ connectionString: process.env.DATABASE_URL })
  : null;

const paperclipClient = new PaperclipClient(
  process.env.PAPERCLIP_BASE_URL || "",
  process.env.PAPERCLIP_API_TOKEN || ""
);
const paperclipBridge = new PaperclipBridgeService(pool, paperclipClient);
const paymentEmpire = new PaymentEmpireService(pool);
const globalEmpire = new GlobalEmpireService(pool);

const startedAt = Date.now();
let workerActive = false;
let emergencyStopActive = false;

const MCP_TOOLS = [
  { name: "mcp.github.search", requiredPermission: "SEARCH_GITHUB_HF" },
  { name: "mcp.huggingface.search", requiredPermission: "SEARCH_GITHUB_HF" },
  { name: "mcp.browser.inspect", requiredPermission: "BROWSER_ASSIST_SANDBOX" },
  { name: "mcp.finance.ledger", requiredPermission: "ANALYZE_FINANCE" },
  { name: "paperclip.checkout_issue", requiredPermission: "READ_COMPANY_MEMORY" },
];

function requireAuth(req: express.Request, res: express.Response, next: express.NextFunction) {
  if (!adminToken || adminToken === "CHANGE_ME_BEFORE_DEPLOY") {
    res.status(503).json({ error: "AETHER_ADMIN_TOKEN is not configured on server." });
    return;
  }
  const header = req.headers.authorization || "";
  if (header !== `Bearer ${adminToken}`) {
    res.status(401).json({ error: "Unauthorized" });
    return;
  }
  next();
}

app.get("/health", async (_req, res) => {
  let queueDepth = 0;
  if (pool) {
    try {
      const q = await pool.query(
        "SELECT COUNT(*)::int AS cnt FROM tasks WHERE status IN ('QUEUED', 'RUNNING', 'RECOVERING')"
      );
      queueDepth = q.rows[0]?.cnt ?? 0;
    } catch {
      queueDepth = 0;
    }
  }
  const overview = paperclipBridge.getOverview();
  res.json({
    service: "aether-ai-cloud-engine",
    uptime: `${Math.floor((Date.now() - startedAt) / 1000)}s`,
    databaseConnected: Boolean(pool),
    workerActive: workerActive && !emergencyStopActive,
    emergencyStopActive,
    queueDepth,
    paperclipAgents: overview.agents.length,
    paperclipUpstreamConfigured: paperclipClient.isConfigured(),
  });
});

// --- PAPERCLIP AUTHENTICATED CONTROL PLANE ENDPOINTS ---

app.get("/api/paperclip/status", requireAuth, async (_req, res) => {
  const upstream = await paperclipClient.checkHealth();
  const overview = paperclipBridge.getOverview();
  res.json({
    bridgeActive: true,
    databaseConnected: Boolean(pool),
    emergencyStopActive,
    upstream,
    company: overview.company,
    counts: {
      agents: overview.agents.length,
      goals: overview.goals.length,
      issues: overview.issues.length,
      heartbeats: overview.heartbeats.length,
    },
    requirements: {
      license: "MIT",
      nodeEngine: ">=24.11.0",
      pnpmEngine: ">=9.15.4",
      database: "PostgreSQL 17 (zero Firebase)",
    },
  });
});

app.get("/api/paperclip/overview", requireAuth, (_req, res) => {
  res.json(paperclipBridge.getOverview());
});

app.post("/api/paperclip/sync-company", requireAuth, async (_req, res) => {
  const syncRes = await paperclipBridge.syncToPostgresAndUpstream();
  res.json(syncRes);
});

app.post("/api/paperclip/issues", requireAuth, async (req, res) => {
  const title = String(req.body?.title || "");
  const description = String(req.body?.description || "");
  const department = String(req.body?.department || "RESEARCH");
  const workflowType = String(req.body?.workflowType || "EARNING_RESEARCH") as PaperclipIssue["workflowType"];
  const requiresApproval = Boolean(req.body?.requiresApproval ?? false);
  const priority = (String(req.body?.priority || "MEDIUM")) as PaperclipIssue["priority"];

  if (!title.trim() || !description.trim()) {
    res.status(400).json({ error: "title and description are required" });
    return;
  }

  const out = await paperclipBridge.createIssue({
    title,
    description,
    department,
    workflowType,
    requiresApproval,
    priority,
  });
  if (!out.created) {
    res.status(403).json({ error: out.error });
    return;
  }
  res.status(201).json(out.issue);
});

app.post("/api/paperclip/issues/:id/checkout", requireAuth, async (req, res) => {
  const agentId = String(req.body?.agentId || "").trim();
  if (!agentId) {
    res.status(400).json({ error: "agentId is required" });
    return;
  }
  const result = await paperclipBridge.atomicCheckoutIssue(String(req.params.id), agentId);
  res.status(result.ok ? 200 : 409).json(result);
});

app.post("/api/paperclip/agents/:id/heartbeat", requireAuth, async (req, res) => {
  const issueId = req.body?.issueId ? String(req.body.issueId) : null;
  const costCents = Number(req.body?.estimatedCostCents ?? 2);
  const run = await paperclipBridge.executeHeartbeat(
    String(req.params.id),
    issueId,
    emergencyStopActive,
    costCents
  );
  res.status(run.status === "COMPLETED" ? 200 : 409).json(run);
});

app.post("/api/paperclip/agents/:id/adapter", requireAuth, (req, res) => {
  const adapterType = String(req.body?.adapterType || "") as PaperclipAdapterType;
  const updated = paperclipBridge.assignAgentAdapter(String(req.params.id), adapterType);
  if (!updated) {
    res.status(404).json({ error: "Agent not found" });
    return;
  }
  res.json(updated);
});

app.post("/api/paperclip/budgets", requireAuth, (req, res) => {
  const budgetMonthlyCents = Number(req.body?.budgetMonthlyCents ?? 5000);
  const agentId = req.body?.agentId ? String(req.body.agentId) : undefined;
  const out = paperclipBridge.updateBudgetCap(budgetMonthlyCents, agentId);
  res.json(out);
});

app.post("/api/paperclip/mcp/dispatch", requireAuth, async (req, res) => {
  const agentId = String(req.body?.agentId || "");
  const toolName = String(req.body?.toolName || "");
  const args = (req.body?.arguments && typeof req.body.arguments === "object"
    ? req.body.arguments
    : {}) as Record<string, string>;
  const out = await paperclipBridge.checkAndDispatchMcpTool(agentId, toolName, args);
  res.status(out.allowed ? 200 : 403).json(out);
});

import {
  ACTIVITY_ACCOUNTS, ACTIVITY_STATUSES, EARNING_TYPES, MARKETPLACE_PLATFORMS,
  WEBSITE_KEYS, boundedDays, isOneOf, safeText, validAmount,
} from "./analytics.js";

// --- AETHER ACTIVITY, MARKETPLACE LEDGER & WEBSITE METRICS ---
app.get("/api/dashboard/activity", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const account = req.query.account ? String(req.query.account) : "";
  if (account && !isOneOf(account, ACTIVITY_ACCOUNTS)) {
    res.status(400).json({ error: "Invalid account filter" }); return;
  }
  const days = boundedDays(req.query.days);
  const limit = Math.min(200, Math.max(1, Number(req.query.limit) || 100));
  const result = await pool.query(
    `SELECT id, account_key AS account, activity_type AS "activityType",
      title, summary, status, source_ref AS "sourceRef", approval_required AS "approvalRequired",
      created_at AS "createdAt", completed_at AS "completedAt"
     FROM aether_activity_log
     WHERE created_at >= NOW() - ($1::int * INTERVAL '1 day')
       AND ($2::text = '' OR account_key = $2)
     ORDER BY created_at DESC LIMIT $3`,
    [days, account, limit]
  );
  res.json({ days, account: account || "ALL", activities: result.rows });
});

app.post("/api/dashboard/activity", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const account = req.body?.account;
  const status = req.body?.status;
  const title = safeText(req.body?.title, 160);
  const summary = safeText(req.body?.summary, 1000);
  const activityType = safeText(req.body?.activityType, 64);
  const approvalRequired = Boolean(req.body?.approvalRequired ?? false);
  if (!isOneOf(account, ACTIVITY_ACCOUNTS) || !isOneOf(status, ACTIVITY_STATUSES) ||
      !title || !activityType) {
    res.status(400).json({ error: "Valid account, status, title and activityType are required" }); return;
  }
  const id = crypto.randomUUID();
  const completedAt = ["COMPLETED", "FAILED", "CANCELLED"].includes(status) ? new Date() : null;
  await pool.query(
    `INSERT INTO aether_activity_log
      (id, account_key, activity_type, title, summary, status, source_ref, approval_required, metadata, completed_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,'{}'::jsonb,$9)`,
    [id, account, activityType, title, summary, status,
      safeText(req.body?.sourceRef, 300), approvalRequired, completedAt]
  );
  res.status(201).json({ id, account, status, approvalRequired });
});

app.get("/api/dashboard/earnings", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const platform = req.query.platform ? String(req.query.platform) : "";
  if (platform && !isOneOf(platform, MARKETPLACE_PLATFORMS)) {
    res.status(400).json({ error: "Invalid marketplace filter" }); return;
  }
  const days = boundedDays(req.query.days);
  const result = await pool.query(
    `SELECT platform, earning_type AS "earningType", currency,
       verification_status AS "verificationStatus", SUM(amount)::numeric(14,2) AS amount,
       COUNT(*)::int AS records
     FROM aether_marketplace_earnings
     WHERE recorded_at >= NOW() - ($1::int * INTERVAL '1 day')
       AND ($2::text = '' OR platform = $2)
     GROUP BY platform, earning_type, currency, verification_status
     ORDER BY platform, earning_type, verification_status`,
    [days, platform]
  );
  res.json({ days, platform: platform || "ALL", earnings: result.rows });
});

app.post("/api/dashboard/earnings", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const platform = req.body?.platform;
  const earningType = req.body?.earningType;
  const amount = validAmount(req.body?.amount);
  const currency = safeText(req.body?.currency || "USD", 8).toUpperCase();
  const externalReference = safeText(req.body?.externalReference, 120);
  const evidenceRef = safeText(req.body?.evidenceRef, 500);
  if (!isOneOf(platform, MARKETPLACE_PLATFORMS) || !isOneOf(earningType, EARNING_TYPES) ||
      amount === null || !/^[A-Z]{3}$/.test(currency) || !externalReference) {
    res.status(400).json({ error: "Valid platform, earningType, amount, currency and externalReference are required" }); return;
  }
  const id = crypto.randomUUID();
  // Client-originated records can never self-assert VERIFIED.
  const result = await pool.query(
    `INSERT INTO aether_marketplace_earnings
      (id, platform, earning_type, amount, currency, external_reference, evidence_ref, verification_status, recorded_by)
     VALUES ($1,$2,$3,$4,$5,$6,$7,'USER_REPORTED','USER')
     ON CONFLICT (platform, external_reference, earning_type)
     DO UPDATE SET amount = EXCLUDED.amount, currency = EXCLUDED.currency,
       evidence_ref = EXCLUDED.evidence_ref, verification_status = 'USER_REPORTED'
     RETURNING id, platform, earning_type AS "earningType", amount, currency,
       verification_status AS "verificationStatus"`,
    [id, platform, earningType, amount, currency, externalReference, evidenceRef]
  );
  res.status(201).json(result.rows[0]);
});

app.get("/api/dashboard/websites", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const site = req.query.site ? String(req.query.site) : "";
  if (site && !isOneOf(site, WEBSITE_KEYS)) {
    res.status(400).json({ error: "Invalid website filter" }); return;
  }
  const days = boundedDays(req.query.days);
  const result = await pool.query(
    `SELECT site_key AS site, metric_date AS date, visitors, page_views AS "pageViews",
       sessions, source, verification_status AS "verificationStatus"
     FROM aether_website_daily_metrics
     WHERE metric_date >= CURRENT_DATE - ($1::int - 1)
       AND ($2::text = '' OR site_key = $2)
     ORDER BY metric_date ASC, site_key ASC`,
    [days, site]
  );
  res.json({ days, site: site || "ALL", metrics: result.rows });
});

// Manual/imported website metrics remain unverified until a trusted provider adapter reconciles them.
app.post("/api/dashboard/websites", requireAuth, async (req, res) => {
  if (!pool) { res.status(503).json({ error: "Database unavailable" }); return; }
  const site = req.body?.site;
  const visitors = Number(req.body?.visitors);
  const pageViews = Number(req.body?.pageViews);
  const sessions = Number(req.body?.sessions ?? 0);
  const metricDate = safeText(req.body?.date, 10);
  const source = safeText(req.body?.source, 40);
  const validCount = (n: number) => Number.isSafeInteger(n) && n >= 0 && n <= 1_000_000_000;
  if (!isOneOf(site, WEBSITE_KEYS) || !/^\d{4}-\d{2}-\d{2}$/.test(metricDate) ||
      !validCount(visitors) || !validCount(pageViews) || !validCount(sessions) || !source) {
    res.status(400).json({ error: "Valid site, ISO date, non-negative counts and source are required" }); return;
  }
  const id = crypto.randomUUID();
  const result = await pool.query(
    `INSERT INTO aether_website_daily_metrics
      (id, site_key, metric_date, visitors, page_views, sessions, source, verification_status)
     VALUES ($1,$2,$3,$4,$5,$6,$7,'UNVERIFIED')
     ON CONFLICT (site_key, metric_date, source)
     DO UPDATE SET visitors = EXCLUDED.visitors, page_views = EXCLUDED.page_views,
       sessions = EXCLUDED.sessions, verification_status = 'UNVERIFIED'
     RETURNING id, site_key AS site, metric_date AS date, visitors, page_views AS "pageViews",
       sessions, source, verification_status AS "verificationStatus"`,
    [id, site, metricDate, visitors, pageViews, sessions, source]
  );
  res.status(201).json(result.rows[0]);
});

// --- EXISTING AETHER AI ROUTES ---

app.get("/api/mcp/tools", requireAuth, (_req, res) => {
  res.json({ protocol: "mcp/2.0", tools: MCP_TOOLS });
});

app.post("/api/a2a/messages", requireAuth, async (req, res) => {
  const fromAgent = String(req.body?.fromAgent || "");
  const toAgent = String(req.body?.toAgent || "");
  const messageType = String(req.body?.messageType || "ASSIST_REQUEST");
  const payload = String(req.body?.payload || "");

  const scan = scanPromptInjection(payload);
  const lower = payload.toLowerCase();
  const credentialLeak = lower.includes("api_key") || lower.includes("password") || lower.includes("secret");
  const allowed = scan.safe && !credentialLeak;

  const id = crypto.randomUUID();
  if (pool) {
    await pool.query(
      `INSERT INTO agent_messages (id, from_agent, to_agent, protocol, message_type, payload, permission_checked, allowed)
       VALUES ($1, $2, $3, 'A2A', $4, $5, TRUE, $6)`,
      [id, fromAgent, toAgent, messageType, redactSecrets(payload).slice(0, 400), allowed]
    );
  }
  res.status(allowed ? 201 : 403).json({
    id,
    allowed,
    reason: allowed ? "A2A exchange logged" : "Blocked by security/credential isolation",
  });
});

app.post("/api/observability/traces", requireAuth, async (req, res) => {
  const spans = Array.isArray(req.body?.spans) ? req.body.spans : [];
  let persisted = 0;
  if (pool) {
    for (const s of spans.slice(0, 50)) {
      await pool.query(
        `INSERT INTO trace_spans (id, trace_id, agent_name, stage, model_used, tokens_in, tokens_out, cost_usd, duration_ms, status, error_detail)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11)
         ON CONFLICT (id) DO NOTHING`,
        [
          String(s.spanId || crypto.randomUUID()),
          String(s.traceId || "trace"),
          String(s.agentName || "agent"),
          String(s.stage || "unknown"),
          String(s.modelUsed || "none"),
          Number(s.tokensIn || 0),
          Number(s.tokensOut || 0),
          Number(s.costUsd || 0),
          Number(s.durationMs || 0),
          String(s.status || "OK"),
          redactSecrets(String(s.errorDetail || "")).slice(0, 260),
        ]
      );
      persisted++;
    }
  }
  res.json({ received: spans.length, persisted });
});

app.post("/api/security/scan-prompt", requireAuth, (req, res) => {
  const payload = String(req.body?.content || "");
  res.json(scanPromptInjection(payload));
});

app.post("/api/sandbox/run", requireAuth, async (req, res) => {
  if (emergencyStopActive) {
    res.status(423).json({ error: "Emergency stop is active." });
    return;
  }
  const moduleName = String(req.body?.name || "sandbox_module").replace(/[^a-zA-Z0-9_-]/g, "_");
  const code = String(req.body?.code || "");
  const scan = scanPromptInjection(code);
  const redacted = redactSecrets(code);
  const hasSecretLeak = redacted !== code;
  const unsafeCalls = /child_process|eval\(|Function\(/.test(code);

  if (!scan.safe || hasSecretLeak || unsafeCalls) {
    res.status(422).json({
      passed: false,
      reason: "Sandbox static/security check failed",
      threatScore: scan.threatScore,
      hasSecretLeak,
      unsafeCalls,
    });
    return;
  }

  const sandboxDir = await fs.mkdtemp(path.join(os.tmpdir(), "aether-sbx-"));
  try {
    const filePath = resolveSandboxPathSafe(sandboxDir, `${moduleName}.mjs`);
    await fs.writeFile(filePath, code, "utf8");
    await execFileAsync(process.execPath, ["--check", filePath], { timeout: 5000 });
    res.json({
      passed: true,
      branch: `sandbox/${moduleName}`,
      syntaxChecked: true,
      securityClean: true,
    });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : "Syntax validation failed";
    res.status(422).json({ passed: false, reason: message });
  } finally {
    await fs.rm(sandboxDir, { recursive: true, force: true });
  }
});

// --- REAL PAYMENT EMPIRE ADAPTERS, DIAGNOSTICS & WEBHOOK VERIFICATION ---

app.get("/api/finance/providers", requireAuth, (req, res) => {
  const sandboxMode = req.query.sandbox !== "false";
  const providers = ["JAZZCASH", "EASYPAISA", "RAAST", "PAYONEER", "PAKISTAN_BANK"].map((p) =>
    paymentEmpire.getProviderDiagnostics(p, sandboxMode)
  );
  res.json({ sandboxMode, providers });
});

app.post("/api/finance/providers/:provider/diagnostics", requireAuth, (req, res) => {
  const sandboxMode = Boolean(req.body?.sandboxMode ?? true);
  const diag = paymentEmpire.getProviderDiagnostics(String(req.params.provider), sandboxMode);
  res.json(diag);
});

app.post("/api/finance/providers/:provider/payout", requireAuth, async (req, res) => {
  if (emergencyStopActive) {
    res.status(423).json({ error: "Emergency stop is active. Financial payouts are frozen." });
    return;
  }
  const withdrawalId = String(req.body?.withdrawalId || "");
  const idempotencyKey = String(
    req.header("idempotency-key") || req.body?.idempotencyKey || ""
  );
  const amountUsd = Number(req.body?.amountUsd || 0);
  const amountPkr = Number(req.body?.amountPkr || 0);
  const maskedDestination = String(req.body?.maskedDestination || "");
  const sandboxMode = Boolean(req.body?.sandboxMode ?? true);

  const result = await paymentEmpire.executeWithdrawalPayout(String(req.params.provider), {
    withdrawalId,
    idempotencyKey,
    amountUsd,
    amountPkr,
    maskedDestination,
    sandboxMode,
  });
  res.status(result.status === "FAILED" ? 400 : 200).json(result);
});

app.post("/api/finance/webhooks/:provider", async (req, res) => {
  const provider = String(req.params.provider || "");
  const sig = String(
    req.header("x-webhook-signature") || req.header("x-signature") || ""
  );
  const rawBody = JSON.stringify(req.body || {});
  const verification = paymentEmpire.verifyWebhookSignature(provider, rawBody, sig);
  if (!verification.verified) {
    res.status(401).json({ verified: false, error: verification.reason });
    return;
  }
  if (pool) {
    await pool.query(
      `INSERT INTO audit_logs (id, actor, action, target, policy_result, details)
       VALUES ($1, $2, 'PAYMENT_WEBHOOK_VERIFIED', $3, 'ALLOWED', $4)`,
      [
        crypto.randomUUID(),
        `Webhook:${provider.toUpperCase()}`,
        String(req.body?.transactionId || req.body?.withdrawalId || "webhook"),
        `Signature verified (${verification.reason})`,
      ]
    );
  }
  res.json({ verified: true, provider: provider.toUpperCase(), reason: verification.reason });
});

// --- GLOBAL AUTONOMOUS EARNING EMPIRE 2026 ENDPOINTS ---

app.get("/api/empire/categories", requireAuth, (_req, res) => {
  res.json({ categories: globalEmpire.getConfiguredCategories() });
});

app.post("/api/empire/verify-platform", requireAuth, (req, res) => {
  const confidence = globalEmpire.evaluatePlatformConfidence({
    isGenuine: Boolean(req.body?.isGenuine ?? true),
    upfrontFeeRequired: Boolean(req.body?.upfrontFeeRequired ?? false),
    acceptsSelectedCountry: Boolean(req.body?.acceptsSelectedCountry ?? false),
    hasOfficialUrlVerified: Boolean(req.body?.hasOfficialUrlVerified ?? false),
    hasOfficialDocsAndTos: Boolean(req.body?.hasOfficialDocsAndTos ?? false),
    registrationOpen: Boolean(req.body?.registrationOpen ?? true),
    actualPaymentMethods: Array.isArray(req.body?.actualPaymentMethods) ? req.body.actualPaymentMethods : [],
    suspiciousSignals: Array.isArray(req.body?.suspiciousSignals) ? req.body.suspiciousSignals : [],
  });
  res.json({ confidenceLevel: confidence });
});

app.post("/api/empire/ranking", requireAuth, (req, res) => {
  const items = Array.isArray(req.body?.opportunities) ? req.body.opportunities : [];
  const country = String(req.body?.countryCode || "PK");
  res.json({ countryCode: country, ranked: globalEmpire.rankOpportunities(items, country) });
});

app.post("/api/empire/content/check", requireAuth, (req, res) => {
  const text = String(req.body?.text || "");
  const check = globalEmpire.validateContentPolicy(text);
  res.status(check.allowed ? 200 : 403).json(check);
});

app.post("/api/empire/daily-ops", requireAuth, async (req, res) => {
  const country = String(req.body?.countryCode || "PK");
  const run = await globalEmpire.recordDailyOperationSweep(country);
  res.json(run);
});

// --- ADVANCED REVENUE EXPANSION V2 ENDPOINTS ---

app.post("/api/empire/v2/compute-eval", requireAuth, (req, res) => {
  const result = globalEmpire.evaluateComputeGpuProfitability({
    nodeLabel: String(req.body?.nodeLabel || "Node"),
    deviceClass: String(req.body?.deviceClass || "ANDROID_PHONE"),
    gpuModel: String(req.body?.gpuModel || ""),
    vramGb: Number(req.body?.vramGb || 0),
    hasDiscreteCudaGpu: Boolean(req.body?.hasDiscreteCudaGpu ?? false),
    powerDrawWatts: Number(req.body?.powerDrawWatts || 0),
    electricityRatePerKwhUsd: Number(req.body?.electricityRatePerKwhUsd || 0.15),
    grossHourlyRateUsd: Number(req.body?.grossHourlyRateUsd || 0),
    platformFeePct: Number(req.body?.platformFeePct || 25),
    estimatedUptimePct: Number(req.body?.estimatedUptimePct || 0.75),
    countryEligible: Boolean(req.body?.countryEligible ?? false),
  });
  res.json(result);
});

app.post("/api/empire/v2/security-check", requireAuth, (req, res) => {
  const domains = Array.isArray(req.body?.authorizedScopeDomains)
    ? req.body.authorizedScopeDomains.map(String)
    : [];
  const check = globalEmpire.evaluateSecurityScope(
    String(req.body?.targetDomain || ""),
    String(req.body?.authRef || ""),
    String(req.body?.reportText || ""),
    domains
  );
  res.status(check.allowed ? 200 : 403).json(check);
});

app.post("/api/empire/v2/grants-summary", requireAuth, (req, res) => {
  const grants = Array.isArray(req.body?.grants) ? req.body.grants : [];
  res.json(globalEmpire.summarizeGrantsVsCash(grants));
});

app.post("/api/empire/v2/social-check", requireAuth, (req, res) => {
  const check = globalEmpire.evaluateSocialEligibility({
    countryCode: String(req.body?.countryCode || "PK"),
    platformName: String(req.body?.platformName || ""),
    officiallyEligibleInCountry: Boolean(req.body?.officiallyEligibleInCountry ?? false),
    vpnOrSpoofAttempted: Boolean(req.body?.vpnOrSpoofAttempted ?? false),
  });
  res.status(check.allowed ? 200 : 403).json(check);
});

app.post("/api/empire/v2/physical-ai-check", requireAuth, (req, res) => {
  const check = globalEmpire.evaluatePhysicalAiCompliance(
    Boolean(req.body?.consentSigned ?? false),
    Boolean(req.body?.piiRedacted ?? false)
  );
  res.status(check.allowed ? 200 : 403).json(check);
});

// --- BUSINESS EXPANSION V3 ENDPOINTS ---

app.post("/api/empire/v3/crypto-settlement-check", requireAuth, (req, res) => {
  const check = globalEmpire.evaluateCryptoToCashSettlement({
    assetSymbol: String(req.body?.assetSymbol || "USDC"),
    tokenAmount: Number(req.body?.tokenAmount || 0),
    convertedFiatUsd: Number(req.body?.convertedFiatUsd || 0),
    bankSettlementRef: String(req.body?.bankSettlementRef || ""),
  });
  res.json(check);
});

app.post("/api/empire/v3/api-factory/meter", requireAuth, (req, res) => {
  const result = globalEmpire.meterApiCustomerUsage({
    rateLimitRpm: Number(req.body?.rateLimitRpm || 60),
    callsInCurrentMinute: Number(req.body?.callsInCurrentMinute || 0),
    callsUsed: Number(req.body?.callsUsed || 0),
    perCallCostUsd: Number(req.body?.perCallCostUsd || 0.002),
    isRevoked: Boolean(req.body?.isRevoked ?? false),
  });
  res.status(result.statusCode).json(result);
});

app.post("/api/empire/v3/media-licensing/validate", requireAuth, (req, res) => {
  const check = globalEmpire.evaluateMediaLicensingProvenance({
    assetTitle: String(req.body?.assetTitle || ""),
    creatorOriginNote: String(req.body?.creatorOriginNote || ""),
    copyrightClearVerified: Boolean(req.body?.copyrightClearVerified ?? false),
    containsNoUnauthorizedPii: Boolean(req.body?.containsNoUnauthorizedPii ?? false),
    consentSigned: Boolean(req.body?.consentSigned ?? false),
  });
  res.status(check.allowed ? 200 : 403).json(check);
});

app.post("/api/empire/v3/crm/contract-gate", requireAuth, (req, res) => {
  const check = globalEmpire.evaluateCrmContractGate(
    String(req.body?.targetStage || "LEAD"),
    Boolean(req.body?.contractApprovedByHuman ?? false)
  );
  res.status(check.allowed ? 200 : 403).json(check);
});

app.post("/api/empire/v3/finance/pnl", requireAuth, (req, res) => {
  const records = Array.isArray(req.body?.records) ? req.body.records : [];
  res.json(globalEmpire.computeV3SettledPkrPnl(records));
});

app.post("/api/emergency-stop", requireAuth, async (req, res) => {
  emergencyStopActive = Boolean(req.body?.active ?? true);
  let pausedTasks = 0;
  if (emergencyStopActive) {
    paperclipBridge.pauseAllAgentsForEmergencyStop();
  }
  if (pool && emergencyStopActive) {
    const upd = await pool.query(
      "UPDATE tasks SET status = 'PAUSED', updated_at = NOW() WHERE status IN ('QUEUED', 'RUNNING', 'RECOVERING')"
    );
    pausedTasks = upd.rowCount ?? 0;
  }
  res.json({ emergencyStopActive, pausedTasks });
});

app.post("/api/ceo/objectives", requireAuth, async (req, res) => {
  if (emergencyStopActive) {
    res.status(423).json({ error: "Emergency stop is active." });
    return;
  }
  const title = String(req.body?.title || "").trim();
  const directive = String(req.body?.directive || "").trim();
  if (!title || !directive) {
    res.status(400).json({ error: "title and directive are required" });
    return;
  }
  const check = evaluateCompliance(`${title} ${directive}`);
  const scan = scanPromptInjection(`${title} ${directive}`);
  if (!check.allowed || !scan.safe) {
    res.status(403).json({ error: !check.allowed ? check.reason : "Blocked by prompt injection firewall" });
    return;
  }
  const taskId = crypto.randomUUID();
  if (pool) {
    await pool.query(
      `INSERT INTO tasks (id, title, description, department, status, priority)
       VALUES ($1, $2, $3, 'RESEARCH', 'QUEUED', 1)`,
      [taskId, title, directive]
    );
  }
  res.status(201).json({ taskId, status: "QUEUED", databasePersisted: Boolean(pool) });
});

app.post("/api/browser/inspect", requireAuth, async (req, res) => {
  const targetUrl = String(req.body?.url || "");
  let parsed: URL;
  try {
    parsed = new URL(targetUrl);
  } catch {
    res.status(400).json({ error: "Invalid URL" });
    return;
  }
  if (!["http:", "https:"].includes(parsed.protocol)) {
    res.status(400).json({ error: "Only http/https URLs are permitted" });
    return;
  }
  if (["localhost", "127.0.0.1", "169.254.169.254"].includes(parsed.hostname)) {
    res.status(403).json({ error: "Loopback/metadata host blocked (SSRF protection)" });
    return;
  }

  const browser = await chromium.launch({ headless: true });
  try {
    const page = await browser.newPage();
    await page.goto(parsed.toString(), { waitUntil: "domcontentloaded", timeout: 25000 });
    const title = await page.title();
    const elements = await page.evaluate(() => {
      return Array.from(document.querySelectorAll("a, button, input"))
        .slice(0, 20)
        .map((el) => ({
          tag: el.tagName.toLowerCase(),
          text: (el.textContent || (el as HTMLInputElement).placeholder || "").trim().slice(0, 60),
        }));
    });
    res.json({ verified: true, url: page.url(), title, elements });
  } finally {
    await browser.close();
  }
});

cron.schedule("*/10 * * * *", async () => {
  if (emergencyStopActive) return;
  workerActive = true;
  try {
    const overview = paperclipBridge.getOverview();
    const todo = overview.issues.filter((i) => i.status === "TODO").slice(0, 2);
    for (const iss of todo) {
      if (iss.assigneeAgentId) {
        await paperclipBridge.executeHeartbeat(iss.assigneeAgentId, iss.id, emergencyStopActive);
      }
    }
    if (pool) {
      const res = await pool.query(
        "SELECT id, title FROM tasks WHERE status = 'QUEUED' ORDER BY priority ASC LIMIT 5"
      );
      for (const row of res.rows) {
        await pool.query(
          "INSERT INTO audit_logs (id, actor, action, target, policy_result, details) VALUES ($1, 'CloudWorker', 'POLL_QUEUED_TASK', $2, 'ALLOWED', 'Queued for worker execution')",
          [crypto.randomUUID(), row.title]
        );
      }
    }
  } finally {
    workerActive = false;
  }
});

app.listen(port, host, () => {
  console.log(`Aether AI + Paperclip Cloud Engine listening privately on ${host}:${port}`);
});
