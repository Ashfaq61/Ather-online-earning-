export type PaperclipAdapterType =
  | "OPENROUTER_WORKER"
  | "GROQ_WORKER"
  | "HF_WORKER"
  | "OLLAMA_LOCAL"
  | "PLAYWRIGHT_BROWSER"
  | "CLAUDE_CODE_CLI"
  | "CODEX_CLI"
  | "HTTP_WEBHOOK";

export type PaperclipIssueStatus =
  | "BACKLOG"
  | "TODO"
  | "IN_PROGRESS"
  | "AWAITING_APPROVAL"
  | "DONE"
  | "BLOCKED";

export interface PaperclipCompany {
  id: string;
  name: string;
  issuePrefix: string;
  budgetMonthlyCents: number;
  spentMonthlyCents: number;
  upstreamCompanyId?: string;
}

export interface PaperclipAgentNode {
  id: string;
  companyId: string;
  name: string;
  role: string;
  department: string;
  reportsToId: string | null;
  adapterType: PaperclipAdapterType;
  modelProvider: string;
  modelId: string;
  permissions: string[];
  budgetMonthlyCents: number;
  spentMonthlyCents: number;
  status: "ACTIVE" | "IDLE" | "PAUSED_BUDGET" | "PAUSED_ESTOP";
  lastHeartbeatAt: string | null;
}

export interface PaperclipGoal {
  id: string;
  companyId: string;
  title: string;
  description: string;
  department: string;
  status: "ACTIVE" | "COMPLETED" | "PAUSED";
}

export interface PaperclipIssue {
  id: string;
  companyId: string;
  goalId: string | null;
  identifier: string;
  title: string;
  description: string;
  department: string;
  workflowType:
    | "EARNING_RESEARCH"
    | "BROWSER_AUTOMATION"
    | "ANDROID_AUTOMATION"
    | "AI_SOFTWARE_DEV"
    | "DIGITAL_PRODUCT"
    | "CUSTOMER_ACQUISITION"
    | "FINANCIAL_REPORTING";
  assigneeAgentId: string | null;
  checkedOutByAgentId: string | null;
  status: PaperclipIssueStatus;
  priority: "HIGH" | "MEDIUM" | "LOW";
  requiresApproval: boolean;
  verificationEvidence: string;
  updatedAt: string;
}

export interface PaperclipHeartbeatRun {
  id: string;
  agentId: string;
  issueId: string | null;
  adapterType: PaperclipAdapterType;
  status: "COMPLETED" | "BLOCKED_BUDGET" | "BLOCKED_APPROVAL" | "BLOCKED_POLICY" | "FAILED";
  costCents: number;
  summary: string;
  startedAt: string;
  finishedAt: string;
}
