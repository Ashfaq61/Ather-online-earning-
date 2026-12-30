export type MarketplaceId = "upwork" | "fiverr" | "freelancer";
export type FreelanceAction =
  | "DISCOVER_JOBS"
  | "READ_CLIENT_MESSAGE"
  | "DRAFT_REPLY"
  | "DRAFT_PROPOSAL"
  | "SEND_ROUTINE_REPLY"
  | "SUBMIT_PROPOSAL"
  | "CHANGE_RATE"
  | "ACCEPT_CONTRACT"
  | "ACCEPT_MILESTONE"
  | "DELIVER_FILES"
  | "EDIT_PROFILE"
  | "WITHDRAW_FUNDS";

const USER_REPORTED_SESSION = {
  loginState: "USER_REPORTED_LOGGED_IN_NOT_VERIFIED",
  sessionLocation: "AETHER_DEVICE_BROWSER_USER_REPORTED",
};

export const MARKETPLACES = [
  {
    id: "upwork" as const,
    name: "Upwork",
    profileUrl: "https://www.upwork.com/freelancers/~018d4bfb427b19cdc",
    ...USER_REPORTED_SESSION,
  },
  {
    id: "fiverr" as const,
    name: "Fiverr",
    profileUrl: "https://www.fiverr.com/ishfaq35000",
    ...USER_REPORTED_SESSION,
  },
  {
    id: "freelancer" as const,
    name: "Freelancer.com",
    profileUrl: "https://www.freelancer.com/u/Ishfaq35000?sb=t",
    ...USER_REPORTED_SESSION,
  },
];

const HUMAN_APPROVAL_ACTIONS = new Set<FreelanceAction>([
  "SUBMIT_PROPOSAL",
  "CHANGE_RATE",
  "ACCEPT_CONTRACT",
  "ACCEPT_MILESTONE",
  "DELIVER_FILES",
  "EDIT_PROFILE",
  "WITHDRAW_FUNDS",
]);

const ACTIONS = new Set<FreelanceAction>([
  "DISCOVER_JOBS", "READ_CLIENT_MESSAGE", "DRAFT_REPLY", "DRAFT_PROPOSAL",
  "SEND_ROUTINE_REPLY", "SUBMIT_PROPOSAL", "CHANGE_RATE", "ACCEPT_CONTRACT",
  "ACCEPT_MILESTONE", "DELIVER_FILES", "EDIT_PROFILE", "WITHDRAW_FUNDS",
]);

export function isMarketplaceId(value: string): value is MarketplaceId {
  return MARKETPLACES.some((item) => item.id === value);
}

export function checkFreelanceAction(input: {
  marketplace: string;
  action: string;
  browserRuntimeEnabled: boolean;
}) {
  if (!isMarketplaceId(input.marketplace)) {
    return { allowed: false, reason: "Unsupported marketplace.", approvalRequired: true, execution: "BLOCKED" as const };
  }
  if (!ACTIONS.has(input.action as FreelanceAction)) {
    return { allowed: false, reason: "Unsupported action.", approvalRequired: true, execution: "BLOCKED" as const };
  }
  const action = input.action as FreelanceAction;
  const approvalRequired = HUMAN_APPROVAL_ACTIONS.has(action);
  if (!input.browserRuntimeEnabled) {
    return {
      allowed: false,
      reason: "Freelance browser runtime is not production-enabled. The action can be planned or drafted, but cannot be executed.",
      approvalRequired,
      execution: "BLOCKED_RUNTIME" as const,
    };
  }
  return {
    allowed: !approvalRequired,
    reason: approvalRequired
      ? "Human approval is required before this public profile change, external commitment or delivery."
      : "Permitted for the configured marketplace session, subject to platform terms and truthful profile data.",
    approvalRequired,
    execution: approvalRequired ? "WAITING_FOR_HUMAN_APPROVAL" as const : "ELIGIBLE" as const,
  };
}

export function marketplaceStatus(browserRuntimeEnabled: boolean) {
  return {
    browserRuntimeEnabled,
    executionEnabled: false,
    platforms: MARKETPLACES,
    supportedRoutineWork: [
      "Read public job listings and client messages",
      "Score job fit and prepare shortlists",
      "Draft truthful proposals and routine replies",
      "Audit profile completeness and prepare proposed profile edits",
      "Prepare project workspaces, tests and delivery checklists",
      "Track project status and verified earnings separately",
    ],
    approvalRequiredFor: [
      "Publishing profile edits or portfolio changes",
      "Submitting proposals or committing to a price/rate",
      "Accepting contracts or milestones",
      "External file delivery",
      "Withdrawals, refunds or paid services",
    ],
    neverAutomated: [
      "CAPTCHA or anti-bot bypass",
      "Fake reviews, experience, portfolio or credentials",
      "Password, OTP or recovery-code collection in the app database",
    ],
  };
}
