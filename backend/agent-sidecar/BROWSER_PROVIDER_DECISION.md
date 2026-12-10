# Browser provider decision (AETHER)

**Status:** Keep Browser Use as the current bounded CDP connector; do not enable autonomous task execution.

## Existing implementation

AETHER already has a Browser Use 1.0.11 connector in `backend/agent-sidecar`, including:
- a bounded Browserless CDP adapter for short public read-only experiments;
- a separate Chromium worker + per-task egress proxy architecture;
- explicit domain allow-lists and IP-address blocking;
- fail-closed production gates and a test-only isolated Docker topology.

The Browserless adapter is only a transport primitive. It is not a trusted task runner or a substitute for the isolated worker architecture. Browserless token-backed connectivity has not been proven in the target deployment.

## Evaluation: Vercel agent-browser

Reviewed the upstream Vercel Labs `agent-browser` project and its v0.45.0 release (25 Nov 2026). It is an Apache-2.0 native CLI for AI browser agents. It exposes page snapshots, element references, interaction commands, and can operate local Chrome and Firefox (Firefox through WebDriver BiDi).

Decision: do not add it as a second production browser engine now. It overlaps with the existing Browser Use + Playwright/CDP worker, would add another browser lifecycle and security surface, and does not by itself provide AETHER's per-task network isolation, metadata blocking, durable audit, or production gate evidence. It may be used as a separate developer QA tool after a small local compatibility test, but it must not receive production credentials or bypass the existing task policy.

Upstream:
- https://github.com/vercel-labs/agent-browser
- https://github.com/vercel-labs/agent-browser/releases

## Evaluation: Microsoft Fara 1.5 on Hugging Face

Reviewed Microsoft's official Fara 1.5 model family and Hugging Face model cards. Fara is a screenshot-driven computer-use model family (4B, 9B, and 27B variants), not a browser runtime. The 27B model card recommends vLLM and multiple GPUs with substantial memory; it is not suitable for AETHER's current free/low-resource Android or Railway deployment. The model card also directs users to the official Fara CLI or Magentic-Lite harness.

Decision: do not add Fara to AETHER's selectable production models yet. Reconsider only after an actual inference endpoint, hardware budget, model license review, and end-to-end browser action tests are available. Never imply that a Hugging Face model repository is a free hosted inference endpoint.

Upstream:
- https://github.com/microsoft/fara
- https://huggingface.co/microsoft/Fara1.5-4B
- https://huggingface.co/microsoft/Fara1.5-27B

## Cloudflare Browser Run evaluation

Cloudflare Browser Run is a credible no-cost option for short, stateless browser actions. Its published Workers Free allowance is 10 browser minutes per day and 3 concurrent browser sessions. Its free-plan browser timeout is 60 seconds, and browser instances are rate-limited. See:
- https://developers.cloudflare.com/browser-run/pricing/
- https://developers.cloudflare.com/browser-run/limits/

This is useful for bounded fetch/render/screenshot-style tasks, but it is not a drop-in replacement for AETHER's long-running Browser Use worker. The published quota is too small for continuous agent work. The documentation reviewed here does not establish that Browser Run supplies AETHER's required per-task network policy, metadata blocking, host default-deny, or durable audit guarantees. Those controls must not be inferred from the fact that the browser runs on Cloudflare.

## Decision and rollout

1. Keep Browser Use as the single browser runtime for AETHER's isolated worker.
2. Keep Browserless only as a bounded, optional CDP experiment; do not claim live authenticated connectivity until a real token-backed test is recorded.
3. Do not add agent-browser or Fara as production dependencies until they pass an explicit compatibility and security review.
4. Consider Cloudflare Browser Run only as a separate, opt-in adapter for short, read-only research tasks, with an explicit daily usage budget and independent URL/redirect validation.
5. Do not route logins, passwords, OTPs, payments, payouts, account-security changes, or other sensitive actions through third-party browser sessions.
6. Keep all six production gates fail-closed. CI success is not production security evidence.
7. Do not enable production task execution until the trusted coordinator/worker runner, model endpoint, persistent audit, and target-environment security tests are all verified.

No production services, secrets, billing settings, account settings, Android signing identity, or live deployments are changed by this decision record.
