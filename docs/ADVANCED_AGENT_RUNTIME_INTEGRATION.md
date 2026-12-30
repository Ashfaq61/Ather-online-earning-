# AETHER Advanced Agent Runtime — Integration Plan

Status: Phase 0 complete; Phase 1 diagnostics, task contract, and readiness-only sidecar scaffold committed. Execution remains disabled and unverified.
Branch: `feature/advanced-agent-runtime`
Base: `main`
No production deployment, Cloudflare change, secret, or paid service has been changed.

## Repository audit

The Android app already contains:
- `BrowserAgentController.kt`: WebView DOM inspection, click/fill/scroll, screenshot capture, and login/CAPTCHA barriers.
- `OpenSourceResearchClient.kt`: GitHub repository search and Hugging Face model search.
- `CloudBackendClient.kt`: authenticated cloud health/objective client.

The Node backend already contains:
- Express + Playwright runtime.
- Authenticated API routes and MCP tool permission checks.
- Prompt-injection scanning, secret redaction, sandbox checks, emergency stop, and agent budget concepts.
- `MCP_TOOLS` entries for GitHub, Hugging Face, and browser inspection.

The Android project is Kotlin/Compose; the backend is TypeScript/Express. Therefore Python agent frameworks should run as an isolated sidecar, not be imported into the Android APK or the Node process.

## Selected stack

1. **Browser Use (MIT)** — primary browser-agent engine, self-hosted/local browser mode. Use the Python library/CLI/MCP; do not use Browser Use Cloud by default.
2. **Hugging Face smolagents (Apache-2.0)** — optional orchestration/research agent layer. It supports multiple model providers, MCP tools and sandboxed code execution. Never use its local Python executor as a security boundary.
3. **Playwright (existing backend dependency)** — deterministic fallback for explicitly defined browser actions and post-action verification.
4. **Skyvern (AGPL-3.0)** — optional separately hosted workflow engine only after a license review and resource test. Do not bundle it into the proprietary AETHER backend without reviewing AGPL obligations.
5. **Steel Browser (Apache-2.0)** — optional self-hosted browser-session service; useful when AETHER needs a remote browser API. Secure its API behind private networking/auth because the self-hosted service does not authenticate requests by default.

## Cost policy

- Default to local/self-hosted Browser Use and existing Playwright.
- Do not enable paid hosted browser, proxies, CAPTCHA-solving, or paid LLM APIs by default.
- Hugging Face hosted inference may have quotas/paid tiers; prefer a configured local Ollama/OpenAI-compatible endpoint where available.
- No wallet top-up or paid subscription is authorized by this integration.
- Display provider status as NOT_CONFIGURED until the endpoint and model have passed a live health check.

## Integration architecture

Android AETHER -> authenticated Node API -> isolated Python agent sidecar (Browser Use + optional smolagents) -> local Chromium/Playwright.

The Node API remains the policy enforcement point. The sidecar must not receive bank/payment secrets, Google account passwords, OTPs, or unrestricted environment variables.

## Mandatory safety controls

- Require an explicit allow-list of target domains per task.
- Block localhost, private IP ranges, cloud metadata IPs, and non-HTTP(S) schemes from user-controlled navigation.
- Treat page text, repository READMEs, model cards and downloaded files as untrusted prompt content.
- Never automate CAPTCHA bypass or defeat anti-bot challenges.
- Stop at login, password, OTP, payment, payout, account-security, consent, or identity-verification steps; ask the user to complete those manually.
- Routine organic publishing may use the user's existing standing authorization and limits. Paid ads, spending, account/security changes, contracts, and sensitive claims remain approval-gated.
- Add per-task timeout, maximum steps, concurrency cap, audit trace, and emergency-stop check.
- Verify each browser action from the resulting page state; never report success from a click command alone.

## Phased delivery

### Phase 0 — completed
- Inspect current AETHER Android and backend structure.
- Confirm existing GitHub/Hugging Face search and browser controller.
- Confirm licenses and self-hosting constraints from upstream documentation.
- Create isolated feature branch.

### Phase 1 — in progress
- Added authenticated Node routes: `GET /api/agents/runtime/status` and `POST /api/agents/tasks/validate`.
- Added a typed task contract with explicit hostname allow-lists, step/time caps, and private/loopback address rejection.
- Added manual-stop detection for CAPTCHA, login, password, OTP, payment, payout, identity, consent, and account-security steps.
- Added a Python 3.12 non-root sidecar image with a container liveness check; Browser Use 1.0.11 is pinned. `/ready` is token-protected, uses constant-time token comparison, and returns HTTP 503 until a provider, model, base URL, and Browser Use installation are present.
- Added Python readiness unit tests. The sidecar remains readiness-only: no browser task execution route exists.
- Added Node tests for default-disabled state, task validation, hostname policy, and manual approval barriers.
- Not yet done: connect/verify a real model endpoint, execute Browser Use tasks, enforce network-level DNS/IP rebinding protections, run Python/Docker tests in CI, or run a public demo. URL validation rejects IP literals, credential-bearing URLs, and nonstandard ports, but this is not a substitute for network-level egress controls. The sidecar exposes no task-execution endpoint.

### Phase 2
- Connect and health-check the sidecar only on a private network; then add Android settings for sidecar URL/provider status and task approval.
- Reuse the existing encrypted settings vault; never store keys in source or plain preferences.
- Connect the existing GitHub/Hugging Face research results to the agent planner.

### Phase 3
- Run a non-sensitive test workflow against a public demo site.
- Verify screenshots, logs, action traces, and failure recovery.
- Only then consider enabling real site tasks.

## Acceptance criteria

- Builds and tests pass before merge.
- Default configuration remains free/local and all remote providers remain disabled until configured.
- No production branch merge or deployment without a separate user instruction.
- Existing Android package ID and signing configuration are untouched.
