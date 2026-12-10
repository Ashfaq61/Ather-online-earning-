# AETHER daily trending publisher

Scheduled workflow: at most one original article per day for FlowAI Guides and BrightNest Energy. It reads public Google Trends RSS signals for GB, DE, FR, NL, ES, IT and IE, selects a relevant signal independently for each site, then asks the existing AETHER Railway backend to draft the article. The backend uses the already-configured `AETHER_LLM_API_KEY`; no second provider key is required. GitHub Actions authenticates to the drafting endpoint with a short-lived GitHub OIDC token restricted to this repository, production branch and workflow. The backend validates official-source domains before returning content.

The workflow adds each article to its site's homepage cards and sitemap. A commit to `ceo/europe-content-sites-free-v1` triggers existing Cloudflare Pages production deployments.

## Configuration

No new AI-provider secret is required. The existing AETHER Railway production service must retain `AETHER_LLM_API_KEY`, `AETHER_LLM_BASE_URL` and `AETHER_LLM_MODEL` (the backend already reads these). GitHub Actions needs `contents: write` and `id-token: write`; the workflow declares both. Cloudflare Pages must deploy from `ceo/europe-content-sites-free-v1`.

## Editorial limits

- Maximum one article per site per Brussels calendar day.
- If no relevant trend or two approved official source links are unavailable, that site's post is skipped.
- Trend signals are editorial hints, not search-volume evidence or a promise of traffic.
- No paid promotion, ad clicks, account changes, payment actions or outreach.
- Scheduled GitHub workflows are best-effort, not a 24/7 uptime guarantee.
- Schedule is 05:15 UTC: 06:15 in Brussels winter and 07:15 in summer because GitHub cron does not shift for daylight saving time.
