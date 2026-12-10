# AETHER daily trending publisher

Scheduled workflow: one original article per day for FlowAI Guides and BrightNest Energy. It reads public Google Trends RSS signals for GB, DE, FR, NL, ES, IT and IE, selects a relevant signal independently for each site, asks an OpenAI-compatible model to draft an educational article, validates structure and requires at least two HTTPS source links from site-specific official/primary-source domain allow-lists. It updates the site homepage cards and sitemap. A commit to the production content branch triggers existing Cloudflare Pages deployments.

## Required repository configuration

Add `AETHER_LLM_API_KEY` as a GitHub Actions repository secret. Optional repository variables:
- `AETHER_LLM_BASE_URL` (default Groq OpenAI-compatible endpoint)
- `AETHER_LLM_MODEL` (default `llama-3.3-70b-versatile`)

The workflow uses GitHub's built-in `GITHUB_TOKEN` to commit. Repository Actions settings must allow workflow commits, and Cloudflare Pages must deploy from `ceo/europe-content-sites-free-v1`.

## Limits

- Maximum one article per site per Brussels calendar day.
- If no relevant regional trend or two approved official source links are unavailable, that site's post is skipped.
- Trend signals are not search-volume evidence or a promise of traffic.
- No paid promotion, ad clicks, account changes, payment actions or outreach.
- GitHub scheduled workflows are best-effort, not a 24/7 uptime guarantee.
- Schedule is 05:15 UTC: 06:15 in Brussels winter and 07:15 in summer because GitHub cron does not shift for daylight saving time.
