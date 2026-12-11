# AETHER Freelance Marketplace Rollout

## Current implementation boundary

The authenticated freelance control-plane API is a planning and policy layer. It does not yet drive a live marketplace browser session. The isolated browser runtime remains a draft and must not be treated as production-ready until its worker runner, durable audit writer, host network controls, metadata protections, renderer sandbox and deployment recovery gates are independently verified.

## Registered accounts

The user reports that Upwork, Fiverr and Freelancer.com are logged in through the AETHER device browser. This is user-reported state only: the backend cannot inspect or verify Android WebView cookies or reuse a browser session. Status must therefore remain `USER_REPORTED_LOGGED_IN_NOT_VERIFIED` until a supported runtime confirms an authenticated session without exposing its secrets.

- Upwork: https://www.upwork.com/freelancers/~018d4bfb427b19cdc
- Fiverr: https://www.fiverr.com/ishfaq35000
- Freelancer.com: https://www.freelancer.com/u/Ishfaq35000?sb=t

Passwords, OTPs, recovery codes, cookies and session tokens must never be stored in the ordinary app database or returned by status APIs. Authentication must happen in an isolated persistent browser profile with the user entering credentials directly and completing MFA/CAPTCHA themselves.

## Workflow

1. Discover public listings and score fit against verified skills, portfolio and available time.
2. Audit profile completeness and prepare factual edits using only user-verified skills, work history and portfolio evidence.
3. Show a before/after preview; require explicit approval before publishing any public profile or portfolio change.
4. Draft proposals and routine client replies without inventing qualifications or making unapproved price, deadline, scope or legal commitments.
5. Build each accepted project in an isolated workspace; run tests and prepare a delivery checklist.
6. Keep client messages, project status and verified income evidence auditable.
7. Require explicit human approval before proposal submission, rate commitments, contract or milestone acceptance, external delivery, paid services, refunds or withdrawals.

Platform anti-bot challenges must be completed by the user; never bypass them.

## API

- `GET /api/freelance/status`: marketplace links, user-reported login state and capability boundaries.
- `POST /api/freelance/policy/check`: evaluate a proposed action without executing it.
- `POST /api/freelance/tasks`: queue an internal Meridian Freelance task in the existing Paperclip task system.

All endpoints require the existing AETHER backend bearer authentication. Browser execution remains disabled until the separate runtime security gates pass. A logged-in WebView alone does not enable backend automation.
