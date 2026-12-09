import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync, existsSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { handleLead, validateLead, toBackendLead, rateLimited } from "../functions/api/lead.js";

const read = (f) => readFileSync(new URL(`../store/${f}`, import.meta.url), "utf8");
const catalog = JSON.parse(read("products.json"));

// Published values on the live site before this change (issue #12 requires they stay identical).
const PUBLISHED = {
  "website-starter": [9, "https://aetherstudio1.gumroad.com/l/wmaeq"],
  "whatsapp-catalog": [7, "https://aetherstudio1.gumroad.com/l/njksvq"],
  "content-kit": [5, "https://aetherstudio1.gumroad.com/l/doumz"],
  "invoice-tracker": [6, "https://aetherstudio1.gumroad.com/l/xpdtpi"],
  "ai-prompts": [5, "https://aetherstudio1.gumroad.com/l/qclzl"],
  "freelance-forms": [8, "https://aetherstudio1.gumroad.com/l/ruffcdu"],
  "brand-starter": [7, "https://aetherstudio1.gumroad.com/l/abnhqz"],
};

test("catalog has exactly the seven published products with unchanged prices and Gumroad URLs", () => {
  assert.equal(catalog.products.length, 7);
  for (const p of catalog.products) {
    assert.deepEqual([p.price, p.gumroadUrl], PUBLISHED[p.id], p.id);
    assert.ok(read("index.html").includes(`href="${p.gumroadUrl}" target="_blank" rel="noopener noreferrer">Buy now on Gumroad`), `index link ${p.id}`);
    const page = read(`products/${p.slug}.html`);
    assert.ok(page.includes(`href="${p.gumroadUrl}"`));
    assert.ok(page.includes(`US$${p.price}`));
  }
});

test("index still contains existing services, resources and legal links", () => {
  const h = read("index.html");
  for (const s of ["One-page business website", "WhatsApp catalog setup", "30-post content kit", "Urdu / English transcription", "privacy.html", "terms.html", "about.html", "contact.html", "guides/", "tools/business-pricing-calculator.html", "JazzCash", "Payoneer"]) assert.ok(h.includes(s), s);
  assert.ok(h.includes("assets/storefront.js"));
  assert.equal((h.match(/data-product /g) || []).length, 7);
});

test("generated pages are up to date and fake social proof is absent", () => {
  execFileSync("node", ["scripts/build-store.mjs", "--check"], { cwd: new URL("..", import.meta.url) });
  for (const f of ["index.html", ...catalog.products.map((p) => `products/${p.slug}.html`)]) {
    assert.doesNotMatch(read(f), /testimonial|\d+\s*(sales|buyers|reviews)|best[- ]?seller|trending now/i, f);
  }
});

test("trending data is only allowed with a public https source and timestamp (none today)", () => {
  for (const p of catalog.products) {
    if (p.trending) {
      assert.match(p.trending.sourceUrl, /^https:\/\//);
      assert.ok(!Number.isNaN(Date.parse(p.trending.capturedAt)));
    }
  }
  assert.ok(!catalog.products.some((p) => p.trending), "no unverified trending claims should ship");
});

test("browser code never references backend credentials or routes", () => {
  for (const f of ["assets/storefront.js", "index.html", ...catalog.products.map((p) => `products/${p.slug}.html`)]) {
    assert.doesNotMatch(read(f), /AETHER_ADMIN_TOKEN|AETHER_BACKEND_TOKEN|Bearer |api\/business/, f);
  }
});

const good = { name: "Sara Khan", email: "Sara@Example.com", product: "content-kit", consent: true, website: "" };
const req = (body, headers = {}) => new Request("https://ather-online-earning.pages.dev/api/lead", {
  method: "POST", headers: { origin: "https://ather-online-earning.pages.dev", "content-type": "application/json", "cf-connecting-ip": "1.2.3." + Math.floor(Math.random() * 250), ...headers },
  body: typeof body === "string" ? body : JSON.stringify(body),
});
const env = { AETHER_BACKEND_URL: "https://backend.example.test", AETHER_BACKEND_TOKEN: "test-token" };

test("validateLead requires explicit consent, valid email and known product", () => {
  assert.equal(validateLead(good).ok, true);
  assert.equal(validateLead(good).value.email, "sara@example.com");
  assert.equal(validateLead({ ...good, consent: "true" }).ok, false);
  assert.equal(validateLead({ ...good, consent: false }).ok, false);
  assert.equal(validateLead({ ...good, email: "nope" }).ok, false);
  assert.equal(validateLead({ ...good, product: "made-up" }).ok, false);
  assert.equal(validateLead({ ...good, name: "x" }).ok, false);
  assert.equal(validateLead({ ...good, website: "http://spam" }).spam, true);
});

test("toBackendLead satisfies the PR #11 lead contract and records OPTED_IN", () => {
  const l = toBackendLead(validateLead(good).value, "https://ather-online-earning.pages.dev", new Date("2026-12-09T00:00:00Z"));
  assert.equal(l.consentStatus, "OPTED_IN");
  assert.equal(l.contactChannel, "EMAIL");
  assert.ok(l.relevanceReason.length >= 15);
  assert.equal(l.sourceUrl, "https://ather-online-earning.pages.dev/products/content-kit.html");
  assert.deepEqual(Object.keys(l).sort(), ["capturedAt", "consentStatus", "contactChannel", "contactConstraints", "contactValue", "displayName", "relevance", "relevanceReason", "sourceType", "sourceUrl"]);
});

test("endpoint is disabled (503) and stores nothing when backend is not configured", async () => {
  let called = false;
  const r = await handleLead(req(good), {}, async () => { called = true; });
  assert.equal(r.status, 503);
  assert.equal(called, false);
});

test("endpoint rejects cross-origin, non-JSON and oversized requests", async () => {
  assert.equal((await handleLead(req(good, { origin: "https://evil.example" }), env, async () => {})).status, 403);
  assert.equal((await handleLead(req(good, { "content-type": "text/plain" }), env, async () => {})).status, 415);
  assert.equal((await handleLead(req("x".repeat(5000)), env, async () => {})).status, 413);
  assert.equal((await handleLead(req("{bad"), env, async () => {})).status, 400);
});

test("endpoint forwards server-side with bearer token, and never echoes it", async () => {
  let seen;
  const r = await handleLead(req(good), env, async (url, init) => { seen = { url, init }; return new Response("{}", { status: 201 }); });
  assert.equal(r.status, 200);
  assert.equal(seen.url, "https://backend.example.test/api/business/crm/leads");
  assert.equal(seen.init.headers.authorization, "Bearer test-token");
  assert.doesNotMatch(await r.text(), /test-token/);
});

test("endpoint maps duplicates to success, backend failure to 502, honeypot to silent success without forwarding", async () => {
  assert.equal((await handleLead(req(good), env, async () => new Response("{}", { status: 409 }))).status, 200);
  assert.equal((await handleLead(req(good), env, async () => new Response("{}", { status: 401 }))).status, 502);
  assert.equal((await handleLead(req(good), env, async () => { throw new Error("down"); })).status, 502);
  let called = false;
  assert.equal((await handleLead(req({ ...good, website: "x" }), env, async () => { called = true; })).status, 200);
  assert.equal(called, false);
  assert.equal((await handleLead(req({ ...good, consent: false }), env, async () => { called = true; })).status, 400);
});

test("rate limiter blocks the 6th request in a window per client", () => {
  const store = new Map();
  for (let i = 0; i < 5; i++) assert.equal(rateLimited("ip", 1000 + i, store), false);
  assert.equal(rateLimited("ip", 2000, store), true);
  assert.equal(rateLimited("ip", 1000 + 11 * 60_000, store), false);
  assert.equal(rateLimited("other", 2000, store), false);
});
