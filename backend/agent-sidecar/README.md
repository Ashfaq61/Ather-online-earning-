# AETHER Browser Agent Sidecar

The image contains two separate processes, neither of which enables browser task execution:
- `python health_server.py` starts the private readiness-only endpoint on 8090.
- `python egress_proxy.py` starts the standalone HTTP CONNECT proxy on 8888.

## Build
```sh
docker build -t aether-agent-sidecar backend/agent-sidecar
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
- Its allow-list is process-wide/static, not a short-lived per-task policy.
- No Docker Compose topology, host firewall rules, network namespace integration tests, DoH/UDP bypass tests, redirect-policy integration, task credential issuance/revocation, or production deployment is included.
- The proxy's liveness is not covered by the sidecar's 8090 health check.
- `GET /ready` is a configuration check only; it does not prove Ollama is reachable or that the configured model is installed.
- Browser task execution remains disabled; no task or browser-control endpoint exists.

Keep the proxy and sidecar on private networks. Never treat hostname/IP checks as a replacement for host-level default-deny firewall enforcement. The rollout gate in `docs/AGENT_EGRESS_PROXY_DESIGN.md` must pass in the actual target environment before enabling browser actions.
