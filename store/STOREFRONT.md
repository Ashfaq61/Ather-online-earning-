# AETHER storefront (Cloudflare Pages)

Static site in `store/`; Pages Function in `functions/api/lead.js`. No Pages build command is needed: generated product pages are committed.

- `npm run build` regenerates `store/products/<slug>.html` and `store/sitemap.xml` from `store/products.json`.
- `npm test` checks that generated files are fresh, prices and the seven Gumroad URLs are unchanged, no browser code touches backend credentials, and runs the lead endpoint tests.

## Catalog
`store/products.json` is the single source of catalog data (existing names, descriptions, prices; added `slug`, `category`, `gumroadUrl`). Search, category filter and sort run in the browser over the server-rendered cards, so the page works without JavaScript.

## Trending area
Hidden. It renders only for a product with `trending: { sourceUrl: "https://...", capturedAt: "<ISO date>" }` in `products.json`, shown with the source link and date as a public signal, never as a sales figure. None is set: the repository evidence (`store/growth/2026-trending-products-buyer-acquisition.md`) concerns product categories, not these seven products.

## Buyer lead capture (opt-in) — `POST /api/lead`
Browser sends name, email, product id and an explicit consent flag. The function checks same-origin, JSON, body size, honeypot, email format, known product id and a per-client limit (5 per 10 min per isolate), then forwards a minimal `OPTED_IN`, `EMAIL`-channel record to `POST {AETHER_BACKEND_URL}/api/business/crm/leads` (PR #11 contract; the source URL is the public product page). Duplicates (409) are reported as success so emails cannot be probed.

**Disabled until configured.** Without both Pages variables the endpoint returns 503 and stores nothing:
- `AETHER_BACKEND_URL` (https origin of the AETHER backend)
- `AETHER_BACKEND_TOKEN` (secret; server-side only)

**Blocker / decision for the owner:** the backend's `/api/business` routes accept only the admin bearer token, so `AETHER_BACKEND_TOKEN` would have to be that admin token. That puts a powerful credential into the public-facing Pages project. Recommended before enabling: add a backend route such as `POST /api/public/leads` with its own narrowly scoped token that can only create `OPTED_IN` leads, and point this function at it. Also add a Cloudflare WAF rate-limiting rule on `/api/lead` (the in-function limiter is per isolate, best effort).

Pages Functions are read from `functions/` at the Pages project root. If the project's root directory is `store/`, move `functions/` to `store/functions/` and change the `products.json` import path accordingly. Cloudflare project settings were not changed.
