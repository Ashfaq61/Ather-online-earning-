import { Router, Request, Response } from "express";
import { Pool } from "pg";
import crypto from "node:crypto";
import { createResearchCrmRouter } from "./ResearchCrm.js";

type StopReader = () => boolean;

export function validateProductInput(input: Record<string, unknown>) {
  const title = String(input.title ?? "").trim();
  const description = String(input.description ?? "").trim();
  const priceCents = Number(input.priceCents);
  const currency = String(input.currency ?? "USD").toUpperCase();
  const checkoutUrl = String(input.checkoutUrl ?? "").trim();
  if (title.length < 4 || title.length > 120) return { ok: false as const, error: "Title must be 4–120 characters." };
  if (description.length < 30 || description.length > 12000) return { ok: false as const, error: "Description must be 30–12,000 characters." };
  if (!Number.isInteger(priceCents) || priceCents < 100 || priceCents > 1000000) return { ok: false as const, error: "Price must be 100–1,000,000 cents." };
  if (!/^[A-Z]{3}$/.test(currency)) return { ok: false as const, error: "Currency must be a three-letter code." };
  if (checkoutUrl) {
    try { const u = new URL(checkoutUrl); if (u.protocol !== "https:") throw new Error(); }
    catch { return { ok: false as const, error: "Checkout URL must be a valid HTTPS URL." }; }
  }
  return { ok: true as const, value: { title, description, priceCents, currency, checkoutUrl: checkoutUrl || null } };
}

export function validateMarketingDraft(input: Record<string, unknown>) {
  const platform = String(input.platform ?? "").toUpperCase();
  const allowedPlatforms = ["FACEBOOK", "INSTAGRAM", "LINKEDIN", "X", "PINTEREST", "TIKTOK"];
  const body = String(input.body ?? "").trim();
  const scheduledAt = input.scheduledAt ? new Date(String(input.scheduledAt)) : null;
  if (!allowedPlatforms.includes(platform)) return { ok: false as const, error: "Unsupported social platform." };
  if (body.length < 20 || body.length > 5000) return { ok: false as const, error: "Post must be 20–5,000 characters." };
  if (scheduledAt && Number.isNaN(scheduledAt.getTime())) return { ok: false as const, error: "Invalid scheduledAt date." };
  return { ok: true as const, value: { platform, body, scheduledAt: scheduledAt?.toISOString() ?? null } };
}

export function createBusinessOperationsRouter(pool: Pool | null, isEmergencyStopped: StopReader) {
  const router = Router();
  const requireDatabase = (_req: Request, res: Response, next: () => void) => {
    if (!pool) { res.status(503).json({ error: "Business database is not configured." }); return; }
    next();
  };
  const stopWrites = (_req: Request, res: Response, next: () => void) => {
    if (isEmergencyStopped()) { res.status(423).json({ error: "AETHER emergency stop is active." }); return; }
    next();
  };

  router.get("/overview", requireDatabase, async (_req, res) => {
    const [products, leads, posts, orders] = await Promise.all([
      pool!.query("SELECT status, COUNT(*)::int AS count FROM business_products GROUP BY status"),
      pool!.query("SELECT status, COUNT(*)::int AS count FROM business_leads GROUP BY status"),
      pool!.query("SELECT status, COUNT(*)::int AS count FROM marketing_drafts GROUP BY status"),
      pool!.query("SELECT payment_status, COUNT(*)::int AS count FROM business_orders GROUP BY payment_status"),
    ]);
    res.json({ products: products.rows, leads: leads.rows, marketing: posts.rows, orders: orders.rows, generatedAt: new Date().toISOString() });
  });

  router.get("/products", requireDatabase, async (_req, res) => {
    const result = await pool!.query("SELECT id, title, description, price_cents, currency, checkout_url, status, created_at, updated_at FROM business_products ORDER BY created_at DESC LIMIT 200");
    res.json({ products: result.rows });
  });

  router.post("/products", requireDatabase, stopWrites, async (req, res) => {
    const parsed = validateProductInput(req.body ?? {});
    if (!parsed.ok) { res.status(400).json({ error: parsed.error }); return; }
    const id = crypto.randomUUID();
    const p = parsed.value;
    await pool!.query(
      "INSERT INTO business_products (id,title,description,price_cents,currency,checkout_url,status) VALUES ($1,$2,$3,$4,$5,$6,'DRAFT')",
      [id,p.title,p.description,p.priceCents,p.currency,p.checkoutUrl]
    );
    await pool!.query("INSERT INTO audit_logs (id,actor,action,target,policy_result,details) VALUES ($1,'AETHER_API','PRODUCT_DRAFT_CREATED',$2,'ALLOWED',$3)", [crypto.randomUUID(),id,"Product saved as DRAFT; no external listing was published."]);
    res.status(201).json({ id, ...p, status: "DRAFT", published: false });
  });

  router.post("/products/:id/approve", requireDatabase, stopWrites, async (req, res) => {
    const result = await pool!.query("UPDATE business_products SET status='APPROVED_READY', updated_at=NOW() WHERE id=$1 AND status='DRAFT' RETURNING id,title,status", [String(req.params.id)]);
    if (!result.rowCount) { res.status(409).json({ error: "Product not found or not in DRAFT state." }); return; }
    await pool!.query("INSERT INTO audit_logs (id,actor,action,target,policy_result,details) VALUES ($1,'OWNER','PRODUCT_APPROVED_READY',$2,'ALLOWED','Owner approved listing preparation; external publication still requires a verified provider integration.')", [crypto.randomUUID(),String(req.params.id)]);
    res.json({ product: result.rows[0], externallyPublished: false, message: "Approved for listing preparation. No Gumroad or website publish action was performed." });
  });

  router.get("/leads", requireDatabase, async (_req, res) => {
    const result = await pool!.query("SELECT id,name,email,company,source,notes,status,created_at FROM business_leads ORDER BY created_at DESC LIMIT 200");
    res.json({ leads: result.rows });
  });

  router.post("/leads", requireDatabase, stopWrites, async (req, res) => {
    const name = String(req.body?.name ?? "").trim().slice(0,120);
    const email = String(req.body?.email ?? "").trim().slice(0,254);
    const notes = String(req.body?.notes ?? "").trim().slice(0,3000);
    if (!name || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { res.status(400).json({ error: "A name and valid email are required." }); return; }
    const id = crypto.randomUUID();
    await pool!.query("INSERT INTO business_leads (id,name,email,company,source,notes,status) VALUES ($1,$2,$3,$4,$5,$6,'NEW')", [id,name,email,String(req.body?.company ?? "").slice(0,160),String(req.body?.source ?? "MANUAL").slice(0,60),notes]);
    res.status(201).json({ id, name, email, status: "NEW" });
  });

  router.get("/marketing/drafts", requireDatabase, async (_req, res) => {
    const result = await pool!.query("SELECT id,platform,body,scheduled_at,status,created_at FROM marketing_drafts ORDER BY created_at DESC LIMIT 200");
    res.json({ drafts: result.rows });
  });

  router.post("/marketing/drafts", requireDatabase, stopWrites, async (req, res) => {
    const parsed = validateMarketingDraft(req.body ?? {});
    if (!parsed.ok) { res.status(400).json({ error: parsed.error }); return; }
    const id = crypto.randomUUID();
    const p = parsed.value;
    await pool!.query("INSERT INTO marketing_drafts (id,platform,body,scheduled_at,status) VALUES ($1,$2,$3,$4,'DRAFT')", [id,p.platform,p.body,p.scheduledAt]);
    res.status(201).json({ id, ...p, status: "DRAFT", published: false });
  });

  router.post("/marketing/drafts/:id/approve", requireDatabase, stopWrites, async (req, res) => {
    const result = await pool!.query("UPDATE marketing_drafts SET status='APPROVED_READY', updated_at=NOW() WHERE id=$1 AND status='DRAFT' RETURNING id,platform,status,scheduled_at", [String(req.params.id)]);
    if (!result.rowCount) { res.status(409).json({ error: "Draft not found or not in DRAFT state." }); return; }
    res.json({ draft: result.rows[0], published: false, message: "Approved and queued for a future connected publisher; this endpoint does not post to social platforms." });
  });

  router.use(createResearchCrmRouter(pool, isEmergencyStopped));

  return router;
}
