# AETHER Autonomous CEO — implementation foundation

## Current repository status
This repository currently contains a static Cloudflare Pages storefront and individual Gumroad checkout links. It does not yet contain a deployed autonomous browser operator, social publishing automation, verified-payment backend, customer database, or scheduler. This document specifies the implementation; it is not a claim that these features are already live.

## Core requirement: use AETHER's existing built-in browser
All screen-driven web work must happen inside the browser already built into AETHER. Do not create a separate Android companion app, do not launch Chrome as the automation runtime, and do not require Android AccessibilityService or MediaProjection for ordinary browser-page interaction.

The existing AETHER browser must expose a controlled automation interface to its CEO agent:
- Current tab URL, title, loading state, and browser-visible page content.
- Page screenshot and viewport dimensions.
- DOM/accessibility tree or semantic locators where available.
- Find/read text, click, type, keyboard input, scroll, swipe/drag, navigation, back/forward, tab management, and file upload.
- Wait for page state changes and capture a fresh screenshot after each meaningful action.
- Maintain an action log with timestamp, current URL, action, result, and concise evidence of completion.

If AETHER's current browser is a WebView, implement the bridge in that WebView using supported Android WebView APIs and JavaScript/DOM accessibility instrumentation. If it uses another embedded browser engine, integrate with that engine's supported automation/debugging interface. Do not assume Chrome DevTools Protocol is available in Android WebView; validate the actual browser engine first.

## Screen understanding and interaction loop
1. Capture the current built-in browser viewport and read visible text using DOM/accessibility information first, OCR/vision as fallback.
2. Identify the intended site, logged-in account, current page, and available action.
3. Plan one small action at a time; use semantic element selectors/accessibility labels rather than fixed screen coordinates whenever possible.
4. Execute tap/click, type, scroll, swipe/drag, or upload through the embedded browser controller.
5. Wait for navigation/rendering, capture the updated page, and verify the expected state before continuing.
6. For publishing, confirm the target account, compose caption, attach media, inspect preview, click Publish once, and verify the resulting post or success confirmation.
7. If state is ambiguous, do not repeat a destructive action. Stop and request owner takeover.

## Autonomous CEO policy
After the owner signs into the relevant sites in AETHER's own browser and enables a channel, routine non-paid organic posts can be created and published without asking for approval on each post. Start with a maximum of one post per platform per day. Keep an emergency Pause/Stop control.

Require separate owner approval for paid ads/spend, purchases/subscriptions, refunds/transfers, payment or payout changes, account/security changes, and sensitive or unsupported claims. No spam, fake engagement, bulk cold DMs, or scraping.

## Website and platform constraints
This is browser UI automation, not an official platform publishing API. It remains subject to each site's terms, anti-automation controls, rate limits, and account restrictions. Do not bypass CAPTCHA, MFA, identity checks, paywalls, or security challenges. If blocked, pause and ask the owner to complete the step manually. Do not collect/store passwords, OTPs, recovery codes, or session cookies outside the browser's normal secure session handling. Do not claim every site supports unattended posting; test each one separately.

## Architecture
1. **Embedded Browser Controller** — lives inside AETHER's existing browser module and provides a narrow, authenticated interface for inspect/read/click/type/scroll/swipe/upload/navigation/screenshot.
2. **CEO Agent** — interprets page state, plans one action at a time, and verifies outcomes.
3. **Task Scheduler** — queues routine content tasks, enforces per-platform daily caps and quiet hours (default Asia/Karachi), and pauses on errors.
4. **Owner Dashboard** — displays connected browser sessions, enabled sites, queued/published posts, audit log, and emergency pause.
5. **Business data store** — securely stores product catalogue, approved brand facts, content queue, lead/order metadata, and action logs. Do not store raw passwords, OTPs, or browser cookies.
6. **Sales/payment service** — Gumroad checkout remains the payment processor. Mark an order paid only after a server-side verified sale event or trusted seller record; handle refunds/chargebacks and duplicate events idempotently. Deliver only the purchased product after verification.
7. **Daily reporting** — report actual posts, verified sales, refunds, revenue and available traffic metrics. Label unavailable metrics as unavailable.

## Rollout and acceptance tests
### Phase 1 — inspect current browser
- Locate and identify AETHER's existing browser implementation and its actual engine (Android WebView, GeckoView, or other).
- Document existing navigation, tab, download, upload, session, and permission capabilities.
- Do not create a second browser or companion app.

### Phase 2 — embedded browser control
- Add page inspection, screenshot, semantic click, text entry, keyboard, scroll/swipe, upload, navigation, waits, and action logging to the existing browser.
- Keep browser actions restricted to the active user-authorized AETHER session and approved domains/tasks.
- Test page state refresh and safe recovery from navigation, modal, and layout changes.

### Phase 3 — social publishing pilot
- Start with one selected platform/site and a test/draft flow.
- Confirm correct account, create draft, attach media, inspect preview, publish once, and verify visible post.
- Enable one routine organic post per day only after end-to-end success.
- If login expires, CAPTCHA/MFA appears, account is uncertain, or publish outcome is ambiguous, stop for manual takeover.

### Phase 4 — commerce and scale
- Verify Gumroad sale events server-side and test idempotent order/delivery handling.
- Add further sites only after separate end-to-end UI tests and policy review.
- Add daily reporting and customer-support workflows.

## Security and configuration
Keep AI keys and server secrets in secure secret storage, never in source control. Require owner authentication for dashboard and automation controls. Browser sessions must use the browser's normal protected storage; never export cookies or session tokens to agent prompts or logs. Log only necessary page/action metadata, and avoid capturing private inboxes or unrelated personal data.

## Definition of done
The feature is complete only when the actual AETHER built-in browser can inspect a page, read it, click, type, scroll/swipe, upload media, and verify a test post end-to-end. A specification, mock button, or demo status is not completion. Report per-site support based on real tests.


## Autonomous Trend-to-Product Engine
AETHER must continuously discover promising product opportunities, create original digital products, and add approved listings to the existing storefront. This is a core business workflow, not a manually curated one-off list.

### Trend discovery
- Run a scheduled trend scan at least daily; allow the owner to trigger an on-demand scan.
- Prioritize demand from the target European markets: United Kingdom, Germany, France, Netherlands, Italy, Spain, and Ireland. Keep country/language differences explicit rather than treating Europe as one uniform market.
- Use permitted, reputable sources such as Google Trends, public marketplace bestseller/trending pages, search suggestions, public competitor listings, and available first-party storefront analytics.
- Record source, observation date, country, keyword/topic, trend direction, evidence, and confidence. Distinguish measured demand signals from estimates; never invent search volumes, sales, or competitor revenue.
- Score opportunities using trend momentum, buyer intent, competition/saturation, seasonality, production effort, likely price/margin, language localization needs, and fit with AETHER's current catalogue.
- Deduplicate ideas against existing products and avoid short-lived fads unless the evidence supports a durable opportunity.

### Product creation
- Generate original, useful digital products aligned with AETHER's capabilities and target buyers, for example business templates, trackers, planners, proposal/client kits, website assets, and carefully quality-checked prompt packs.
- Do not copy competitor files, branding, text, artwork, trademarks, or copyrighted content. Use properly licensed assets or original generated assets, and retain license/source notes.
- Before listing, run automated checks for completeness, usability, spelling, broken links, file integrity, malware, privacy leaks, unsupported claims, and consistency between product preview and delivered files.
- Create localized product titles/descriptions/previews where appropriate (for example English, German, French, Italian, or Spanish); do not machine-translate legal, financial, or regulated advice as if professionally certified.
- Prepare price recommendations using comparable public prices and estimated costs. Do not claim a product will sell or guarantee revenue.

### Store publishing and verification
- Create a product record with a unique ID, files, version, price, target countries/languages, trend evidence, quality-check results, and listing status.
- Add the product to the existing AETHER website and connect it to a real checkout/delivery listing. Reuse the current Gumroad checkout flow unless a separately approved and implemented payment integration is available.
- Verify the public product page, working checkout destination, preview, mobile layout, and delivered file mapping before marking the listing live.
- Do not mark a product as published or paid based only on a successful local build, a draft, or a button click. Verify the live page and trusted checkout/seller event.
- Keep a rollback path: unpublish or flag a broken, infringing, misleading, or low-quality listing and preserve its audit history.

### Operating policy and dashboard
- Default to one daily trend scan and a small, quality-first publishing cadence; do not flood the catalogue. AETHER may autonomously publish original, low-risk digital products after the owner enables this workflow and sets a price ceiling/category scope once.
- Ask for owner approval before any paid research subscription, paid asset, ad spend, purchase, payout/payment change, or legally/financially sensitive product category. Do not create products that impersonate brands, promise guaranteed income, or provide unsafe regulated advice.
- Dashboard must show discovered ideas, evidence and source dates, opportunity scores, products being generated, QA results, draft/live status, price, country/language targeting, clicks, verified sales, refunds, and conversion where those metrics are actually available.
- Track product performance and use it to update the next trend/product decisions. Label unavailable metrics clearly and never fabricate traffic or sales.

### Acceptance tests
1. A scheduled scan records dated trend evidence for at least two target European markets.
2. The system produces a ranked shortlist with explainable scoring and deduplicates existing catalogue products.
3. It creates a complete original sample digital product and passes file/content/security QA.
4. It adds the product to the existing website and a real checkout listing, then verifies both live destinations.
5. A test purchase or trusted sandbox/seller event confirms correct paid status and delivery; duplicate events do not duplicate delivery.
6. Dashboard reports actual clicks/orders/revenue only where the source provides them.
7. A failed QA, missing checkout, suspected infringement, or uncertain payment leaves the product unpublished and records the reason.
