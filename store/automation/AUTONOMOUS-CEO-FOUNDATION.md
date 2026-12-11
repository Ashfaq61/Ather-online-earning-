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


## Upwork and Fiverr Freelance Operations

AETHER must support a dedicated freelance-business workflow for Upwork and Fiverr, using only the existing AETHER built-in browser described above. Do not launch Chrome, create a second browser, or add a separate Android companion app for this feature.

### Account onboarding and profile setup
- Guide the owner through signing in or creating accounts manually inside AETHER's embedded browser. The owner must personally complete passwords, email/phone verification, OTP, MFA, identity/KYC checks, and any CAPTCHA.
- Never invent identity, employment history, qualifications, certifications, portfolio results, client references, location, or work samples. Build profiles and portfolio entries only from facts and materials the owner has supplied or explicitly verified.
- Prepare profile headlines, bios, skills, service descriptions, portfolio copy, gig titles, package tiers, FAQs, and original thumbnails for owner review before first publication or any material profile change.
- Do not store passwords, OTPs, recovery codes, identity documents, or session cookies in prompts, logs, or the business database. Keep login sessions only in the browser's normal protected storage.

### Upwork job discovery and proposals
- Discover jobs matching owner-approved skills, service scope, minimum budget, preferred countries/time zones, and workload limits. Respect Upwork search, rate, and automation rules.
- Rank opportunities using relevance, client/job credibility signals available on-page, budget, scope clarity, competition signals, deadline, and estimated delivery effort. Record the source URL and observation time; do not fabricate client history or success probabilities.
- Draft a genuinely personalized proposal for each selected job, referencing its actual requirements and explaining a truthful, relevant approach. Do not mass-submit generic proposals, scrape private data, spam clients, or misrepresent the owner's availability or experience.
- The owner must approve the initial profile and proposal boundaries once. AETHER may submit routine, individually tailored proposals autonomously only within the explicitly enabled limits (daily cap, minimum budget, approved categories, and maximum workload). Pause for owner approval when a job requires unusual commitments, off-platform contact/payment, paid tests, sensitive data, or unclear terms.
- Track saved jobs, proposals, replies, interviews, active contracts, deadlines, milestones, submitted work, feedback, and realized earnings only when visible and verifiable.

### Fiverr seller operations
- Prepare seller profile, original gig listings, descriptions, search tags, packages, delivery times, FAQs, and original gig thumbnails based on owner-approved services and actual capabilities.
- Show a complete preview and obtain owner approval before the first gig is published. Routine low-risk edits may be autonomous within approved boundaries; pricing, package scope, delivery promises, or account changes outside those boundaries require approval.
- Monitor incoming orders and messages in the embedded browser. Draft or send routine replies only within owner-approved templates and factual boundaries. Do not accept an order that exceeds capacity, requires unsupported skills, requests prohibited work, or creates an unapproved price/deadline commitment.
- Prepare deliverables and quality-check files, links, spelling, completeness, and malware before delivery. The owner must approve final delivery for initial rollout; autonomous delivery may be enabled later only for clearly defined low-risk service types and limits.
- Track orders, revisions, deadlines, cancellations, disputes, reviews, and actual earnings. Never fabricate reviews, ratings, testimonials, or completed orders.

### Platform compliance, safety, and approval boundaries
- Use only platform-permitted workflows. Browser automation must not bypass platform restrictions, anti-bot systems, rate limits, identity checks, CAPTCHA, MFA, or security challenges. If a platform disallows a particular automated action, disable that action and provide a manual handoff.
- No fake accounts, false credentials, copied portfolios, fake reviews, mass proposals, unsolicited bulk messages, scraping of private data, or moving payments off-platform to evade platform protections.
- AETHER may autonomously perform owner-authorized research, matching, drafting, routine status tracking, and bounded communications. Require owner approval for contract acceptance, scope/price/deadline commitments outside the approved envelope, refunds, disputes, withdrawals, payout/bank changes, paid subscriptions, and account/security changes.
- Include a prominent pause control, per-platform enable/disable settings, daily proposal/message caps, an activity audit log, and clear manual-takeover states.

### Freelance acceptance tests
1. Identify the actual embedded browser engine and complete a manual-login test without exporting credentials or cookies.
2. Build a truthful sample profile draft from owner-provided facts and show a preview before publication.
3. Find a small set of matching public job/gig opportunities and record URLs, timestamps, and explainable relevance scores without fabricated metrics.
4. Generate distinct, requirement-specific proposal drafts; verify no generic bulk submission occurs.
5. Prepare a Fiverr gig draft with original assets and an owner review step.
6. Verify that platform restrictions, CAPTCHA/MFA, unclear commitments, and account challenges pause automation safely.
7. Track a test opportunity/order through its visible states and report only verifiable activity and earnings.


## FlowAI Guides — CEO traffic diagnosis and organic acquisition

Target site: `https://flowai-guides-site.pages.dev/` (the owner's second website).

### Daily diagnostic loop
- Treat traffic as unknown until a first-party analytics source is connected and its reporting window is stated. The prior owner-shared Cloudflare screenshot showed 0 visits and 0 page views over the last 24 hours; that is a historical observation, not a current live measurement.
- Check site availability over HTTPS, redirects, canonical URL, mobile rendering, page load failures, broken internal links, and whether important pages return successful responses.
- Verify Cloudflare Web Analytics is enabled for the correct Pages project and that the beacon/snippet is present on all intended pages. Confirm the correct project/domain and allow for reporting delay; do not infer zero traffic from a missing or uninstalled tracker.
- Inspect `robots.txt`, sitemap availability and validity, canonical tags, robots meta directives, accidental `noindex`, internal linking, duplicate/thin pages, and whether the sitemap is submitted in the owner's Google Search Console property.
- If Search Console is connected, separate indexing coverage, impressions, clicks, CTR, and average position by query/page/country. Distinguish "not indexed", "indexed but no impressions", "impressions but no clicks", and "visits not being measured". Never claim a Google ranking or index status without evidence from Search Console or a verifiable public check.
- Record each check with timestamp, source, exact URL/property, result, and evidence. Mark unavailable data as UNKNOWN, not zero.

### Organic traffic actions
- Build a site-specific content map around FlowAI Guides' actual subject matter and visitor intent; publish genuinely useful, original guides with clear titles, descriptions, internal links, examples, and relevant calls to action.
- Create concise, non-spam excerpts linking to the most relevant guide and share only in communities/platforms where promotion is permitted. Respect platform rules and posting limits; no bulk unsolicited DMs, comment spam, fake engagement, bots, traffic exchanges, autosurf, incentivized visits, or ad-click requests.
- Prioritize free SEO and organic distribution. Do not buy ads, paid tools, subscriptions, backlinks, or traffic without the owner's separate approval.
- Track real sessions, engaged visits, referrers, Search Console impressions/clicks, and conversions separately. Report before/after windows and do not promise a traffic volume or earnings outcome.

### CEO reporting and autonomy
- Add a dedicated "FlowAI Guides Traffic Audit" workstream to the CEO task queue with a daily health/indexing/analytics review and a weekly organic growth review.
- The CEO may fix safe, reversible site-owned issues (broken internal links, missing sitemap references, metadata, content navigation) through reviewed changes and tests. Require checks before deployment; do not modify DNS, domain ownership, security settings, analytics account access, or paid services without owner approval.
- Routine original organic content and permitted non-paid promotion may follow the owner's existing authorization and platform-specific safeguards. Never publish unsupported claims or duplicate low-value pages.
- Dashboard must show per-site analytics connection state, last checked time, measured traffic window, diagnostic findings, actions taken, and unresolved owner steps. If no analytics integration/property access exists, show "Analytics not connected / data unavailable" rather than fabricated live metrics.

### Acceptance criteria
- A test report identifies whether the site is reachable and whether analytics is actually measuring a test visit.
- A separate indexability report checks robots/sitemap/canonical/noindex and records which facts are verified versus unavailable.
- The CEO produces prioritized, evidence-linked causes and safe fixes, not a generic "SEO needed" message.
- A weekly report distinguishes measured traffic changes from estimates and records each organic distribution action.
- No traffic generation is considered successful unless real, non-incentivized visits are measured by a valid analytics source.
