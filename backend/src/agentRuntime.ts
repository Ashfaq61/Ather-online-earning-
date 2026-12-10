export type AgentTaskRequest = {
  task: string;
  allowedDomains: string[];
  maxSteps?: number;
  timeoutSeconds?: number;
};

export type AgentTaskValidation =
  | { valid: true; normalized: Required<AgentTaskRequest> }
  | { valid: false; error: string };

const DOMAIN_PATTERN = /^(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/i;
const BLOCKED_HOSTS = new Set(["localhost", "localhost.localdomain", "metadata.google.internal"]);

function isBlockedAddress(host: string): boolean {
  const value = host.toLowerCase().replace(/^\[|\]$/g, "").replace(/\.$/, "");
  // Reject IP literals and local-only DNS suffixes. Egress-layer DNS validation is still mandatory.
  return (
    /^\d+(?:\.\d+){3}$/.test(value) ||
    value.includes(":") ||
    BLOCKED_HOSTS.has(value) ||
    value.endsWith(".localhost") ||
    value.endsWith(".local") ||
    value.endsWith(".internal")
  );
}

export function getAgentRuntimeDiagnostics(env: NodeJS.ProcessEnv = process.env) {
  const enabled = env.AGENT_RUNTIME_ENABLED === "true";
  const endpoint = (env.AGENT_RUNTIME_URL || "").trim();
  const modelProvider = (env.AGENT_MODEL_PROVIDER || "").trim();
  const modelName = (env.AGENT_MODEL_NAME || "").trim();
  return {
    enabled,
    status: !enabled ? "DISABLED" : !endpoint || !modelProvider || !modelName ? "NOT_CONFIGURED" : "CONFIGURED_NOT_HEALTH_CHECKED",
    endpointConfigured: Boolean(endpoint),
    modelProvider: modelProvider || null,
    modelConfigured: Boolean(modelName),
    executionAvailable: false,
    note: "Execution remains disabled until sidecar health checks, policy enforcement, and integration tests pass.",
  } as const;
}

export function validateAgentTask(input: unknown): AgentTaskValidation {
  if (!input || typeof input !== "object" || Array.isArray(input)) {
    return { valid: false, error: "Request body must be an object." };
  }
  const body = input as Record<string, unknown>;
  const task = typeof body.task === "string" ? body.task.trim() : "";
  if (!task || task.length > 2000) {
    return { valid: false, error: "task must contain 1 to 2000 characters." };
  }
  if (!Array.isArray(body.allowedDomains) || body.allowedDomains.length < 1 || body.allowedDomains.length > 10) {
    return { valid: false, error: "allowedDomains must contain 1 to 10 approved hostnames." };
  }
  const domains: string[] = [];
  for (const item of body.allowedDomains) {
    if (typeof item !== "string") return { valid: false, error: "Every allowed domain must be a hostname string." };
    const domain = item.trim().toLowerCase();
    // Wildcards are rejected: task egress policies require explicit hostnames.
    if (domain.startsWith("*.") || !DOMAIN_PATTERN.test(domain) || isBlockedAddress(domain)) {
      return { valid: false, error: `Invalid or blocked domain: ${item}` };
    }
    if (!domains.includes(domain)) domains.push(domain);
  }
  const maxSteps = body.maxSteps === undefined ? 12 : Number(body.maxSteps);
  const timeoutSeconds = body.timeoutSeconds === undefined ? 90 : Number(body.timeoutSeconds);
  if (!Number.isInteger(maxSteps) || maxSteps < 1 || maxSteps > 30) {
    return { valid: false, error: "maxSteps must be an integer between 1 and 30." };
  }
  if (!Number.isInteger(timeoutSeconds) || timeoutSeconds < 5 || timeoutSeconds > 300) {
    return { valid: false, error: "timeoutSeconds must be an integer between 5 and 300." };
  }
  return { valid: true, normalized: { task, allowedDomains: domains, maxSteps, timeoutSeconds } };
}

export function isAgentDomainAllowed(targetUrl: string, allowedDomains: string[]): boolean {
  let url: URL;
  try { url = new URL(targetUrl); } catch { return false; }
  if (url.protocol !== "https:" && url.protocol !== "http:") return false;
  const host = url.hostname.toLowerCase().replace(/\.$/, "");
  if (url.username || url.password || isBlockedAddress(host)) return false;
  if (url.port && !((url.protocol === "https:" && url.port === "443") || (url.protocol === "http:" && url.port === "80"))) return false;
  return allowedDomains.some((entry) => {
    const domain = entry.toLowerCase().replace(/\.$/, "");
    return !domain.startsWith("*.") && !isBlockedAddress(domain) && (host === domain || host.endsWith("." + domain));
  });
}

export function detectManualApprovalBarrier(text: string): string | null {
  const lower = text.toLowerCase();
  const barriers: Array<[string, string]> = [
    ["captcha", "CAPTCHA challenge requires manual completion."],
    ["password", "Password entry requires the user."],
    ["one-time code", "OTP entry requires the user."],
    ["otp", "OTP entry requires the user."],
    ["payment", "Payment actions require explicit user approval."],
    ["payout", "Payout actions require explicit user approval."],
    ["identity verification", "Identity verification requires the user."],
    ["account security", "Account-security changes require the user."],
    ["consent", "Consent must be provided by the user."],
    ["sign in", "Sign-in requires the user."],
    ["log in", "Login requires the user."],
  ];
  return barriers.find(([needle]) => lower.includes(needle))?.[1] ?? null;
}
