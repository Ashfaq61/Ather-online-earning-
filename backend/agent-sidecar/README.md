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

- The proxy is packaged and its task-policy enforcement is wired to the sidecar policy store. The issue/revoke API is implemented and tested, but the Node coordinator does not yet call it and Browser Use is not wired to the proxy.
- The proxy reads a shared policy file for every CONNECT request. Each task receives a unique random proxy credential; only its SHA-256 digest is stored. Policies are limited to 1–50 explicit domains and 30–3,600 seconds. The authenticated sidecar control API exposes `POST /tasks/issue` and `POST /tasks/revoke`; the coordinator bearer token must remain server-side and must never be given to the browser worker. Revocation removes the task record and is effective on the next proxy request.
- `compose.agent-egress.yml` and CI integration tests provide a test-only isolated Docker network with an authenticated proxy path. This is not a production browser worker deployment and does not replace host firewall verification. The CI test confirms the isolated worker has no default route, probes direct UDP/53 and TCP egress, and tests proxy allow/deny. Comprehensive DoH/UDP bypass testing, redirect-policy integration, task credential issuance/revocation, and production deployment remain outstanding.
- CI seeds a short-lived task policy into an isolated Docker volume and verifies the proxy accepts its credential, enforces its domain allow-list, and rejects an invalid credential. Unit tests verify the sidecar control API can issue and revoke credentials. This remains a test topology, not a production deployment.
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
