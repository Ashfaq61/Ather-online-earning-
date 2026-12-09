// POST /api/lead — public, opt-in buyer lead intake for the AETHER storefront (Cloudflare Pages Function).
//
// Security model: the browser never sees any backend credential. This function validates and
// rate-limits the request, then forwards a minimal record to the owner-authenticated
// POST {AETHER_BACKEND_URL}/api/business/crm/leads using a bearer token held only in the
// Pages secret AETHER_BACKEND_TOKEN. If either variable is unset the endpoint answers 503 and
// nothing is stored (the form tells the visitor it is not available yet).
import products from "../../store/products.json" with { type: "json" };

const PRODUCT_IDS = new Set(products.products.map((p) => p.id));
const SLUGS = Object.fromEntries(products.products.map((p) => [p.id, p.slug]));
const NAMES = Object.fromEntries(products.products.map((p) => [p.id, p.name]));
const MAX_BODY = 4096;
const WINDOW_MS = 10 * 60_000;
const MAX_PER_WINDOW = 5;
const hits = new Map(); // best-effort per-isolate limiter; add a Cloudflare WAF rate-limit rule for a hard limit

const json = (status, body, extra = {}) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json", "cache-control": "no-store", ...extra } });

export function rateLimited(key, now = Date.now(), store = hits) {
  const recent = (store.get(key) || []).filter((t) => now - t < WINDOW_MS);
  if (recent.length >= MAX_PER_WINDOW) { store.set(key, recent); return true; }
  recent.push(now); store.set(key, recent);
  if (store.size > 5000) for (const [k, v] of store) if (!v.some((t) => now - t < WINDOW_MS)) store.delete(k);
  return false;
}

const clean = (v, max) => String(v ?? "").replace(/[\u0000-\u001f\u007f]/g, " ").trim().slice(0, max);

/** Validate the public payload. Returns {ok:true,value} or {ok:false,error}. Honeypot hits are flagged as spam. */
export function validateLead(b) {
  if (!b || typeof b !== "object" || Array.isArray(b)) return { ok: false, error: "Invalid request." };
  if (clean(b.website, 100)) return { ok: false, spam: true, error: "Invalid request." };
  if (b.consent !== true) return { ok: false, error: "Please tick the consent box to continue." };
  const name = clean(b.name, 120);
  const email = clean(b.email, 254).toLowerCase();
  const product = clean(b.product, 60);
  if (name.length < 2) return { ok: false, error: "Please enter your name." };
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email)) return { ok: false, error: "Please enter a valid email address." };
  if (!PRODUCT_IDS.has(product)) return { ok: false, error: "Unknown product." };
  return { ok: true, value: { name, email, product } };
}

export function toBackendLead(v, origin, now = new Date()) {
  return {
    displayName: v.name,
    sourceUrl: `${origin}/products/${SLUGS[v.product]}.html`,
    sourceType: "STOREFRONT_OPT_IN",
    capturedAt: now.toISOString(),
    relevanceReason: `Visitor opted in on the storefront page for "${NAMES[v.product]}" and asked to be contacted about it.`,
    relevance: "MEDIUM",
    contactChannel: "EMAIL",
    contactValue: v.email,
    consentStatus: "OPTED_IN",
    contactConstraints: "Email only about the product named in the source page. Honour opt-out immediately.",
  };
}

export async function handleLead(request, env, fetchImpl = fetch) {
  const url = new URL(request.url);
  if (request.headers.get("origin") !== url.origin) return json(403, { error: "Forbidden." });
  if (!(request.headers.get("content-type") || "").includes("application/json")) return json(415, { error: "Unsupported content type." });
  if (!env.AETHER_BACKEND_URL || !env.AETHER_BACKEND_TOKEN) {
    return json(503, { error: "Lead capture is not enabled yet. Please contact us on WhatsApp instead.", code: "NOT_CONFIGURED" });
  }
  const ip = request.headers.get("cf-connecting-ip") || "unknown";
  if (rateLimited(ip)) return json(429, { error: "Too many requests. Please try again later." }, { "retry-after": "600" });
  const raw = await request.text();
  if (raw.length > MAX_BODY) return json(413, { error: "Request too large." });
  let body;
  try { body = JSON.parse(raw); } catch { return json(400, { error: "Invalid request." }); }
  const v = validateLead(body);
  if (!v.ok) return v.spam ? json(200, { ok: true }) : json(400, { error: v.error });
  let target;
  try { target = new URL("/api/business/crm/leads", env.AETHER_BACKEND_URL); } catch { return json(503, { error: "Lead capture is not enabled yet.", code: "NOT_CONFIGURED" }); }
  if (target.protocol !== "https:") return json(503, { error: "Lead capture is not enabled yet.", code: "NOT_CONFIGURED" });
  const originForSource = url.hostname.includes(".") ? url.origin : "https://ather-online-earning.pages.dev";
  try {
    const res = await fetchImpl(target.toString(), {
      method: "POST",
      headers: { "content-type": "application/json", authorization: `Bearer ${env.AETHER_BACKEND_TOKEN}` },
      body: JSON.stringify(toBackendLead(v.value, originForSource)),
    });
    // 409 = already on file; report success so the endpoint cannot be used to probe for existing emails.
    if (res.ok || res.status === 409) return json(200, { ok: true });
    return json(502, { error: "Could not save your request right now. Please try again later." });
  } catch {
    return json(502, { error: "Could not save your request right now. Please try again later." });
  }
}

export const onRequestPost = ({ request, env }) => handleLead(request, env);
export const onRequest = () => json(405, { error: "Method not allowed." }, { allow: "POST" });
