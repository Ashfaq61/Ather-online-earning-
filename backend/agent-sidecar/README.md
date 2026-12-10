# AETHER Browser Agent Sidecar

This package contains two separately run services:
- `health_server.py`: authenticated readiness and task-policy control API on port 8090.
- `egress_proxy.py`: task-scoped HTTP CONNECT proxy on port 8888.

Browser task execution remains disabled. These services issue and enforce short-lived network credentials; they do not run Browser Use tasks.

## Task credential lifecycle

The Node API calls the sidecar over the private service URL `http://agent-sidecar:8090`. Configure these secrets only in the backend runtime:
- `AETHER_SIDECAR_URL=http://agent-sidecar:8090`
- `AETHER_SIDECAR_TOKEN=<random secret, at least 32 characters>`

The same `AETHER_SIDECAR_TOKEN` is configured on the sidecar. Never pass it to a browser worker or return it to a user.

Authenticated sidecar endpoints:
- `POST /tasks/issue`: body `{"task_id":"...","allowed_domains":["example.com"],"ttl_seconds":900}`; returns a one-time `proxy_token`.
- `POST /tasks/revoke`: body `{"task_id":"..."}`; revokes one task.
- `POST /tasks/revoke-all`: removes all active task credentials for emergency stop.

Authenticated Node API routes:
- `POST /api/agents/tasks/:id/egress/issue`: body `{"allowedDomains":["example.com"],"ttlSeconds":900}`; returns the task's one-time proxy token to the authenticated coordinator caller.
- `POST /api/agents/tasks/:id/egress/revoke`: revokes one task.
- `POST /api/agents/tasks/egress/revoke-all`: revokes every task token.

Each credential is generated randomly, returned once, and stored only as a SHA-256 digest. The proxy reloads the policy store on each CONNECT request, verifies the task credential, checks the task-specific exact hostname/subdomain allow-list, validates DNS answers, and connects to a pinned public sockaddr. Policies allow 1–50 domains and expire after 30–3,600 seconds. IP literals and wildcard domains are rejected. The emergency-stop API attempts revoke-all and reports whether revocation succeeded.

## Shared policy store

The sidecar control API and proxy must read the same `EGRESS_TASK_POLICY_FILE`. In a real deployment, mount one private shared volume into both containers. The sidecar needs write access; the proxy must mount it read-only. Use a dedicated group and directory permissions so only these two services can access the policy file. The file contains credential digests, not raw proxy passwords. Do not expose the policy volume to the browser worker.

## Build

```sh
docker build -t aether-agent-sidecar backend/agent-sidecar
docker build -f backend/agent-sidecar/Dockerfile.egress -t aether-egress-proxy backend/agent-sidecar
```

## CI-only network integration

`compose.agent-egress.yml` is a test harness, not a production deployment. It creates:
- a browser test container on an internal Docker network with no normal external route;
- an egress proxy attached to that internal network and a separate outbound network;
- a short-lived test policy volume that is read-only inside the proxy.

Run from repository root:

```sh
export AETHER_PROXY_TOKEN="$(python -c 'import secrets; print(secrets.token_urlsafe(36))')"
docker compose -f compose.agent-egress.yml up -d --build
docker compose -f compose.agent-egress.yml exec -T browser-network-test python /tests/integration_test_network.py
docker compose -f compose.agent-egress.yml down --volumes --remove-orphans
```

CI verifies direct public-IP TCP and UDP DNS denial, absence of a default route in the browser namespace, approved HTTPS through the proxy, task-domain denial, and invalid task-credential rejection. Unit tests cover issue/revoke/revoke-all and expiry.

## Security and rollout limits

- The Node coordinator can issue/revoke task credentials, but Browser Use is not yet wired to the proxy or task lifecycle. Browser Use 1.0.11's local Chromium API does not expose a local proxy option; safe integration needs a reviewed CDP/Chromium launcher plus per-task proxy-auth adapter, or transparent network-level enforcement. Do not pass credentials to model-generated code.
- `GET /ready` performs a bounded three-second check against the private Ollama `/api/tags` endpoint and confirms the configured model is present. This still does not enable execution.
- CI Docker isolation does not prove host firewall rules or every bypass path on the target deployment. Host-level default-deny egress, DNS/DoH/UDP bypass testing, redirect revalidation, cancellation/worker teardown, and audit correlation still need real-environment verification.
- Do not publish ports 8090 or 8888 publicly. Basic proxy authentication is not encrypted; use it only on a private isolated network.
- No paid infrastructure or external API is required by these changes. No production deployment is performed.

Keep browser execution disabled until the complete rollout gate in `docs/AGENT_EGRESS_PROXY_DESIGN.md` is met.
