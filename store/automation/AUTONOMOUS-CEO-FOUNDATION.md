# AETHER Autonomous CEO — implementation foundation

## Status
The repository currently contains a static Cloudflare Pages storefront and individual Gumroad checkout links. It does not yet contain a social publishing backend, connected social accounts, a verified-payment webhook, a customer database, or an autonomous scheduler. This document is the implementation contract for adding those capabilities without presenting placeholders as working integrations.

## Operating policy
AETHER may publish routine, non-paid marketing content without asking approval for every post after the owner completes a one-time OAuth authorization for each platform and enables the account.

Routine autonomous actions:
- Draft and schedule original product posts, captions, hashtags, and short-video scripts.
- Publish within configured platform limits and approved brand/product catalogue.
- Reply to ordinary product questions using approved facts, prices, refund/delivery policy, and FAQs.
- Record leads, orders, sales, and delivery status; produce daily reports.
- Pause a channel and notify the owner when an API fails, a policy boundary is reached, or confidence is insufficient.

Always require separate owner approval:
- Any paid ad, boost, campaign spend, subscription, purchase, refund, or transfer.
- Changing prices, payment destinations, payout/bank details, account ownership, passwords, OAuth scopes, or security settings.
- Legal, medical, financial, political, or other sensitive claims; guarantees of income/results; unsupported endorsements or testimonials.
- Bulk unsolicited direct messages, scraping, purchased contact lists, or actions that violate platform terms.
- Publishing outside the approved product catalogue or brand voice.

## Recommended architecture
Use a Cloudflare Worker (not only static Pages HTML) for scheduled jobs and API integrations. Keep the existing Pages storefront and Gumroad checkout links intact.

1. **Owner console** — authenticated dashboard for connecting/disconnecting channels, setting daily caps, viewing queued posts, pausing automation, and reviewing reports. Protect it with Cloudflare Access or equivalent server-side authentication; never rely on a hidden URL or client-side password.
2. **Scheduler Worker** — Cron Trigger selects due jobs, enforces per-platform limits, and calls official platform publishing APIs.
3. **D1 database** — store channel metadata, content queue, publication IDs/status, customer leads, verified orders, audit events, and daily metrics. Never store raw OAuth tokens in browser storage.
4. **Secrets** — keep OAuth client secrets, access/refresh tokens, webhook secrets, and AI provider keys in Cloudflare secrets. Encrypt tokens at rest where appropriate; request minimum OAuth scopes and support revocation.
5. **Content engine** — generate content from the current product catalogue and approved claims. Run a policy validator before scheduling. Add deduplication and cooldowns to prevent repetitive posts.
6. **Payment and delivery** — use Gumroad's official sale notification/verification flow. Verify each sale server-side before marking an order paid. Check product ID, amount, currency, event identity, and refund/chargeback status; make processing idempotent. Deliver only the matching purchased file through Gumroad or a controlled download service after verification.
7. **Reporting** — daily summary of published posts, clicks/conversions where available, verified orders, refunds, gross revenue, fees, and net revenue. Clearly label unavailable metrics rather than inventing them.

## Suggested initial limits
- Maximum 1 organic post per connected platform per day during the pilot.
- No paid promotion or spend.
- No automated cold DMs.
- Reply only to inbound messages/comments that the platform API explicitly permits.
- Quiet hours and timezone configurable; default timezone Asia/Karachi.
- Stop and alert on repeated API errors, token expiry, rate limiting, or policy warnings.

## Platform integration requirements
Only use official APIs and supported publishing permissions. Availability differs by platform and account type:
- Meta: Instagram professional account / Facebook Page with required Meta app review and publishing permissions.
- TikTok: approved TikTok developer app and content publishing permissions; audit/approval requirements may apply.
- YouTube: Google OAuth and YouTube Data API scopes for channel uploads; quota limits apply.
- LinkedIn: approved app and appropriate organization/member posting permissions.

A platform is not connected until OAuth succeeds and a test capability check confirms the granted scopes. Do not claim a channel is connected merely because credentials were entered.

## Required Cloudflare configuration
Create a D1 database and bind it to the Worker as DB. Configure secrets through Cloudflare dashboard/CLI, never in Git:
- AI_PROVIDER_API_KEY (optional; use only a provider chosen by the owner)
- Per-platform OAuth client IDs/secrets and encrypted token storage
- Gumroad verification configuration, if supported by the selected Gumroad flow
- APP_ENCRYPTION_KEY for server-side token encryption
- Owner authentication / Cloudflare Access configuration

Add Cron Triggers only after the Worker and database migrations are deployed and the owner has connected at least one platform. Do not commit real keys, tokens, webhook secrets, customer personal data, or payment credentials.

## Rollout and acceptance checks

### Phase 1 — foundation
- Add Worker project, D1 schema/migrations, authenticated owner console, audit log, pause switch, and dry-run mode.
- Tests prove unauthenticated requests are rejected, secrets are not returned to clients, duplicate jobs do not publish twice, and pause mode blocks publishing.

### Phase 2 — one channel pilot
- Connect one platform through OAuth.
- Verify granted scopes and publish one owner-approved test post.
- Enable autonomous routine posts at the conservative daily cap.
- Confirm token refresh, revocation, retry/backoff, rate-limit handling, and audit records.

### Phase 3 — sales operations
- Implement Gumroad sale verification, idempotent order records, refund handling, and correct file-delivery mapping.
- Run test transactions where supported before enabling real customer delivery.

### Phase 4 — scale
- Add further platforms one at a time, customer-support knowledge base, analytics, and daily reports.
- Raise posting limits only after observing account health and platform compliance.

## Current blockers
The repository does not include platform OAuth credentials, Cloudflare Worker/D1 bindings, authenticated owner identity configuration, or verified Gumroad webhook settings. These must be configured by the owner in provider dashboards. Do not ask the owner to paste secrets into chat or commit them to GitHub.

## Definition of done
A feature is complete only when its real external integration is connected, a live test succeeds, logs show the resulting provider ID/status, failure paths are tested, and the dashboard reports the actual state. Static mock buttons, sample posts, and demo payment statuses do not count as completion.
