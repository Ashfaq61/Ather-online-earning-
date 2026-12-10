# AETHER Browser Agent Sidecar

This package contains the coordinator sidecar, task-scoped egress proxy, and isolated Chromium worker adapter:
- `health_server.py`: authenticated readiness and task-policy control API on port 8090.
- `egress_proxy.py`: task-scoped HTTP CONNECT proxy on port 8888.
- `chromium_proxy.py`: launches headless Chromium with a private loopback-only CDP port, pins all browser traffic to the egress proxy, and attaches Browser Use 1.0.11 through `Browser(cdp_url=...)`.
- `Dockerfile.worker`: non-root Browser Use + Chromium worker image with Debian's `chromium-sandbox` helper.
- `docker_task_adapters.py`: Docker Engine adapter that creates one internal network, peer-bound proxy, and hardened worker container per task.\n- `audit_store.py`: SQLite WAL audit journal with immutable rows, SHA-256 hash chaining, schema-limited metadata, and integrity verification.

The worker container drops all Linux capabilities, uses a read-only root filesystem, a bounded temporary filesystem, and `no-new-privileges`. The GitHub-hosted CI runner blocks Chromium's user-namespace sandbox, so the test harness sets both `AETHER_CONTAINER_ISOLATED=true` and `AETHER_CHROMIUM_NO_SANDBOX=true`; the launcher honors `--no-sandbox` only when both are explicitly set. Production must leave these flags unset and verify Chromium's renderer sandbox (or run the worker inside a suitable gVisor/VM boundary). Browser task execution remains disabled until this production sandbox gate passes.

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

Each credential is generated randomly, returned once, and stored only as a SHA-256 digest. The proxy reloads the policy store on each CONNECT request, checks the task-specific exact hostname/subdomain allow-list, validates DNS answers, and connects to a pinned public sockaddr. It supports either token authentication or peer-bound mode. In peer-bound mode, a task-specific proxy is attached to a dedicated private network and accepts connections only from the worker's exact static IP; the worker receives no proxy password or coordinator secret. Policies allow 1–50 domains and expire after 30–3,600 seconds. IP literals and wildcard domains are rejected. The emergency-stop API attempts revoke-all and reports whether revocation succeeded. The proxy rechecks task policy during every active tunnel and closes a revoked or expired tunnel on its next one-second relay poll.

## Browser Use CDP proxy adapter

`IsolatedChromium` launches Chromium with:
- `--proxy-server=http://egress-proxy:8888` and loopback bypass explicitly disabled;
- QUIC and non-proxied WebRTC UDP disabled;
- browser DNS resolution restricted to the proxy service name;
- a random CDP port bound only to 127.0.0.1;
- a disposable profile and no proxy/coordinator credentials in the Browser Use process.

It then attaches Browser Use 1.0.11 using `Browser(cdp_url=...)`, with the task hostname allow-list and IP-address blocking enabled. Peer-bound proxy mode is preferred for this adapter because Browser Use's Python REPL can read files and environment variables in its worker process; a proxy password must therefore never be placed in that process. Production must use one private proxy/network per task and pin the worker IP at the network layer.

The CI integration test starts this Chromium adapter, attaches Browser Use through CDP, opens `https://example.com` through the proxy, and verifies that `example.org` is denied. It also asserts that no proxy token is present in the browser worker environment.

## Docker per-task provisioning adapter

`DockerTaskAdapters` is now implemented against the pinned Docker SDK (`docker==7.1.0`). It creates a fresh internal IPv4 bridge for each task, assigns fixed worker/proxy peer addresses, starts a task-dedicated proxy, and connects only that proxy to the configured outbound Docker network. The worker is attached only to the task's internal network. Worker and proxy containers use digest-pinned images, read-only root filesystems, all capabilities dropped, `no-new-privileges`, bounded memory/PIDs, and no worker environment variables containing coordinator or proxy credentials. The worker image installs only `requirements.worker.txt` (Browser Use and Playwright). The sidecar image also contains no Docker SDK. Only a separately operated, trusted coordinator may install `requirements.coordinator.txt` (`docker==7.1.0`) and load `DockerTaskAdapters`; never mount the Docker socket into the Browser Use worker or public-facing sidecar.

The policy directory is mounted read-only into the proxy (not the policy file itself), because policy updates use atomic file replacement. Policy revocation runs before worker/proxy/network teardown. If Docker refuses to remove a network, its subnet remains reserved rather than being reused.

**Important:** the adapter requires an independently configured `worker_runner` callback and durable `audit_writer`; it fails closed if either is absent. It does not assert host firewall or metadata protections, and it does not automatically set the six `ProductionGates`. Docker socket access is root-equivalent and must remain inside a trusted coordinator. A real Browser Use task runner, Ollama reachability design, host firewall/metadata enforcement, and renderer sandbox verification remain required before live execution. The SQLite audit writer is implemented, but production durability still requires a persistent, access-controlled, backed-up volume and deployment-level recovery tests.

## Shared policy store

The sidecar control API and proxy must read the same `EGRESS_TASK_POLICY_FILE`. In a real deployment, mount one private shared volume into both containers. The sidecar needs write access; the proxy must mount it read-only. Use a dedicated group and directory permissions so only these two services can access the policy file. The file contains credential digests, not raw proxy passwords. Do not expose the policy volume to the browser worker.

## Build

```sh
docker build -t aether-agent-sidecar backend/agent-sidecar
docker build -f backend/agent-sidecar/Dockerfile.egress -t aether-egress-proxy backend/agent-sidecar
docker build -f backend/agent-sidecar/Dockerfile.worker -t aether-browser-worker backend/agent-sidecar
```

## CI-only network integration

`compose.agent-egress.yml` is a test harness, not a production deployment. It creates:
- a browser test container on an internal Docker network with no normal external route;
- an egress proxy attached to that internal network and a separate outbound network;
- a short-lived test policy volume that is read-only inside the proxy.

Run from repository root:

```sh
docker compose -f compose.agent-egress.yml up -d --build
docker compose -f compose.agent-egress.yml exec -T browser-network-test python /tests/integration_test_network.py
docker compose -f compose.agent-egress.yml down --volumes --remove-orphans
```

CI verifies direct public-IP TCP and UDP DNS denial, absence of a default route in the browser namespace, peer-IP-bound proxy authorization, approved HTTPS through the proxy, task-domain denial, and a real Chromium + Browser Use CDP navigation through the proxy. Unit tests cover issue/revoke/revoke-all, expiry, peer identity and launcher flags.

## Security and rollout limits

- Browser Use 1.0.11 is attached through the CDP/Chromium launcher. The Docker adapter now provisions per-task network/proxy/worker resources, but execution remains disabled until the worker runner and all production gates are implemented and independently verified.
- `GET /ready` performs a bounded three-second check against the private Ollama `/api/tags` endpoint and confirms the configured model is present. This still does not enable execution.
- CI Docker isolation does not prove host firewall rules or every bypass path on the target deployment. Host-level default-deny egress, DNS/DoH/UDP bypass testing, redirect revalidation, cancellation/worker teardown, and audit correlation still need real-environment verification.
- Do not publish ports 8090 or 8888 publicly. Peer-bound proxy mode has no browser password; it is safe only when the private network is dedicated to exactly one worker and its proxy, and the proxy verifies the worker's exact assigned IP.
- No paid infrastructure or external API is required by these changes. No production deployment is performed.

Keep browser execution disabled until the complete rollout gate in `docs/AGENT_EGRESS_PROXY_DESIGN.md` is met.

## Per-task orchestration contract

`task_orchestrator.py` provides a fail-closed lifecycle coordinator. It requires all six production gates (host default-deny, metadata blocking, renderer sandbox, bypass testing, Ollama model verification, durable audit) before it will accept an execution request. It verifies task peer identity, hardened worker flags, and credential isolation; revokes policy before resource cleanup; and treats cleanup/audit failures as task failure.

CI and mock adapters do not prove production gates. Do not mark the gates true without evidence from the target environment.

## Tamper-evident audit journal

The trusted coordinator can construct `SQLiteAuditWriter("/var/lib/aether/audit.sqlite3")` from `audit_store.py` and inject it as `DockerTaskAdapters(audit_writer=writer)`. The coordinator must mount `/var/lib/aether` as a persistent private volume with restricted ownership and backups. The writer uses SQLite WAL with FULL synchronous mode, immutable-row triggers, a sequential SHA-256 hash chain, bounded metadata fields, and a startup integrity scan. It deliberately rejects prompts, URLs, page contents, and arbitrary fields. Call `writer.verify()` during deployment health checks and before recovery; store backups separately because local hash chaining does not prevent a privileged host administrator from replacing the entire database and chain. A container-local ephemeral filesystem does not satisfy the production durable-audit gate.


## Optional Browserless remote-browser connector (not execution-enabled)

browserless_provider.py adds a bounded Browser Use 1.0.11 CDP connector for the Browserless hosted browser:
- Set BROWSERLESS_TOKEN only in the Railway API service's secret variables. Never print or return it.
- Optional BROWSERLESS_REGION is restricted to ams, lon, or sfo; default is ams.
- Browserless Free sessions are capped here at 100 seconds (below the documented two-minute plan maximum).
- The connector accepts only 1–10 explicit public hostnames and configures Browser Use's domain allow-list and IP-address blocking.
- Session teardown runs through the async context manager / close().

**This is a connector primitive, not a production task runner.** Browserless runs outside AETHER's Docker task network, so the existing peer-bound proxy, default-deny host firewall, metadata blocking, and DNS pinning do not apply to it. Do not use it for logins, passwords, OTPs, payments, payouts, account settings, or any sensitive workflow. Do not set executionAvailable=true or bypass ProductionGates based on this connector. A live authenticated connection test and independent redirect/egress controls are still required before even public read-only task execution is enabled.
