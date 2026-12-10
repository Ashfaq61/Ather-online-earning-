# AETHER Freelance Marketplace Rollout

## Current implementation boundary

The authenticated freelance control-plane API is a planning and policy layer. It does not yet drive a live marketplace browser session. The existing isolated browser runtime branch remains a draft and must not be treated as production-ready until its worker runner, durable audit writer, host network controls, metadata protections, renderer sandbox and deployment recovery gates are independently verified.

## Registered accounts

- Upwork: profile link is known; the user reports that the login is saved on their device. The backend cannot inspect or reuse an Android WebView/browser session, so it reports this as user-reported and unverified.
- Fiverr: profile link is known; login is still required in the AETHER browser.
- Freelancer.com: profile link is known; login is still required in the AETHER browser.

Passwords, OTPs, recovery codes, cookies and session tokens must never be stored in the ordinary app database or returned by status APIs. Once a production browser runtime exists, authentication must happen in an isolated persistent browser profile with the user entering credentials directly and completing MFA/CAPTCHA themselves.

## Workflow

1. Discover public listings and score fit against verified skills, portfolio and available time.
2. Draft proposals and routine client replies using only verified facts.
3. Build each accepted project in an isolated workspace; run tests and prepare a delivery checklist.
4. Keep client messages, project status and verified income evidence auditable.
5. Require explicit human approval before proposal submission/rate commitments, contract or milestone acceptance, external delivery, paid services, refunds or withdrawals.

Routine communication must not make unapproved price, deadline, scope, qualification or legal commitments. Platform anti-bot challenges must be completed by the user; never bypass them.

## API

- `GET /api/freelance/status`: marketplace links, user-reported login state and capability boundaries.
- `POST /api/freelance/policy/check`: evaluate a proposed action without executing it.
- `POST /api/freelance/tasks`: queue an internal Meridian Freelance task in the existing Paperclip task system.

All endpoints require the existing AETHER backend bearer authentication. Browser execution remains disabled until the separate runtime security gates pass.
