# AETHER Browser Agent Sidecar

This container is a private, readiness-only scaffold for the Browser Use runtime.

- Python 3.12; Browser Use 1.0.11 (MIT).
- `GET /health` returns non-secret liveness/configuration state.
- `GET /ready` requires `Authorization: Bearer $AETHER_SIDECAR_TOKEN`.
- Browser execution is deliberately disabled. No task, code, credential, or browser-control endpoint exists yet.
- Keep this service on a private network. Do not publish port 8090 to the public internet.
- Configure `AGENT_MODEL_PROVIDER` and `AGENT_MODEL_NAME` only after selecting a local/free model endpoint. Do not put keys in source control.

Build locally: `docker build -t aether-agent-sidecar backend/agent-sidecar`.

The next phase must add an isolated worker, outbound network policy (including DNS/IP rebinding defenses), approval barriers, per-task cancellation, and integration tests before enabling browser actions.
