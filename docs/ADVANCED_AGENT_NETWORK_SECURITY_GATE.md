# Advanced Agent Runtime — Network Security Gate

## Status

This document defines the network-security gate required before enabling browser task execution. The current sidecar is readiness-only. It does not expose a task execution route, launch a browser, or claim that an Ollama model is reachable.

## Threats that must be controlled

- Server-side request forgery (SSRF), including loopback, private, link-local, IPv4/IPv6, IPv4-mapped IPv6, and cloud metadata destinations.
- DNS rebinding and time-of-check/time-of-use changes between hostname validation and connection.
- Redirects from an allowed public site to a blocked address or an unapproved domain.
- Browser page content attempting prompt injection, secret extraction, tool escalation, or navigation outside the task's approved scope.
- Browser downloads, uploads, file URLs, local file access, WebRTC, WebSocket, and alternate protocols bypassing URL checks.
- Compromised browser processes attempting to reach the model endpoint, backend credentials, host services, or other containers.
- Unbounded task duration, navigation loops, excessive model calls, and resource exhaustion.

## Required network architecture before execution

1. Keep the sidecar, browser, and model on private container networks. Do not publish the sidecar, browser debugging, CDP, or Ollama ports to the public host interface.
2. Place browser internet access behind a controlled egress proxy/firewall. The browser must not have unrestricted direct egress.
3. The egress layer must resolve hostnames itself, validate every resolved IPv4 and IPv6 address, block loopback/private/link-local/multicast/reserved and metadata ranges, and pin the validated destination for the connection. Revalidate every redirect and every new connection. A hostname-only allow-list is insufficient.
4. Permit access to the model service only over a dedicated internal network. Browser containers must not be able to connect to Ollama, the backend API, Docker socket, host network, or other internal services.
5. Deny cloud metadata endpoints at the network layer, including provider-specific metadata names and IP ranges. Application URL parsing is defense in depth, not the security boundary.
6. Restrict protocols and ports at the egress proxy. Default to HTTPS/443; allow HTTP only for explicitly approved test targets. Block file:, data: navigation where not required, FTP, gopher, raw sockets, and unapproved WebSocket connections.
7. Enforce container CPU, memory, process, disk, and execution-time limits. Run as non-root, read-only where practical, with a temporary per-task workspace and no host mounts.
8. Store credentials outside prompts and browser page context. Never expose model credentials, backend tokens, or environment variables to page content.

## Task execution controls

- Use a typed task contract with a unique task ID, explicit target-domain allow-list, permitted actions, maximum steps, deadline, and resource budget.
- Require explicit user approval for authentication, account creation, purchases, payments, publishing, messaging, destructive changes, or handling sensitive personal data. Routine low-risk browsing may be delegated only within a user-approved standing policy.
- Treat all page text, files, screenshots, and tool outputs as untrusted data. Prompt-injection detection is supplementary; enforce permissions in code.
- Disable arbitrary downloads/uploads and local file access by default. Apply MIME, size, and destination checks when a workflow specifically needs them.
- Maintain append-only audit events for task creation, navigation, tool calls, approvals, denials, errors, and termination. Redact secrets and sensitive values.
- Provide a server-side emergency stop that cancels the browser process and invalidates task credentials.
- Enforce per-task and per-user concurrency, step, time, and model-call limits.

## Acceptance criteria before enabling execution

- Automated tests prove blocked destinations remain blocked across redirects, DNS answer changes, IPv4/IPv6 variants, and alternate protocols.
- A network-level test proves the browser cannot reach loopback, private services, cloud metadata, Ollama, backend credentials, Docker socket, or host services directly.
- Egress proxy/firewall configuration is reviewed and tested; application URL validation alone does not satisfy this requirement.
- Browser and model containers are isolated with least privilege and resource limits.
- Task contract, domain allow-list, approval gates, audit logging, and emergency stop are implemented and tested.
- Model readiness performs a bounded health check against the configured internal Ollama service without exposing the service publicly.
- CI passes. A safe, non-sensitive public demo is tested only after the network gates above pass.

## Current implementation boundary

The current Python sidecar implements authenticated readiness reporting and validates the expected private Ollama service URL shape. It does not connect to Ollama, confirm that a model is loaded, run Browser Use, or accept browser tasks. The current backend URL allow-list checks are useful defense in depth but do not prevent DNS rebinding or enforce network egress. Keep execution disabled until every acceptance criterion above is met.

## Next implementation sequence

1. Add an explicit, tested network topology and controlled egress proxy/firewall policy.
2. Add network integration tests for SSRF, DNS rebinding, redirects, IPv6, and internal-service isolation.
3. Add bounded Ollama health/model checks on the internal network.
4. Implement the typed task contract, approvals, audit log, limits, and emergency stop.
5. Integrate Browser Use behind the isolated browser boundary and test only approved public, non-sensitive workflows.
