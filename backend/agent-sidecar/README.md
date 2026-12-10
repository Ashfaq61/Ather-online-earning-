# AETHER Browser Agent Sidecar

The sidecar image contains the readiness service; the lightweight `Dockerfile.egress` image contains the standalone proxy. Neither enables browser task execution:
- `python health_server.py` starts the private readiness-only endpoint on 8090.
- `python egress_proxy.py` starts the standalone HTTP CONNECT proxy on 8888.

## Build
```sh
docker build -t aether-agent-sidecar backend/agent-sidecar
docker build -f backend/agent-sidecar/Dockerfile.egress -t aether-egress-proxy backend/agent-sidecar
```

## Run the proxy (isolated network only)

The proxy requires a random token of at least 32 characters and a comma-separated, explicit hostname allow-list. It accepts CONNECT to port 443 only and validates DNS answers before connecting to the validated socket address.

```sh
docker run --rm --network <dedicated-private-egress-network> \
  -e EGRESS_PROXY_BIND=0.0.0.0 \
  -e EGRESS_PROXY_PORT=8888 \
  -e EGRESS_PROXY_TOKEN='<random-secret-32-chars-or-more>' \
  -e EGRESS_ALLOWED_DOMAINS='example.com,api.example.net' \
  aether-agent-sidecar python egress_proxy.py
```

Do not publish port 8888 on a public host interface. Do not put real tokens in source control, shell history, logs, or tickets. The Basic proxy-auth header is suitable only on a trusted private container network; it is not encrypted transport.

## Current limitations — execution stays disabled

- The proxy is packaged in the image but is **not wired to Browser Use**, the Node API, or a task coordinator.
- The proxy still uses a process-wide/static allow-list and shared proxy credential. `task_policy.py` now provides tested primitives for validating coordinator-issued, SHA-256-hashed, expiring per-task credentials and domain allow-lists, but the proxy and coordinator do not consume these policies yet.
- `compose.agent-egress.yml` and CI integration tests provide a test-only isolated Docker network with an authenticated proxy path. This is not a production browser worker deployment and does not replace host firewall verification. The CI test confirms the isolated worker has no default route, probes direct UDP/53 and TCP egress, and tests proxy allow/deny. Comprehensive DoH/UDP bypass testing, redirect-policy integration, task credential issuance/revocation, and production deployment remain outstanding.
- The proxy's liveness is not covered by the sidecar's 8090 health check; CI exercises it by making an authenticated HTTPS request through the proxy.
- `GET /ready` is a configuration check only; it does not prove Ollama is reachable or that the configured model is installed.
- Browser task execution remains disabled; no task or browser-control endpoint exists.

Keep the proxy and sidecar on private networks. Never treat hostname/IP checks as a replacement for host-level default-deny firewall enforcement. The rollout gate in `docs/AGENT_EGRESS_PROXY_DESIGN.md` must pass in the actual target environment before enabling browser actions.

## CI network integration test

From the repository root, set `AETHER_PROXY_TOKEN` to a random value of at least 32 characters, then run:

```sh
docker compose -f compose.agent-egress.yml up -d --build
docker compose -f compose.agent-egress.yml exec -T browser-network-test python /tests/integration_test_network.py
docker compose -f compose.agent-egress.yml down --volumes --remove-orphans
```

The test proves the isolated test container has no default route, direct public-IP TCP and UDP DNS egress are blocked, approved HTTPS succeeds through the authenticated proxy, and a non-allow-listed hostname is denied. It is not a substitute for testing the actual host firewall and production network.
