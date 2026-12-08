# AETHER Business Operations API

This additive module introduces authenticated API endpoints for the Android CEO dashboard and future connected services.

## Endpoints

All routes are mounted under `/api/business` and require the existing `Authorization: Bearer <AETHER_ADMIN_TOKEN>` middleware.

- `GET /overview` — counts grouped by product, lead, marketing and order status.
- `GET /products`, `POST /products` — read products and create validated product drafts.
- `POST /products/:id/approve` — owner approval changes a draft to `APPROVED_READY`; it does not publish to Gumroad or the public storefront.
- `GET /leads`, `POST /leads` — basic CRM lead capture.
- `GET /marketing/drafts`, `POST /marketing/drafts` — create and list social copy drafts.
- `POST /marketing/drafts/:id/approve` — marks content `APPROVED_READY`; it does not publish without a separately configured platform integration.

Writes are blocked while the existing AETHER emergency stop is active. Product prices are stored as integer minor units (for example, USD 7.00 = 700 cents). Checkout URLs must be HTTPS.

## Database migration

Apply `backend/sql/migrations/001_business_operations.sql` to the configured PostgreSQL database before using these endpoints. This migration is additive and does not modify existing tables or records.

Example (run from the repository root, with DATABASE_URL set in the secure environment):

```sh
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f backend/sql/migrations/001_business_operations.sql
```

## Honest capability boundary

This release provides persistent business records and approval states. It does not claim live Gumroad API publication, verified Gumroad payment webhooks, automatic digital delivery, or social publishing. Those require provider-supported APIs, authenticated webhook contracts and server-side secrets. Never treat a draft or approval as a live listing, payment or post.

Do not commit API keys, OAuth tokens, customer secrets or database credentials. Configure `AETHER_ADMIN_TOKEN` and `DATABASE_URL` only in the backend hosting provider's secret manager.
