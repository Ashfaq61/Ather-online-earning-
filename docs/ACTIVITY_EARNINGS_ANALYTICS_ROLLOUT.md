# AETHER activity, earnings and site analytics rollout

This change introduces additive PostgreSQL tables only. It is the storage foundation for the next Android/backend slice; it does not claim that marketplace automation, live Cloudflare analytics, or platform earnings sync is active.

## Account activity
Write one row to `aether_activity_log` for each meaningful operation. Use one of the fixed account keys so the dashboard can filter AETHER, Upwork, Fiverr, Freelancer, FlowAI Guides and BrightNest Energy independently. Keep summaries free of passwords, cookies, OTPs, API keys and session data. Proposal submission, bids, client commitments, contract/milestone acceptance, delivery and withdrawals must remain approval-gated.

## Marketplace earnings
Store each earning state separately per platform. `UNVERIFIED` and `USER_REPORTED` values must be visibly distinguished from `VERIFIED`. Never derive real earnings from task counts, page views, estimates or fabricated transactions. Use official API/reconciliation evidence where supported; otherwise label values as manually entered.

## Website analytics
Store daily visitor, page-view and session totals independently for `FLOWAI_GUIDES` and `BRIGHTNEST_ENERGY`. The source and verification status travel with every row. Live Cloudflare numbers require a user-provided, least-privilege Analytics-read token entered through a secure app/backend secret flow; never request that token in chat or commit it to the repository.

## Deployment and UI gates
1. Apply this SQL migration to the AETHER PostgreSQL database.
2. Add authenticated read/write endpoints and tests with strict validation and bounded date ranges.
3. Add Android dashboard cards, per-account filters, earnings status labels and daily traffic charts.
4. Add secure Cloudflare credential setup and official marketplace data adapters only where supported.
5. Run backend tests/typecheck and Android CI; preserve package ID and permanent signing identity.
6. Keep existing v2.6 installed until a verified, signed release is available.

No new paid infrastructure is required by this schema change.