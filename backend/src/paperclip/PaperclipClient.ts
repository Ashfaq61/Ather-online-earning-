import { PaperclipAdapterType } from "./types.js";

export interface UpstreamPaperclipStatus {
  configured: boolean;
  reachable: boolean;
  baseUrlRedacted: string;
  upstreamVersion?: string;
  error?: string;
}

/**
 * Private authenticated HTTP client for an upstream self-hosted Paperclip control plane
 * (`github.com/paperclipai/paperclip`).
 * Never logs bearer tokens and never makes Firebase calls.
 */
export class PaperclipClient {
  private readonly baseUrl: string;
  private readonly apiToken: string;

  constructor(baseUrl: string, apiToken: string) {
    this.baseUrl = baseUrl.trim().replace(/\/+$/, "");
    this.apiToken = apiToken.trim();
  }

  isConfigured(): boolean {
    return Boolean(this.baseUrl && this.apiToken);
  }

  private assertValidPrivateUrl(): URL {
    const parsed = new URL(this.baseUrl);
    const isHttps = parsed.protocol === "https:";
    const isPrivateLoopback =
      parsed.protocol === "http:" &&
      (parsed.hostname === "127.0.0.1" || parsed.hostname === "localhost" || parsed.hostname === "paperclip");
    if (!isHttps && !isPrivateLoopback) {
      throw new Error("Upstream PAPERCLIP_BASE_URL must use HTTPS (or internal loopback/docker host).");
    }
    return parsed;
  }

  private async requestJson<T>(path: string, method: "GET" | "POST" | "PATCH", body?: unknown): Promise<T> {
    this.assertValidPrivateUrl();
    const res = await fetch(`${this.baseUrl}${path}`, {
      method,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${this.apiToken}`,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) {
      const txt = await res.text().catch(() => "");
      throw new Error(`Paperclip HTTP ${res.status}: ${txt.slice(0, 180)}`);
    }
    return (await res.json()) as T;
  }

  async checkHealth(): Promise<UpstreamPaperclipStatus> {
    if (!this.isConfigured()) {
      return {
        configured: false,
        reachable: false,
        baseUrlRedacted: "Not configured (local/Postgres bridge mode)",
      };
    }
    try {
      const parsed = this.assertValidPrivateUrl();
      const health = await this.requestJson<{ status?: string; version?: string }>("/api/health", "GET");
      return {
        configured: true,
        reachable: true,
        baseUrlRedacted: `${parsed.protocol}//${parsed.host}`,
        upstreamVersion: health.version || health.status || "connected",
      };
    } catch (err: unknown) {
      return {
        configured: true,
        reachable: false,
        baseUrlRedacted: "Configured (unreachable)",
        error: err instanceof Error ? err.message : "Health check failed",
      };
    }
  }

  async syncCompanyAndGoal(name: string, issuePrefix: string, budgetMonthlyCents: number): Promise<string | null> {
    if (!this.isConfigured()) return null;
    const created = await this.requestJson<{ id: string }>("/api/companies", "POST", {
      name,
      issuePrefix,
      budgetMonthlyCents,
    });
    return created.id;
  }

  async createUpstreamIssue(
    companyId: string,
    title: string,
    description: string,
    assigneeAgentId?: string | null
  ): Promise<string | null> {
    if (!this.isConfigured()) return null;
    const created = await this.requestJson<{ id: string }>(`/api/companies/${companyId}/issues`, "POST", {
      title,
      description,
      assigneeAgentId: assigneeAgentId || undefined,
    });
    return created.id;
  }

  async checkoutUpstreamIssue(issueId: string, agentId: string): Promise<boolean> {
    if (!this.isConfigured()) return false;
    await this.requestJson(`/api/issues/${issueId}/checkout`, "POST", {
      agentId,
      expectedStatuses: ["todo", "backlog"],
    });
    return true;
  }

  async invokeUpstreamHeartbeat(
    agentId: string,
    adapterType: PaperclipAdapterType,
    payload: Record<string, unknown>
  ): Promise<Record<string, unknown> | null> {
    if (!this.isConfigured()) return null;
    return await this.requestJson<Record<string, unknown>>(`/api/agents/${agentId}/heartbeat/invoke`, "POST", {
      adapterType,
      payload,
    });
  }
}
