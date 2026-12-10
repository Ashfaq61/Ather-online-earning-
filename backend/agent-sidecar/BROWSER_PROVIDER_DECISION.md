# Browser provider decision (AETHER)

**Status:** Keep Browserless as the current bounded CDP connector; do not enable autonomous task execution.

## Why Browserless remains the current connector

- AETHER already has a Browserless connector implementation and a Railway-held `BROWSERLESS_TOKEN`.
- The connector is deliberately only a CDP transport primitive. It is not an LLM, task runner, or network-isolation boundary.
- Switching browser vendors would not remove the production requirements for a trusted worker coordinator, per-task egress enforcement, model availability, durable audit, and independently verified sandboxing.

## Cloudflare Browser Run evaluation

Cloudflare Browser Run is a credible no-cost option for short, stateless browser actions. Its published Workers Free allowance is **10 browser minutes per day** and **3 concurrent browser sessions**. Its free-plan browser timeout is **60 seconds**, and browser instances are rate-limited. See:
- https://developers.cloudflare.com/browser-run/pricing/
- https://developers.cloudflare.com/browser-run/limits/

This is useful for bounded fetch/render/screenshot-style tasks, but it is not a drop-in replacement for AETHER's long-running Browser Use worker. The published quota is too small for continuous agent work. The documentation reviewed here does not establish that Browser Run supplies AETHER's required per-task network policy, metadata blocking, host default-deny, or durable audit guarantees. Those controls must not be inferred from the fact that the browser runs on Cloudflare.

## Decision

1. Keep the existing Browserless connector for bounded CDP experiments; do not claim its live authenticated connectivity until a real token-backed test is recorded.
2. Consider Cloudflare Browser Run only as a separate, opt-in adapter for short, read-only research tasks, with an explicit daily usage budget and independent URL/redirect validation.
3. Do not route logins, OTPs, payments, payouts, account-security changes, or other sensitive actions through either provider.
4. Keep all six production gates fail-closed. CI success is not production security evidence.
5. Do not enable production task execution until the trusted coordinator/worker runner, model endpoint, persistent audit, and target-environment security tests are all verified.

No production services, secrets, billing settings, or account settings are changed by this decision record.
