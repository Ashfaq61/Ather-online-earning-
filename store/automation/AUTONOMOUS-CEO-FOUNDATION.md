# AETHER Autonomous CEO — implementation foundation

## Status
The repository currently contains a static Cloudflare Pages storefront and individual Gumroad checkout links. It does not yet contain a social publishing backend, connected social accounts, a verified-payment webhook, a customer database, or an autonomous scheduler. This document is the implementation contract for adding those capabilities without presenting placeholders as working integrations.

## Operating policy
AETHER may publish routine, non-paid marketing content without asking approval for every post after the owner completes a one-time authorization for each account and enables that channel.

Routine autonomous actions:
- Draft and schedule original product posts, captions, hashtags, and short-video scripts.
- Publish within configured platform limits and approved brand/product catalogue.
- Reply to ordinary product questions using approved facts, prices, refund/delivery policy, and FAQs.
- Record leads, orders, sales, and delivery status; produce daily reports.
- Pause a channel and notify the owner when the UI/API fails, a policy boundary is reached, or confidence is insufficient.

Always require separate owner approval:
- Any paid ad, boost, campaign spend, subscription, purchase, refund, or transfer.
- Changing prices, payment destinations, payout/bank details, account ownership, passwords, or security settings.
- Legal, medical, financial, political, or other sensitive claims; guarantees of income/results; unsupported endorsements or testimonials.
- Bulk unsolicited direct messages, scraping, purchased contact lists, or actions that violate platform terms.
- Publishing outside the approved product catalogue or brand voice.

## Recommended architecture
Keep the existing Cloudflare Pages storefront and Gumroad checkout links intact. Add an authenticated automation service and a dedicated UI automation companion.

1. **Owner console** — authenticated dashboard for connecting/disconnecting channels, setting daily caps, viewing queued posts, pausing automation, and reviewing reports. Protect it with Cloudflare Access or equivalent server-side authentication; never rely on a hidden URL or client-side password.
2. **Automation orchestrator** — schedules content, enforces per-platform limits, selects the UI or optional API adapter, and records every action.
3. **D1 database** — store channel metadata, content queue, publication IDs/status, customer leads, verified orders, audit events, and daily metrics. Never store raw passwords, OTPs, session cookies, or tokens in browser storage.
4. **Secrets** — keep AI provider keys and any optional API credentials in Cloudflare secrets. Request minimum permissions and support revocation.
5. **Content engine** — generate content from the current product catalogue and approved claims. Run a policy validator before scheduling. Add deduplication and cooldowns to prevent repetitive posts.
6. **Payment and delivery** — use Gumroad's official sale notification/verification flow or its supported seller records. Verify each sale server-side before marking an order paid. Check product ID, amount, currency, event identity, and refund/chargeback status; make processing idempotent. Deliver only the matching purchased file after verification.
7. **Reporting** — daily summary of published posts, clicks/conversions where available, verified orders, refunds, gross revenue, fees, and net revenue. Clearly label unavailable metrics rather than inventing them.

## Suggested initial limits
- Maximum 1 organic post per connected platform per day during the pilot.
- No paid promotion or spend.
- No automated cold DMs.
- Reply only to inbound messages/comments through an interaction method permitted by the platform.
- Quiet hours and timezone configurable; default timezone Asia/Karachi.
- Stop and alert on repeated errors, login expiry, rate limiting, or policy warnings.

## Screen-driven UI automation — API-free publishing path
The owner wants AETHER to operate the visible website/app UI like a person, without using social-platform publishing APIs.

### Supported interaction model
- **Android mode:** a dedicated AETHER Android companion uses Android AccessibilityService for visible UI hierarchy, tap, long-press, text entry, swipe, and scroll. MediaProjection is used only after the owner grants screen-capture consent for visual screenshots. Camera access is not required.
- **Desktop/browser mode:** a controlled browser session uses visible page screenshots plus DOM/accessibility information where available, and performs ordinary click, type, scroll, and file-upload interactions.
- **Vision and reading:** OCR plus a vision model identifies page headings, labels, post composers, buttons, dialogs, selected account, and confirmation banners. Coordinates must be anchored to the latest screenshot and re-checked after navigation, scrolling, resizing, or modal changes.
- **Human-like posting flow:** open the platform, confirm the intended account, open the composer, enter the approved caption, attach selected media, inspect the preview, publish, then wait for and read the visible success state. Save a timestamp/status record without exposing private messages or unrelated screen content.
- **Recovery:** if the UI differs from the expected screen, a login expires, a challenge appears, or the result is ambiguous, stop safely and request manual takeover. Never repeatedly click Publish when the result is uncertain.

### Important constraints
- This avoids the platform publishing API, but still uses the platform's normal website/app and remains subject to its terms, rate limits, anti-automation rules, and account restrictions. API-free does not guarantee that every platform permits unattended posting.
- The owner must sign in and grant Android accessibility/screen-capture permissions or authenticate the controlled browser session. Do not collect or store passwords, OTPs, recovery codes, or session cookies in AETHER.
- Do not bypass CAPTCHA, MFA, identity checks, paywalls, rate limits, or platform security controls. Pause and request manual completion when these appear.
- Keep posting conservative: one routine organic post per platform per day in the pilot; no spam, bulk cold messages, fake engagement, or repeated identical posts.
- Paid ads, spending, refunds, payout changes, security changes, and sensitive claims remain approval-gated.
- Provide a visible emergency Stop/Pause control and a full action log. The owner can revoke AccessibilityService, screen-capture, or browser-session permissions at any time.

### Adapter priority
1. Prefer screen-driven UI automation for API-free operation where the platform permits it.
2. Use official APIs only if the owner later opts in or UI automation cannot safely perform a task.
3. Mark each platform as tested, unsupported, or requiring manual takeover based on a real end-to-end test. Never claim universal support.

## Optional official API adapters
Use official APIs only if the owner later opts in, or if a specific task cannot safely be completed through UI automation. Availability differs by platform/account:
- Meta: Instagram professional account / Facebook Page with required Meta app review and permissions.
- TikTok: approved developer app and content publishing permissions; audit/approval requirements may apply.
- YouTube: Google OAuth and YouTube Data API scopes; quota limits apply.
- LinkedIn: approved app and appropriate organization/member posting permissions.

## Required infrastructure and configuration
- Authenticated owner console and an automation backend (for example, Cloudflare Worker).
- D1 or equivalent database for queues, audit events, and verified order records.
- Android companion with AccessibilityService and MediaProjection permission flow, or a controlled desktop browser agent.
- Secrets stored only in server-side secret storage; never commit keys, tokens, customer data, or payment credentials.
- Gumroad sale verification configuration and owner authentication.
- Enable scheduled jobs only after the automation service is deployed and at least one channel passes a real end-to-end test.

## Rollout and acceptance checks

### Phase 1 — foundation
- Add authenticated owner console, audit log, pause switch, dry-run mode, and content queue.
- Tests prove unauthenticated requests are rejected, secrets are not returned to clients, duplicate jobs do not publish twice, and pause mode blocks publishing.

### Phase 2 — screen automation pilot
- Implement Android AccessibilityService and explicit MediaProjection consent, or controlled desktop browser.
- Demonstrate screen reading, tap, type, swipe, scroll, media attachment, preview inspection, and publish confirmation on a test/draft flow.
- Verify the post appears on the intended account before marking it published.
- Detect login expiry, MFA/CAPTCHA, unexpected dialogs, wrong account, and ambiguous outcomes; stop instead of guessing.
- Confirm emergency pause interrupts the next action and logs contain only necessary metadata.

### Phase 3 — sales operations
- Implement Gumroad sale verification, idempotent order records, refund handling, and correct file-delivery mapping.
- Run test transactions where supported before enabling real customer delivery.

### Phase 4 — scale
- Add further platforms one at a time, customer-support knowledge base, analytics, and daily reports.
- Raise posting limits only after observing account health and platform compliance.

## Current blockers
The repository does not include an Android accessibility companion, deployed automation backend, database bindings, connected social accounts, or verified Gumroad event configuration. The owner must sign into each platform and grant OS-level permissions. Do not ask the owner to paste passwords, OTPs, or secrets into chat or commit them to GitHub.

## Definition of done
A feature is complete only when its real integration is connected, a live test succeeds, logs show the resulting provider/UI confirmation, failure paths are tested, and the dashboard reports the actual state. Static mock buttons, sample posts, and demo payment statuses do not count as completion.
