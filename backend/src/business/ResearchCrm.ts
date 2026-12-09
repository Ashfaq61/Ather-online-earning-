import { Router, Request, Response } from "express";
import { Pool } from "pg";
import crypto from "node:crypto";

type StopReader = () => boolean;
type Result<T> = { ok: true; value: T } | { ok: false; error: string };

const LEVELS = ["UNKNOWN", "LOW", "MEDIUM", "HIGH"] as const;
const PROVENANCE = ["MANUAL_ENTRY", "PUBLIC_SOURCE", "PROVIDER_API"] as const;
const CHANNELS = ["NONE", "EMAIL", "WEBSITE_FORM", "PLATFORM_MESSAGE", "OTHER"] as const;
const CONSENT = ["UNKNOWN", "PUBLIC_BUSINESS_CONTACT", "OPTED_IN", "OPTED_OUT"] as const;
const LEAD_STATUS = ["NEW", "QUALIFIED", "FOLLOW_UP", "WON", "LOST", "SUPPRESSED"] as const;

const text = (v: unknown, max: number) => String(v ?? "").trim().slice(0, max);
const pick = <T extends readonly string[]>(v: unknown, allowed: T, fallback: T[number]): T[number] | null => {
  if (v === undefined || v === null || v === "") return fallback;
  const s = String(v).toUpperCase();
  return (allowed as readonly string[]).includes(s) ? s : null;
};

/** Accept only public http(s) URLs: no credentials, no local/private hosts. Returns a normalized dedupe key. */
export function normalizePublicUrl(raw: string): Result<{ url: string; key: string }> {
  let u: URL;
  try { u = new URL(raw); } catch { return { ok: false, error: "Source URL must be a valid URL." }; }
  if (u.protocol !== "https:" && u.protocol !== "http:") return { ok: false, error: "Source URL must be http(s)." };
  if (u.username || u.password) return { ok: false, error: "Source URL must not embed credentials." };
  const h = u.hostname.toLowerCase();
  if (h === "localhost" || h.endsWith(".local") || h.endsWith(".internal") || !h.includes(".") ||
      /^(127\.|10\.|192\.168\.|169\.254\.|172\.(1[6-9]|2\d|3[01])\.|0\.)/.test(h) || h === "[::1]") {
    return { ok: false, error: "Source URL must be a public internet address." };
  }
  u.hash = "";
  const key = `${h.replace(/^www\./, "")}${u.pathname.replace(/\/+$/, "")}${u.search}`.toLowerCase();
  return { ok: true, value: { url: u.toString(), key } };
}

function parseCapturedAt(v: unknown): Result<string> {
  if (!v) return { ok: false, error: "capturedAt (when the source was observed) is required." };
  const d = new Date(String(v));
  if (Number.isNaN(d.getTime())) return { ok: false, error: "capturedAt is not a valid date." };
  if (d.getTime() > Date.now() + 5 * 60_000) return { ok: false, error: "capturedAt cannot be in the future." };
  return { ok: true, value: d.toISOString() };
}

export function computeMargin(costCents: number | null, priceCents: number | null): number | null {
  if (costCents === null || priceCents === null || priceCents <= 0) return null;
  return Math.round(((priceCents - costCents) / priceCents) * 10000) / 100;
}

export interface ScoreInput {
  trendEvidence: string; demandSignal: string; competitionLevel: string; marginPct: number | null;
  countryAvailability: string[]; fulfillmentEffort: string; policyRisk: string;
}
const WEIGHTS = { demand: 30, competition: 20, margin: 20, localization: 10, fulfillment: 10, policy: 10 };
const LOW_IS_GOOD: Record<string, number> = { LOW: 1, MEDIUM: 0.5, HIGH: 0 };

/** Deterministic, explainable score. Unknown inputs earn 0 and are called out; nothing is assumed. */
export function scoreResearch(i: ScoreInput) {
  const parts: Array<{ criterion: string; points: number; max: number; reason: string }> = [];
  const add = (criterion: string, frac: number | null, max: number, reason: string) =>
    parts.push({ criterion, points: Math.round((frac ?? 0) * max), max, reason });
  const hasEvidence = i.trendEvidence.trim().length >= 20;
  const dem = ({ LOW: 0.33, MEDIUM: 0.66, HIGH: 1 } as Record<string, number>)[i.demandSignal];
  add("demand", hasEvidence && dem ? dem : 0, WEIGHTS.demand,
    !hasEvidence ? "No recorded trend evidence: demand scored 0." : dem ? `Reviewer-rated demand ${i.demandSignal} based on recorded evidence.` : "Demand not rated: scored 0.");
  const comp = LOW_IS_GOOD[i.competitionLevel];
  add("competition", comp ?? 0, WEIGHTS.competition, comp === undefined ? "Competition unknown: scored 0." : `Competition ${i.competitionLevel}.`);
  const m = i.marginPct;
  add("margin", m === null ? 0 : Math.max(0, Math.min(1, m / 80)), WEIGHTS.margin,
    m === null ? "Cost or price missing: margin unknown, scored 0." : `Estimated margin ${m}% (full marks at 80%+).`);
  add("localization", i.countryAvailability.length ? 1 : 0, WEIGHTS.localization,
    i.countryAvailability.length ? `Availability recorded for ${i.countryAvailability.join(", ")}.` : "No country availability recorded: scored 0.");
  const ful = LOW_IS_GOOD[i.fulfillmentEffort];
  add("fulfillment", ful ?? 0, WEIGHTS.fulfillment, ful === undefined ? "Fulfillment effort unknown: scored 0." : `Fulfillment effort ${i.fulfillmentEffort}.`);
  const pol = LOW_IS_GOOD[i.policyRisk];
  add("policy", pol ?? 0, WEIGHTS.policy, pol === undefined ? "Policy risk unassessed: scored 0." : `Policy risk ${i.policyRisk}.`);
  return { score: parts.reduce((s, p) => s + p.points, 0), breakdown: parts };
}

export function validateResearchInput(b: Record<string, unknown>) {
  const title = text(b.title, 140);
  if (title.length < 4) return { ok: false as const, error: "Title must be at least 4 characters." };
  const url = normalizePublicUrl(String(b.sourceUrl ?? ""));
  if (!url.ok) return url;
  const cap = parseCapturedAt(b.capturedAt);
  if (!cap.ok) return cap;
  const provenance = pick(b.provenance, PROVENANCE, "MANUAL_ENTRY");
  const demand = pick(b.demandSignal, LEVELS, "UNKNOWN");
  const comp = pick(b.competitionLevel, LEVELS, "UNKNOWN");
  const ful = pick(b.fulfillmentEffort, LEVELS, "UNKNOWN");
  const pol = pick(b.policyRisk, LEVELS, "UNKNOWN");
  const conf = pick(b.confidence, ["LOW", "MEDIUM", "HIGH"] as const, "LOW");
  if (!provenance || !demand || !comp || !ful || !pol || !conf) return { ok: false as const, error: "Invalid enum value (provenance, demandSignal, competitionLevel, fulfillmentEffort, policyRisk or confidence)." };
  const money = (v: unknown, min: number, max: number) => {
    if (v === undefined || v === null || v === "") return null;
    const n = Number(v);
    return Number.isInteger(n) && n >= min && n <= max ? n : NaN;
  };
  const cost = money(b.estCostCents, 0, 1_000_000);
  const price = money(b.estPriceCents, 100, 1_000_000);
  if (Number.isNaN(cost) || Number.isNaN(price)) return { ok: false as const, error: "estCostCents (0-1,000,000) and estPriceCents (100-1,000,000) must be integer minor units." };
  const currency = text(b.currency ?? "USD", 3).toUpperCase();
  if (!/^[A-Z]{3}$/.test(currency)) return { ok: false as const, error: "Currency must be a three-letter code." };
  const figuresAreEstimates = b.figuresAreEstimates === false ? false : true;
  const estimateBasis = text(b.estimateBasis, 1000);
  if ((cost !== null || price !== null) && !figuresAreEstimates && !estimateBasis) return { ok: false as const, error: "Figures marked as not estimates need an estimateBasis (where the numbers came from)." };
  const countries = (Array.isArray(b.countryAvailability) ? b.countryAvailability : []).map((c) => String(c).toUpperCase().trim());
  if (countries.some((c) => !/^[A-Z]{2}$/.test(c))) return { ok: false as const, error: "countryAvailability must be ISO 3166 alpha-2 codes." };
  const trendEvidence = text(b.trendEvidence, 5000);
  const marginPct = computeMargin(cost, price);
  const s = scoreResearch({ trendEvidence, demandSignal: demand, competitionLevel: comp, marginPct, countryAvailability: countries, fulfillmentEffort: ful, policyRisk: pol });
  return {
    ok: true as const,
    value: {
      title, sourceUrl: url.value.url, sourceUrlKey: url.value.key, sourceName: text(b.sourceName, 160),
      capturedAt: cap.value, trendEvidence, demandSignal: demand, competitionLevel: comp,
      competitionNotes: text(b.competitionNotes, 3000), estCostCents: cost, estPriceCents: price, currency,
      marginPct, figuresAreEstimates, estimateBasis, countryAvailability: [...new Set(countries)],
      fulfillmentEffort: ful, policyRisk: pol, confidence: conf, provenance,
      provenanceDetail: text(b.provenanceDetail, 1000), score: s.score, scoreBreakdown: s.breakdown,
    },
  };
}

export function leadDedupeKey(v: { contactValue: string; sourceUrlKey: string; displayName: string }): string {
  const basis = v.contactValue ? `contact:${v.contactValue.toLowerCase().trim()}` : `src:${v.sourceUrlKey}|${v.displayName.toLowerCase().replace(/\s+/g, " ")}`;
  return crypto.createHash("sha256").update(basis).digest("hex");
}

export function validateLeadInput(b: Record<string, unknown>) {
  const displayName = text(b.displayName, 160);
  const relevanceReason = text(b.relevanceReason, 2000);
  if (displayName.length < 2) return { ok: false as const, error: "displayName is required." };
  if (relevanceReason.length < 15) return { ok: false as const, error: "relevanceReason (why this is a real, relevant buyer) must be at least 15 characters." };
  const url = normalizePublicUrl(String(b.sourceUrl ?? ""));
  if (!url.ok) return url;
  const cap = parseCapturedAt(b.capturedAt);
  if (!cap.ok) return cap;
  const relevance = pick(b.relevance, ["LOW", "MEDIUM", "HIGH"] as const, "MEDIUM");
  const channel = pick(b.contactChannel, CHANNELS, "NONE");
  let consent = pick(b.consentStatus, CONSENT, "UNKNOWN");
  if (!relevance || !channel || !consent) return { ok: false as const, error: "Invalid relevance, contactChannel or consentStatus." };
  const contactValue = text(b.contactValue, 254);
  if (channel === "EMAIL" && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(contactValue)) return { ok: false as const, error: "A valid email is required for the EMAIL channel." };
  if (channel !== "NONE" && !contactValue) return { ok: false as const, error: "contactValue is required when a contact channel is set." };
  let followUpAt: string | null = null;
  if (b.followUpAt) {
    const d = new Date(String(b.followUpAt));
    if (Number.isNaN(d.getTime())) return { ok: false as const, error: "Invalid followUpAt date." };
    followUpAt = d.toISOString();
  }
  const status = consent === "OPTED_OUT" ? "SUPPRESSED" : "NEW";
  return {
    ok: true as const,
    value: {
      displayName, company: text(b.company, 160), sourceUrl: url.value.url, sourceType: text(b.sourceType ?? "PUBLIC_WEB", 60) || "PUBLIC_WEB",
      capturedAt: cap.value, relevanceReason, relevance, contactChannel: channel, contactValue, consentStatus: consent,
      contactConstraints: text(b.contactConstraints, 1000), status, followUpAt, notes: text(b.notes, 3000),
      dedupeKey: leadDedupeKey({ contactValue, sourceUrlKey: url.value.key, displayName }),
    },
  };
}

export function buildProductDraftFromResearch(r: { title: string; source_url: string; captured_at: Date | string; trend_evidence: string; est_price_cents: number | null; currency: string; country_availability: string[]; figures_are_estimates: boolean; competition_notes: string }) {
  if (r.est_price_cents === null) return { ok: false as const, error: "Research record has no estimated price; add one before converting." };
  const captured = new Date(r.captured_at).toISOString().slice(0, 10);
  const description = [
    `DRAFT listing copy for "${r.title}" - written for owner review; not published.`,
    `Research basis: ${r.source_url} (observed ${captured}).`,
    r.trend_evidence ? `Evidence recorded: ${r.trend_evidence}` : "",
    r.competition_notes ? `Competition notes: ${r.competition_notes}` : "",
    r.country_availability.length ? `Target countries: ${r.country_availability.join(", ")}.` : "",
    r.figures_are_estimates ? "Price is an estimate from research and must be confirmed by the owner." : "",
  ].filter(Boolean).join("\n\n");
  return {
    ok: true as const,
    value: {
      title: r.title.slice(0, 120), description: description.slice(0, 12000), priceCents: r.est_price_cents, currency: r.currency,
      licenseTerms: "", // owner must set before approval/publication
      assetChecklist: [
        { item: "Product files/assets prepared", done: false }, { item: "Cover image and preview", done: false },
        { item: "Listing copy reviewed by owner", done: false }, { item: "License terms chosen", done: false },
        { item: "Policy/compliance check of the target marketplace", done: false },
      ],
    },
  };
}

export function buildOutreachDraft(kind: "OUTREACH" | "PROPOSAL", lead: { display_name: string; company: string; relevance_reason: string; source_url: string; contact_constraints: string }, product: { title: string; price_cents: number; currency: string } | null) {
  const offer = product ? `${product.title} (draft price ${(product.price_cents / 100).toFixed(2)} ${product.currency}, subject to owner confirmation)` : "[owner to choose offer]";
  const greeting = `Hello ${lead.display_name}${lead.company ? ` at ${lead.company}` : ""},`;
  const why = `I'm reaching out because ${lead.relevance_reason} (source: ${lead.source_url}).`;
  const body = kind === "OUTREACH"
    ? `${greeting}\n\n${why}\n\nI thought ${offer} might be relevant. If it isn't, just say so and I won't follow up.\n\n[owner to review and edit - DRAFT, NOT SENT]`
    : `${greeting}\n\nProposal draft: ${offer}.\n\nScope: [owner to define]\nTerms: [owner to define]\n\nBasis for this proposal: ${lead.relevance_reason}\n\n[owner to review - DRAFT, NOT SUBMITTED; proposals require explicit owner approval]`;
  return lead.contact_constraints ? `${body}\n\nContact constraints on file: ${lead.contact_constraints}` : body;
}

export function createResearchCrmRouter(pool: Pool | null, isEmergencyStopped: StopReader) {
  const router = Router();
  const requireDatabase = (_q: Request, res: Response, next: () => void) => {
    if (!pool) { res.status(503).json({ error: "Business database is not configured." }); return; }
    next();
  };
  const stopWrites = (_q: Request, res: Response, next: () => void) => {
    if (isEmergencyStopped()) { res.status(423).json({ error: "AETHER emergency stop is active." }); return; }
    next();
  };
  const audit = (db: { query: Pool["query"] }, actor: string, action: string, target: string, result: string, details: string) =>
    db.query("INSERT INTO audit_logs (id,actor,action,target,policy_result,details) VALUES ($1,$2,$3,$4,$5,$6)", [crypto.randomUUID(), actor, action, target, result, details]);
  const guard = (fn: (req: Request, res: Response) => Promise<void>) => (req: Request, res: Response) =>
    fn(req, res).catch((e) => { console.error("business research/crm error", e?.message); if (!res.headersSent) res.status(500).json({ error: "Internal error." }); });
  const isUuid = (s: string) => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(s);
  const requireUuid = (req: Request, res: Response, next: () => void) => {
    if (!isUuid(String(req.params.id))) { res.status(400).json({ error: "Invalid id." }); return; }
    next();
  };

  // Integration status: no provider is connected; research ingestion is manual/public-source only.
  router.get("/integrations", (_req, res) => {
    const configured = (k: string) => Boolean(process.env[k]);
    res.json({
      providers: [
        { id: "search_data_provider", status: configured("AETHER_RESEARCH_PROVIDER_API_KEY") ? "CREDENTIAL_PRESENT_UNVERIFIED" : "CONFIGURATION_REQUIRED", requires: ["AETHER_RESEARCH_PROVIDER_API_KEY"], note: "Automated research ingestion is not implemented; records are entered with a source URL and capture date." },
        { id: "gumroad", status: "DISCONNECTED", requires: ["Gumroad OAuth app", "webhook signing secret"], note: "No publication or order verification." },
        { id: "social_publishing", status: "DISCONNECTED", requires: ["Per-platform OAuth app and approved posting scopes"], note: "No posting; drafts only." },
      ],
      outboundActions: "NONE: this API never sends messages, submits proposals or publishes listings.",
    });
  });

  router.get("/research", requireDatabase, guard(async (req, res) => {
    const status = req.query.status ? String(req.query.status).toUpperCase() : null;
    const r = await pool!.query(
      `SELECT id,title,source_url,source_name,captured_at,trend_evidence,demand_signal,competition_level,competition_notes,est_cost_cents,est_price_cents,currency,margin_pct,figures_are_estimates,estimate_basis,country_availability,fulfillment_effort,policy_risk,confidence,status,provenance,provenance_detail,score,score_breakdown,product_id,reviewed_at,review_note,created_at FROM research_records WHERE ($1::text IS NULL OR status=$1) ORDER BY score DESC NULLS LAST, created_at DESC LIMIT 200`, [status]);
    res.json({ research: r.rows });
  }));

  router.post("/research", requireDatabase, stopWrites, guard(async (req, res) => {
    const p = validateResearchInput(req.body ?? {});
    if (!p.ok) { res.status(400).json({ error: p.error }); return; }
    const v = p.value;
    const id = crypto.randomUUID();
    const ins = await pool!.query(
      `INSERT INTO research_records (id,title,source_url,source_url_key,source_name,captured_at,trend_evidence,demand_signal,competition_level,competition_notes,est_cost_cents,est_price_cents,currency,margin_pct,figures_are_estimates,estimate_basis,country_availability,fulfillment_effort,policy_risk,confidence,provenance,provenance_detail,score,score_breakdown)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21,$22,$23,$24) ON CONFLICT (source_url_key) DO NOTHING RETURNING id`,
      [id, v.title, v.sourceUrl, v.sourceUrlKey, v.sourceName, v.capturedAt, v.trendEvidence, v.demandSignal, v.competitionLevel, v.competitionNotes, v.estCostCents, v.estPriceCents, v.currency, v.marginPct, v.figuresAreEstimates, v.estimateBasis, v.countryAvailability, v.fulfillmentEffort, v.policyRisk, v.confidence, v.provenance, v.provenanceDetail, v.score, JSON.stringify(v.scoreBreakdown)]);
    if (!ins.rowCount) {
      const ex = await pool!.query("SELECT id FROM research_records WHERE source_url_key=$1", [v.sourceUrlKey]);
      res.status(409).json({ error: "A research record for this source URL already exists.", existingId: ex.rows[0]?.id ?? null });
      return;
    }
    await audit(pool!, "AETHER_API", "RESEARCH_RECORDED", id, "ALLOWED", `Research saved as NEW from ${v.provenance}; source ${v.sourceUrl} observed ${v.capturedAt}. Figures are ${v.figuresAreEstimates ? "estimates" : "sourced"}.`);
    res.status(201).json({ id, status: "NEW", score: v.score, scoreBreakdown: v.scoreBreakdown, marginPct: v.marginPct, figuresAreEstimates: v.figuresAreEstimates });
  }));

  router.post("/research/:id/review", requireDatabase, stopWrites, requireUuid, guard(async (req, res) => {
    const decision = String(req.body?.decision ?? "").toUpperCase();
    if (decision !== "APPROVED" && decision !== "REJECTED") { res.status(400).json({ error: "decision must be APPROVED or REJECTED." }); return; }
    const note = text(req.body?.note, 1000);
    const r = await pool!.query("UPDATE research_records SET status=$2, review_note=$3, reviewed_at=NOW(), updated_at=NOW() WHERE id=$1 AND status='NEW' RETURNING id,status", [String(req.params.id), decision, note]);
    if (!r.rowCount) { res.status(409).json({ error: "Research record not found or already reviewed." }); return; }
    await audit(pool!, "OWNER", `RESEARCH_${decision}`, String(req.params.id), "ALLOWED", note || "Reviewed without note.");
    res.json({ research: r.rows[0] });
  }));

  router.post("/research/:id/convert", requireDatabase, stopWrites, requireUuid, guard(async (req, res) => {
    const client = await pool!.connect();
    try {
      await client.query("BEGIN");
      const found = await client.query("SELECT * FROM research_records WHERE id=$1 FOR UPDATE", [String(req.params.id)]);
      const rec = found.rows[0];
      if (!rec) { await client.query("ROLLBACK"); res.status(404).json({ error: "Research record not found." }); return; }
      if (rec.status !== "APPROVED") { await client.query("ROLLBACK"); res.status(409).json({ error: "Only APPROVED research can be converted to a product draft." }); return; }
      const d = buildProductDraftFromResearch(rec);
      if (!d.ok) { await client.query("ROLLBACK"); res.status(422).json({ error: d.error }); return; }
      const pid = crypto.randomUUID();
      const v = d.value;
      await client.query("INSERT INTO business_products (id,title,description,price_cents,currency,status,research_id,license_terms,asset_checklist) VALUES ($1,$2,$3,$4,$5,'DRAFT',$6,$7,$8)", [pid, v.title, v.description, v.priceCents, v.currency, rec.id, v.licenseTerms, JSON.stringify(v.assetChecklist)]);
      await client.query("UPDATE research_records SET status='CONVERTED', product_id=$2, updated_at=NOW() WHERE id=$1", [rec.id, pid]);
      await audit(client, "AETHER_API", "RESEARCH_CONVERTED_TO_PRODUCT_DRAFT", pid, "ALLOWED", `Product DRAFT created from approved research ${rec.id}; nothing was published.`);
      await client.query("COMMIT");
      res.status(201).json({ productId: pid, status: "DRAFT", published: false, assetChecklist: v.assetChecklist });
    } catch (e) { await client.query("ROLLBACK").catch(() => {}); throw e; } finally { client.release(); }
  }));

  router.get("/crm/leads", requireDatabase, guard(async (req, res) => {
    const status = req.query.status ? String(req.query.status).toUpperCase() : null;
    const r = await pool!.query(
      `SELECT id,display_name,company,source_url,source_type,captured_at,relevance_reason,relevance,contact_channel,contact_value,consent_status,contact_constraints,status,follow_up_at,notes,created_at FROM buyer_leads WHERE ($1::text IS NULL OR status=$1) ORDER BY follow_up_at ASC NULLS LAST, created_at DESC LIMIT 200`, [status]);
    res.json({ leads: r.rows });
  }));

  router.post("/crm/leads", requireDatabase, stopWrites, guard(async (req, res) => {
    const p = validateLeadInput(req.body ?? {});
    if (!p.ok) { res.status(400).json({ error: p.error }); return; }
    const v = p.value;
    const id = crypto.randomUUID();
    const ins = await pool!.query(
      `INSERT INTO buyer_leads (id,display_name,company,source_url,source_type,captured_at,relevance_reason,relevance,contact_channel,contact_value,consent_status,contact_constraints,status,follow_up_at,notes,dedupe_key)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16) ON CONFLICT (dedupe_key) DO NOTHING RETURNING id`,
      [id, v.displayName, v.company, v.sourceUrl, v.sourceType, v.capturedAt, v.relevanceReason, v.relevance, v.contactChannel, v.contactValue, v.consentStatus, v.contactConstraints, v.status, v.followUpAt, v.notes, v.dedupeKey]);
    if (!ins.rowCount) {
      const ex = await pool!.query("SELECT id FROM buyer_leads WHERE dedupe_key=$1", [v.dedupeKey]);
      res.status(409).json({ error: "This lead already exists.", existingId: ex.rows[0]?.id ?? null });
      return;
    }
    await audit(pool!, "AETHER_API", "LEAD_CAPTURED", id, "ALLOWED", `Lead recorded from ${v.sourceUrl} (observed ${v.capturedAt}); status ${v.status}; no contact was made.`);
    res.status(201).json({ id, status: v.status, contacted: false });
  }));

  router.patch("/crm/leads/:id", requireDatabase, stopWrites, requireUuid, guard(async (req, res) => {
    const b = req.body ?? {};
    const status = b.status === undefined ? null : pick(b.status, LEAD_STATUS, "NEW");
    const consent = b.consentStatus === undefined ? null : pick(b.consentStatus, CONSENT, "UNKNOWN");
    if (status === undefined || (b.status !== undefined && !status) || (b.consentStatus !== undefined && !consent)) { res.status(400).json({ error: "Invalid status or consentStatus." }); return; }
    let followUp: string | null = null;
    if (b.followUpAt) { const d = new Date(String(b.followUpAt)); if (Number.isNaN(d.getTime())) { res.status(400).json({ error: "Invalid followUpAt date." }); return; } followUp = d.toISOString(); }
    // Opt-out always suppresses, and a suppressed lead cannot be revived by a status patch.
    const forceSuppress = consent === "OPTED_OUT";
    const r = await pool!.query(
      `UPDATE buyer_leads SET
         consent_status=COALESCE($3,consent_status),
         status=CASE WHEN $4 THEN 'SUPPRESSED' WHEN status='SUPPRESSED' OR consent_status='OPTED_OUT' THEN status ELSE COALESCE($2,status) END,
         follow_up_at=COALESCE($5::timestamptz,follow_up_at),
         notes=COALESCE($6,notes), contact_constraints=COALESCE($7,contact_constraints), updated_at=NOW()
       WHERE id=$1 RETURNING id,status,consent_status,follow_up_at`,
      [String(req.params.id), status, consent, forceSuppress, followUp, b.notes === undefined ? null : text(b.notes, 3000), b.contactConstraints === undefined ? null : text(b.contactConstraints, 1000)]);
    if (!r.rowCount) { res.status(404).json({ error: "Lead not found." }); return; }
    await audit(pool!, "OWNER", "LEAD_UPDATED", String(req.params.id), "ALLOWED", `Lead updated; status now ${r.rows[0].status}, consent ${r.rows[0].consent_status}.`);
    res.json({ lead: r.rows[0] });
  }));

  router.post("/crm/leads/:id/drafts", requireDatabase, stopWrites, requireUuid, guard(async (req, res) => {
    const kind = String(req.body?.kind ?? "OUTREACH").toUpperCase();
    if (kind !== "OUTREACH" && kind !== "PROPOSAL") { res.status(400).json({ error: "kind must be OUTREACH or PROPOSAL." }); return; }
    const lead = (await pool!.query("SELECT display_name,company,relevance_reason,source_url,contact_constraints,status,consent_status FROM buyer_leads WHERE id=$1", [String(req.params.id)])).rows[0];
    if (!lead) { res.status(404).json({ error: "Lead not found." }); return; }
    if (lead.status === "SUPPRESSED" || lead.consent_status === "OPTED_OUT") { res.status(409).json({ error: "Lead is suppressed or opted out; no drafts allowed." }); return; }
    let product = null;
    const productId = req.body?.productId ? String(req.body.productId) : null;
    if (productId) {
      if (!isUuid(productId)) { res.status(400).json({ error: "Invalid productId." }); return; }
      product = (await pool!.query("SELECT title,price_cents,currency FROM business_products WHERE id=$1", [productId])).rows[0];
      if (!product) { res.status(404).json({ error: "Product not found." }); return; }
    }
    const body = buildOutreachDraft(kind, lead, product);
    const id = crypto.randomUUID();
    await pool!.query("INSERT INTO outreach_drafts (id,lead_id,product_id,kind,body,status) VALUES ($1,$2,$3,$4,$5,'DRAFT')", [id, String(req.params.id), productId, kind, body]);
    await audit(pool!, "AETHER_API", `${kind}_DRAFT_CREATED`, id, "ALLOWED", "Draft saved for owner review; nothing was sent or submitted.");
    res.status(201).json({ id, kind, status: "DRAFT", body, sent: false });
  }));

  router.get("/crm/drafts", requireDatabase, guard(async (_req, res) => {
    const r = await pool!.query("SELECT id,lead_id,product_id,kind,body,status,created_at FROM outreach_drafts ORDER BY created_at DESC LIMIT 200");
    res.json({ drafts: r.rows });
  }));

  router.post("/crm/drafts/:id/review", requireDatabase, stopWrites, requireUuid, guard(async (req, res) => {
    const decision = String(req.body?.decision ?? "").toUpperCase();
    if (decision !== "APPROVED_READY" && decision !== "REJECTED") { res.status(400).json({ error: "decision must be APPROVED_READY or REJECTED." }); return; }
    const r = await pool!.query(
      `UPDATE outreach_drafts d SET status=$2, updated_at=NOW() FROM buyer_leads l WHERE d.id=$1 AND d.status='DRAFT' AND l.id=d.lead_id AND ($2='REJECTED' OR (l.status<>'SUPPRESSED' AND l.consent_status<>'OPTED_OUT')) RETURNING d.id,d.status,d.kind`, [String(req.params.id), decision]);
    if (!r.rowCount) { res.status(409).json({ error: "Draft not found, already reviewed, or lead is suppressed." }); return; }
    await audit(pool!, "OWNER", `DRAFT_${decision}`, String(req.params.id), "ALLOWED", "Review recorded. Approval does not send or submit anything; delivery is manual by the owner.");
    res.json({ draft: r.rows[0], sent: false, message: "Marked for owner action. AETHER does not send messages or submit proposals." });
  }));

  return router;
}
