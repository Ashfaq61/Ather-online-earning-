import crypto from "node:crypto";

export interface EuropeTrendSignal {
  region: string;
  query: string;
  url: string;
  publishedAt: string;
}

const REGIONS = [
  { code: "GB", name: "United Kingdom" },
  { code: "DE", name: "Germany" },
  { code: "FR", name: "France" },
  { code: "NL", name: "Netherlands" },
  { code: "ES", name: "Spain" },
  { code: "IT", name: "Italy" },
  { code: "IE", name: "Ireland" },
];

const RELEVANT_QUERY = /\b(ai|artificial intelligence|small business|business|e-?commerce|online shop|website|web design|marketing|productivity|freelanc|creator|automation|software|solar|energy|home energy|digital|design|remote work)\b/i;

function decodeXml(value: string): string {
  return value
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .trim();
}

function readTag(block: string, tag: string): string {
  const match = block.match(new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)</${tag}>`, "i"));
  return match ? decodeXml(match[1]) : "";
}

export function parseGoogleTrendsRss(xml: string, region: string): EuropeTrendSignal[] {
  const items = xml.match(/<item(?:\\s[^>]*)?>[\\s\\S]*?<\\/item>/gi) ?? [];
  return items.flatMap((item) => {
    const query = readTag(item, "title");
    const url = readTag(item, "link");
    const publishedAt = readTag(item, "pubDate");
    if (!query || !url || !/^https:\/\//i.test(url) || !RELEVANT_QUERY.test(query)) return [];
    return [{ region, query, url, publishedAt }];
  });
}

export async function collectEuropeTrendSignals(
  fetcher: typeof fetch = fetch,
): Promise<{ signals: EuropeTrendSignal[]; failedRegions: string[] }> {
  const results = await Promise.all(REGIONS.map(async ({ code, name }) => {
    try {
      const response = await fetcher(`https://trends.google.com/trending/rss?geo=${code}`, {
        headers: { "user-agent": "AETHER-Studio-EuropeTrendMonitor/1.0" },
        signal: AbortSignal.timeout(12000),
      });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const xml = await response.text();
      return { name, signals: parseGoogleTrendsRss(xml, name), failed: false };
    } catch {
      return { name, signals: [] as EuropeTrendSignal[], failed: true };
    }
  }));

  const signals = results.flatMap((result) => result.signals).slice(0, 35);
  const failedRegions = results.filter((result) => result.failed).map((result) => result.name);
  return { signals, failedRegions };
}

/**
 * Collects public trend signals and queues a research brief for the existing bounded CEO worker.
 * It never publishes content, contacts people, spends money or changes monetization settings.
 */
export async function runEuropeTrendResearch(
  pool: { query: (sql: string, params?: unknown[]) => Promise<{ rows: Array<Record<string, unknown>> }> } | null,
  fetcher: typeof fetch = fetch,
  now = new Date(),
): Promise<{ queued: boolean; duplicate?: boolean; signalCount: number; failedRegions: string[] }> {
  if (!pool) return { queued: false, signalCount: 0, failedRegions: REGIONS.map((region) => region.name) };

  const { signals, failedRegions } = await collectEuropeTrendSignals(fetcher);
  const dateParts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Europe/Brussels", year: "numeric", month: "2-digit", day: "2-digit",
  }).formatToParts(now);
  const datePart = (type: string) => dateParts.find((part) => part.type === type)?.value ?? "00";
  const day = `${datePart("year")}-${datePart("month")}-${datePart("day")}`;
  const title = `AETHER Europe trend research ${day}`;

  if (signals.length === 0) {
    await pool.query(
      "INSERT INTO audit_logs (id, actor, action, target, policy_result, details) VALUES ($1, 'EuropeTrendMonitor', 'EU_TRENDS_EMPTY', $2, 'ALLOWED', $3)",
      [crypto.randomUUID(), `EU:${day}`, `No relevant trends collected. Failed regions: ${failedRegions.join(", ") || "none"}.`],
    );
    return { queued: false, signalCount: 0, failedRegions };
  }

  const existing = await pool.query("SELECT id FROM tasks WHERE title = $1 LIMIT 1", [title]);
  if (existing.rows.length > 0) {
    return { queued: false, duplicate: true, signalCount: signals.length, failedRegions };
  }

  const evidence = signals.map((signal) =>
    `- [${signal.region}] ${signal.query} | ${signal.publishedAt || "publication time unavailable"} | ${signal.url}`
  ).join("\\n");
  const description = [
    "Research the following current Google Trends RSS signals for the AETHER Studio website and its FlowAI Guides / BrightNest Energy content sites.",
    "Treat each item as a trend signal, not proof of search volume or customer demand. Verify relevance, freshness, source quality and country fit.",
    "Produce up to five original, useful content opportunities with audience, search intent, outline, source links, country/language, and a factuality checklist.",
    "Do not copy source content, generate thin doorway pages, fabricate statistics, promise rankings or earnings, publish pages, send outreach, spend money, or change ad/payment settings. Leave publishing as a human-approved task.",
    `Collected at: ${now.toISOString()}`,
    `Regions with feed failures: ${failedRegions.join(", ") || "none"}`,
    "Trend evidence:",
    evidence,
  ].join("\\n\\n");

  await pool.query(
    "INSERT INTO tasks (id, title, description, department, status, priority, requires_approval, approval_category) VALUES ($1, $2, $3, 'RESEARCH', 'QUEUED', 2, FALSE, 'NONE')",
    [crypto.randomUUID(), title, description],
  );
  await pool.query(
    "INSERT INTO audit_logs (id, actor, action, target, policy_result, details) VALUES ($1, 'EuropeTrendMonitor', 'EU_TRENDS_QUEUED', $2, 'ALLOWED', $3)",
    [crypto.randomUUID(), `EU:${day}`, `Queued ${signals.length} relevant trend signals; failed regions: ${failedRegions.join(", ") || "none"}.`],
  );
  return { queued: true, signalCount: signals.length, failedRegions };
}
