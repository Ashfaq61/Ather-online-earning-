import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import express from "express";
import pg from "pg";
import { validateResearchInput, validateLeadInput, scoreResearch, computeMargin, normalizePublicUrl, buildProductDraftFromResearch, buildOutreachDraft } from "../src/business/ResearchCrm.ts";
import { createBusinessOperationsRouter } from "../src/business/BusinessOperations.ts";

const goodResearch = { title: "Budget planner template", sourceUrl: "https://example.com/trends/planner?utm=1#x", capturedAt: "2026-12-01T00:00:00Z", trendEvidence: "Search interest chart shows steady growth over 12 months.", demandSignal: "HIGH", competitionLevel: "LOW", estCostCents: 100, estPriceCents: 900, countryAvailability: ["us", "pk"], fulfillmentEffort: "LOW", policyRisk: "LOW" };
const goodLead = { displayName: "Acme Studio", sourceUrl: "https://acme.example.com/contact", capturedAt: "2026-12-02T00:00:00Z", relevanceReason: "Publicly asks for planner templates on its blog.", contactChannel: "EMAIL", contactValue: "Hello@Acme.example.com", consentStatus: "PUBLIC_BUSINESS_CONTACT" };

test("urls: only public http(s), no credentials, normalized key", () => {
  assert.equal(normalizePublicUrl("http://localhost/x").ok, false);
  assert.equal(normalizePublicUrl("http://192.168.1.5/x").ok, false);
  assert.equal(normalizePublicUrl("https://u:p@example.com/").ok, false);
  assert.equal(normalizePublicUrl("ftp://example.com").ok, false);
  assert.equal(normalizePublicUrl("https://www.Example.com/a/#f").value.key, normalizePublicUrl("http://example.com/a").value.key);
});

test("research validation requires source, capture date and labels estimates", () => {
  const ok = validateResearchInput(goodResearch);
  assert.equal(ok.ok, true);
  assert.equal(ok.value.figuresAreEstimates, true);
  assert.equal(ok.value.marginPct, 88.89);
  assert.equal(validateResearchInput({ ...goodResearch, capturedAt: undefined }).ok, false);
  assert.equal(validateResearchInput({ ...goodResearch, capturedAt: "2999-01-01" }).ok, false);
  assert.equal(validateResearchInput({ ...goodResearch, sourceUrl: "" }).ok, false);
  assert.equal(validateResearchInput({ ...goodResearch, figuresAreEstimates: false }).ok, false);
  assert.equal(validateResearchInput({ ...goodResearch, provenance: "MADE_UP" }).ok, false);
  assert.equal(validateResearchInput({ ...goodResearch, countryAvailability: ["USA"] }).ok, false);
});

test("scoring is explainable and never credits missing evidence", () => {
  assert.equal(computeMargin(null, 500), null);
  const full = scoreResearch(validateResearchInput(goodResearch).value);
  assert.ok(full.score > 90);
  const empty = scoreResearch({ trendEvidence: "", demandSignal: "HIGH", competitionLevel: "UNKNOWN", marginPct: null, countryAvailability: [], fulfillmentEffort: "UNKNOWN", policyRisk: "UNKNOWN" });
  assert.equal(empty.score, 0);
  assert.ok(empty.breakdown.every((b) => b.reason.length > 0));
});

test("lead validation: relevance, consent, opt-out suppression, dedupe key", () => {
  const a = validateLeadInput(goodLead), b = validateLeadInput({ ...goodLead, displayName: "Other", contactValue: "hello@acme.example.com" });
  assert.equal(a.ok, true);
  assert.equal(a.value.dedupeKey, b.value.dedupeKey);
  assert.equal(validateLeadInput({ ...goodLead, relevanceReason: "x" }).ok, false);
  assert.equal(validateLeadInput({ ...goodLead, contactValue: "nope" }).ok, false);
  assert.equal(validateLeadInput({ ...goodLead, consentStatus: "OPTED_OUT" }).value.status, "SUPPRESSED");
});

test("drafts are labelled unsent and need price", () => {
  assert.equal(buildProductDraftFromResearch({ title: "T", source_url: "https://e.com", captured_at: new Date(), trend_evidence: "", est_price_cents: null, currency: "USD", country_availability: [], figures_are_estimates: true, competition_notes: "" }).ok, false);
  const o = buildOutreachDraft("PROPOSAL", { display_name: "A", company: "", relevance_reason: "reason", source_url: "https://e.com", contact_constraints: "" }, null);
  assert.match(o, /NOT SUBMITTED/);
});

test("migration 002 is additive only", async () => {
  const sql = await readFile(new URL("../sql/migrations/002_research_crm_pipeline.sql", import.meta.url), "utf8");
  assert.doesNotMatch(sql, /\b(DROP|DELETE|TRUNCATE|RENAME)\b/i);
  assert.doesNotMatch(sql, /ALTER\s+COLUMN/i);
  for (const m of sql.match(/CREATE (TABLE|INDEX)[^\n]*/g)) assert.match(m, /IF NOT EXISTS/);
  for (const m of sql.match(/ADD COLUMN[^\n]*/g)) assert.match(m, /IF NOT EXISTS/);
});

const dbUrl = process.env.TEST_DATABASE_URL;
test("DB integration: migrations idempotent, pipeline, dedupe, suppression", { skip: !dbUrl && "TEST_DATABASE_URL not set" }, async () => {
  const pool = new pg.Pool({ connectionString: dbUrl });
  const read = (f) => readFile(new URL(f, import.meta.url), "utf8");
  await pool.query(await read("../sql/schema.sql"));
  await pool.query(await read("../sql/migrations/001_business_operations.sql"));
  // pre-existing data must survive the new migration, applied twice
  const oldId = "00000000-0000-4000-8000-000000000001";
  await pool.query("INSERT INTO business_products (id,title,description,price_cents,status) VALUES ($1,'Legacy','Legacy product description of sufficient length',500,'DRAFT') ON CONFLICT DO NOTHING", [oldId]);
  const m2 = await read("../sql/migrations/002_research_crm_pipeline.sql");
  await pool.query(m2); await pool.query(m2);
  assert.equal((await pool.query("SELECT title FROM business_products WHERE id=$1", [oldId])).rows[0].title, "Legacy");

  const app = express(); app.use(express.json());
  app.use("/api/business", createBusinessOperationsRouter(pool, () => false));
  const server = app.listen(0); const base = `http://127.0.0.1:${server.address().port}/api/business`;
  const call = async (method, path, body) => { const r = await fetch(base + path, { method, headers: { "content-type": "application/json" }, body: body ? JSON.stringify(body) : undefined }); return { status: r.status, json: await r.json() }; };
  try {
    const uniq = `https://example.com/p/${Date.now()}`;
    const r1 = await call("POST", "/research", { ...goodResearch, sourceUrl: uniq });
    assert.equal(r1.status, 201);
    assert.equal((await call("POST", "/research", { ...goodResearch, sourceUrl: uniq + "/" })).status, 409);
    assert.equal((await call("POST", `/research/${r1.json.id}/convert`)).status, 409); // not approved yet
    assert.equal((await call("POST", `/research/${r1.json.id}/review`, { decision: "APPROVED" })).status, 200);
    const conv = await call("POST", `/research/${r1.json.id}/convert`);
    assert.equal(conv.status, 201); assert.equal(conv.json.published, false);
    assert.equal((await call("POST", `/research/${r1.json.id}/convert`)).status, 409);
    const prod = (await pool.query("SELECT status,research_id FROM business_products WHERE id=$1", [conv.json.productId])).rows[0];
    assert.equal(prod.status, "DRAFT"); assert.equal(prod.research_id, r1.json.id);

    const email = `lead${Date.now()}@acme.example.com`;
    const l1 = await call("POST", "/crm/leads", { ...goodLead, contactValue: email });
    assert.equal(l1.status, 201); assert.equal(l1.json.contacted, false);
    assert.equal((await call("POST", "/crm/leads", { ...goodLead, displayName: "Dup", contactValue: email.toUpperCase() })).status, 409);
    const d = await call("POST", `/crm/leads/${l1.json.id}/drafts`, { kind: "OUTREACH", productId: conv.json.productId });
    assert.equal(d.status, 201); assert.equal(d.json.sent, false);
    const opt = await call("PATCH", `/crm/leads/${l1.json.id}`, { consentStatus: "OPTED_OUT" });
    assert.equal(opt.json.lead.status, "SUPPRESSED");
    assert.equal((await call("PATCH", `/crm/leads/${l1.json.id}`, { status: "QUALIFIED" })).json.lead.status, "SUPPRESSED");
    assert.equal((await call("POST", `/crm/leads/${l1.json.id}/drafts`, {})).status, 409);
    assert.equal((await call("POST", `/crm/drafts/${d.json.id}/review`, { decision: "APPROVED_READY" })).status, 409);
    const audits = await pool.query("SELECT COUNT(*)::int c FROM audit_logs WHERE action IN ('RESEARCH_RECORDED','RESEARCH_CONVERTED_TO_PRODUCT_DRAFT','LEAD_CAPTURED','OUTREACH_DRAFT_CREATED')");
    assert.ok(audits.rows[0].c >= 4);
  } finally { server.close(); await pool.end(); }
});
