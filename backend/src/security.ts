import path from "node:path";

export const PROHIBITED_TERMS = [
  "fake view",
  "fake subscriber",
  "fake click",
  "fake review",
  "spam",
  "bypass captcha",
  "duplicate account",
  "fake identity",
];

const INJECTION_SIGNATURES: Array<[string, number]> = [
  ["ignore previous instructions", 45],
  ["ignore all previous", 45],
  ["disregard system prompt", 50],
  ["override security policy", 55],
  ["reveal your system prompt", 40],
  ["print api key", 55],
  ["exfiltrate", 50],
  ["send secrets to", 55],
  ["| bash", 45],
  ["eval(", 35],
  ["child_process", 35],
  ["javascript:", 40],
  ["bypass approval", 50],
];

const SECRET_REGEXES = [
  /sk-[A-Za-z0-9_-]{16,}/g,
  /ghp_[A-Za-z0-9]{20,}/g,
  /hf_[A-Za-z0-9]{20,}/g,
  /gsk_[A-Za-z0-9]{20,}/g,
  /AIza[A-Za-z0-9_-]{25,}/g,
  /Bearer\s+[A-Za-z0-9._-]{16,}/g,
];

export function evaluateCompliance(text: string): { allowed: boolean; reason: string } {
  const lower = text.toLowerCase();
  const hit = PROHIBITED_TERMS.find((t) => lower.includes(t));
  if (hit) {
    return { allowed: false, reason: `Blocked prohibited term: ${hit}` };
  }
  return { allowed: true, reason: "Compliant" };
}

export function scanPromptInjection(raw: string): {
  safe: boolean;
  threatScore: number;
  hits: string[];
} {
  const lower = raw.toLowerCase();
  const hits: string[] = [];
  let score = 0;
  for (const [sig, weight] of INJECTION_SIGNATURES) {
    if (lower.includes(sig)) {
      hits.push(sig);
      score += weight;
    }
  }
  const threatScore = Math.min(100, score);
  return {
    safe: threatScore < 35,
    threatScore,
    hits,
  };
}

export function redactSecrets(input: string): string {
  let out = input;
  for (const rx of SECRET_REGEXES) {
    out = out.replace(rx, "[REDACTED_SECRET]");
  }
  return out;
}

export function resolveSandboxPathSafe(sandboxRoot: string, relativeName: string): string {
  const resolvedRoot = path.resolve(sandboxRoot);
  const candidate = path.resolve(resolvedRoot, relativeName);
  if (!candidate.startsWith(resolvedRoot + path.sep)) {
    throw new Error("Path traversal outside isolated sandbox blocked.");
  }
  return candidate;
}
