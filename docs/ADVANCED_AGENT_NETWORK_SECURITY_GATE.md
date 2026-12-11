# Advanced Agent Runtime — Network Security Gate

## Current status (2026-12-10)

**Browser task execution remains disabled.** CI validates the isolated Docker test topology and Browser Use CDP adapter, but this does not attest to the production host, installed Ollama model, or deployed network policy.

### Implemented and CI-tested

- Fail-closed hostname and DNS policy: exact host/subdomain matching, IP-literal rejection, public-address validation, IPv4-mapped IPv6 rejection, and rejection of mixed safe/unsafe DNS answer sets.
- Pinned outbound connections: the proxy connects to the validated sockaddr instead of resolving the hostname again.
- Task-scoped proxy authorization: short-lived random credentials, digest-only persistence, task allow-lists, expiry, individual revocation, revoke-all, and active-tunnel termination after revocation/expiry.
- HTTPS CONNECT only on port 443; per-task hostname allow-list and metadata-only proxy audit events.
- CI network topology: browser test container has no default route, direct public TCP and UDP DNS are denied, and approved HTTPS succeeds only through the proxy. Unapproved domains and invalid credentials are rejected.
- Browser Use 1.0.11 attaches to Chromium through a loopback-only CDP endpoint. Chromium is pinned to the proxy, QUIC and non-proxied WebRTC UDP are disabled, and the worker receives no proxy password or coordinator token.
- Worker image runs non-root with dropped capabilities, read-only root filesystem, bounded temporary storage, and no-new-privileges. CI-only `--no-sandbox` opt-in is not permitted unless the test isolation flags are both explicitly set.
- Backend task contract validates task size, explicit hostnames, step/time bounds, and manual approval barriers. Wildcard domains are rejected.
- The legacy in-process `/api/browser/inspect` route now returns 503 and cannot launch an unrestricted Playwright browser.
- Sidecar readiness performs a bounded request to the fixed private Ollama service and checks that the configured model is listed. Execution remains disabled regardless of readiness.

### Not yet implemented or not proven in production

- A real task orchestrator that provisions a separate proxy/network and worker for every task, pins the worker peer IP, attaches Browser Use to that task's proxy, and reliably tears everything down on completion, timeout, cancellation, or emergency stop.
- A separate proxy-auth bridge / peer-bound deployment wiring. Raw proxy credentials must never enter the Browser Use process, its prompt, or page context.
- Production host-level default-deny firewall and cloud metadata blocking. Docker CI network isolation is not proof of the target host's firewall.
- Production renderer sandbox verification (or an approved gVisor/VM boundary). The CI-only no-sandbox exception must not leak into production.
- End-to-end redirect, DNS-change, IPv6, WebSocket, download/upload, DoH, and alternate-protocol bypass acceptance tests against the actual deployment.
- Verified Ollama service and model availability in the intended runtime environment.
- Full append-only task audit correlation across task creation, navigation, model calls, approval/denial, cancellation, and teardown.
- End-to-end cancellation and concurrency/resource-limit tests for real worker processes.

## Required network architecture before execution

1. Keep the sidecar, browser, and model on private container networks. Do not publish sidecar, browser debugging, CDP, or Ollama ports to public interfaces.
2. Give each task a dedicated private worker/proxy network. The proxy must authorize only the worker's pinned peer address and the task's active policy.
3. Apply host-level default-deny egress. The browser must not have unrestricted direct egress and must not reach Ollama, backend APIs, Docker socket, host services, or other tasks.
4. Resolve destination names at the egress layer, validate every IPv4/IPv6 answer, reject private/reserved/metadata ranges, and connect to the validated address. Every redirect/new connection must pass the same policy.
5. Default to HTTPS/443. Block unapproved protocols, raw sockets, non-proxied UDP, and direct DNS/DoH paths.
6. Run the browser as non-root with renderer sandboxing or a suitable VM/gVisor boundary, no host mounts, no Docker socket, bounded CPU/memory/PIDs/disk/time, and a disposable per-task workspace.
7. Keep credentials outside prompts and browser page context. Require user action for passwords, OTPs, CAPTCHA, identity checks, and account-security changes.
8. Provide server-side cancellation and emergency stop that terminate the worker and revoke the task's egress policy. Record redacted audit events for every important state transition.

## Acceptance criteria before enabling execution

- A production deployment review proves host-level default-deny egress, private task network isolation, and metadata-service blocking.
- The browser worker cannot reach loopback, private services, metadata, Ollama, backend credentials, Docker socket, host services, or another task directly.
- The per-task orchestrator provisions and tears down worker, proxy, policy, and credentials on success, error, timeout, cancellation, and emergency stop.
- Redirects, DNS answer changes, IPv4/IPv6, WebSocket, DoH, downloads/uploads, and alternate-protocol attempts are tested against the actual deployment.
- Browser renderer sandboxing and resource limits are verified in production; CI-only no-sandbox flags are absent.
- Task contracts, approval gates, audit correlation, concurrency limits, and cancellation are implemented and tested end to end.
- Ollama and the configured model are reachable only on the private model network and pass the readiness check.
- CI passes, followed by a safe public-site demo with no account login, payments, publishing, or sensitive data.

## Safe rollout sequence

1. Complete the per-task orchestrator and peer-bound proxy/network provisioning.
2. Deploy only to a private test environment with host firewall rules and a real Ollama model.
3. Run the full network bypass, cancellation, resource-limit, and audit acceptance suite.
4. Review the production security evidence and keep execution disabled if any gate is unverified.
5. Enable only a low-risk public documentation task first; expand capabilities only after separate review.

