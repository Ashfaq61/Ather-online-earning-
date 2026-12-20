export const ACTIVITY_ACCOUNTS = [
  "AETHER", "UPWORK", "FIVERR", "FREELANCER", "FLOWAI_GUIDES", "BRIGHTNEST_ENERGY",
] as const;
export const MARKETPLACE_PLATFORMS = ["UPWORK", "FIVERR", "FREELANCER"] as const;
export const WEBSITE_KEYS = ["FLOWAI_GUIDES", "BRIGHTNEST_ENERGY"] as const;
export const ACTIVITY_STATUSES = [
  "QUEUED", "RUNNING", "COMPLETED", "FAILED", "AWAITING_APPROVAL", "CANCELLED",
] as const;
export const EARNING_TYPES = [
  "EARNED", "PENDING", "AVAILABLE", "WITHDRAWN", "FEE", "ADJUSTMENT",
] as const;

export function isOneOf<T extends readonly string[]>(value: unknown, values: T): value is T[number] {
  return typeof value === "string" && (values as readonly string[]).includes(value);
}
export function boundedDays(value: unknown): number {
  const n = Number(value ?? 30);
  return Number.isInteger(n) && n >= 1 && n <= 90 ? n : 30;
}
export function safeText(value: unknown, max: number): string {
  return String(value ?? "").replace(/[\u0000-\u001f\u007f]/g, " ").trim().slice(0, max);
}
export function validAmount(value: unknown): number | null {
  const n = Number(value);
  return Number.isFinite(n) && n >= 0 && n <= 1_000_000_000 ? Math.round(n * 100) / 100 : null;
}
