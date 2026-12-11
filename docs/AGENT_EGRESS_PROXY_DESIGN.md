# AETHER Browser Egress Proxy — Design and Verification Plan

## Status: task-scoped policy enforcement implemented; browser execution not enabled

This document specifies the network boundary required before Browser Use can be allowed to browse. It is not a deployable firewall configuration and does not claim that the current repository enforces egress isolation. The sidecar remains readiness-only and task execution remains disabled.

## Implemented CI topology (not production deployment)

`compose.agent-egress.yml` defines a test-only two-network topology:

- `browser-network-test` attaches only to an internal Docker network with no normal external route.
- `egress-proxy` attaches to that internal network and a separate outbound network.
- The proxy port is not published on the host.
- The browser worker has a fixed private IP; the proxy allows only that peer and one task policy. The browser worker receives no proxy or coordinator secret.
- The CI integration test verifies the isolated browser container has no default route, direct TCP and UDP DNS egress are blocked, approved HTTPS succeeds through a peer-bound CONNECT proxy, and an unapproved hostname is denied. With no default route there is no host-gateway next hop in this test namespace; this is not an exhaustive proof of host firewall behavior on a production deployment.

This is a CI harness, not yet the production browser worker topology. It does not prove host firewall behavior on every deployment platform, access to every possible host-gateway service, or protection against a compromised Docker daemon/host. Keep host-level default-deny rules and the acceptance tests below mandatory.

## Required topology

Use four separate trust zones:

1. **Android/API zone** — authenticated AETHER API and task coordinator. It must not expose Docker, browser debugging, or model credentials.
2. **Browser zone** — one disposable browser worker per task. It has no direct route to the internet, Ollama, the API, the host, or other workers. Its only permitted network peer is the egress proxy.
3. **Egress zone** — a dedicated proxy/firewall with one browser-facing interface and one outbound interface. It resolves target names, enforces destination policy, and is the only component allowed outbound internet access.
4. **Model zone** — private Ollama endpoint reachable by the coordinator/sidecar only. Browser workers and the egress proxy must not be able to reach it.

Do not attach the browser worker to a general-purpose Docker network that also contains the API or Ollama. Do not publish the proxy's browser-facing port, sidecar port, CDP port, or Ollama port on a public host interface.

## Egress enforcement requirements

The network administrator must enforce all of the following outside the browser process:

- Browser worker outbound traffic is denied by default at the host/network firewall. Only the proxy listener is reachable.
- Proxy outbound traffic is limited to the required DNS resolver and approved web ports. No arbitrary UDP, raw sockets, SMTP, SSH, database ports, or alternate protocols.
- The proxy resolves every requested hostname itself. It rejects a request if **any** A or AAAA answer is loopback, private, link-local, multicast, reserved, unspecified, IPv4-mapped IPv6, or a cloud metadata destination.
- The proxy pins the validated address for the actual connection. It must not validate one DNS answer and then let a separate resolver choose another address at connect time.
- The proxy repeats validation on every new connection and every redirect. Redirect targets must also satisfy the task's domain allow-list.
- Deny IP-literal URLs, URL user-info, non-approved ports, unsupported schemes, and proxy bypass attempts.
- Explicitly deny cloud metadata IP ranges and provider metadata hostnames. Do not rely on hostname blocks alone.
- Use a controlled DNS resolver; prevent browser workers from making their own DNS queries or using DNS-over-HTTPS to bypass the proxy. The new `chromium_proxy.py` launcher configures Chromium's proxy at process startup, disables QUIC and non-proxied WebRTC UDP, removes loopback proxy bypass, restricts DNS to the proxy hostname, and exposes CDP only on loopback. Browser Use attaches using `Browser(cdp_url=...)`. This adapter is CI-tested; the production one-worker/one-proxy network orchestration and host firewall are still required.
- Keep TLS certificate verification enabled. Do not install a permissive interception certificate into the browser.
- Log destination hostname, resolved address, decision, task ID, and timestamp without recording cookies, authorization headers, page secrets, or query values that may contain personal data.

A domain allow-list is a task authorization control, not a substitute for destination-IP validation. An application-level URL validator is defense in depth, not the network boundary.

## Proxy policy model

The proxy now reads a task-policy store for every CONNECT request. In peer-bound mode it additionally verifies the exact source IP assigned to the one worker on that task's dedicated private network; the worker receives no proxy credential or coordinator secret. The sidecar exposes authenticated `POST /tasks/issue` and `POST /tasks/revoke` operations; the raw random credential is returned once, while only its SHA-256 digest is persisted. Each task has its own exact domain allow-list and a 30–3,600 second lifetime. The Node API now exposes authenticated issue, revoke, and revoke-all routes that call the private sidecar service using `AETHER_SIDECAR_TOKEN`. The emergency-stop route attempts revoke-all and reports failure rather than claiming successful revocation. The browser worker must never receive the coordinator bearer token. Each task policy contains:

- a random task ID;
- exact allowed hostnames (and explicitly approved subdomains only);
- permitted schemes and ports (default HTTPS/443);
- a hard expiry time;
- connection and byte limits;
- a policy version and audit correlation ID.

The proxy must fail closed if the task policy is missing, expired, malformed, or cannot be authenticated. It rechecks the policy during active CONNECT tunnels and closes them after revocation/expiry (maximum one-second poll interval). Do not accept client-supplied forwarded headers, Host headers, or task identity headers as proof of authorization. Bind policy identity to a short-lived credential delivered out-of-band to that worker.

## Browser worker restrictions

- Run as non-root with a read-only root filesystem and a bounded temporary workspace.
- Apply CPU, memory, process-count, file-size, and wall-clock limits.
- Do not mount the host filesystem, Docker socket, cloud credentials, SSH keys, or application secret files.
- Disable downloads, uploads, file URL access, arbitrary extensions, and WebRTC unless a reviewed workflow requires them.
- Do not expose CDP or remote debugging outside the worker's private namespace.
- Destroy the worker and revoke its proxy credential when the task ends or is cancelled.
- A worker must never be trusted to enforce its own domain allow-list or stop signal.

## Required verification before enabling browser execution

### Static and unit checks

- Parse and validate proxy policy files; reject wildcards that unintentionally permit all hosts.
- Test IPv4 and IPv6 special-use ranges, IPv4-mapped IPv6, trailing-dot names, mixed public/private DNS answers, and malformed hostnames.
- Test exact-host and subdomain matching, deceptive suffixes, redirects to unapproved hosts, and expired task credentials.
- Verify default-deny behavior for unknown protocols, ports, and missing policy.

### Network integration checks

Run tests from an actual browser-worker network namespace/container and prove that it cannot reach:

- loopback, RFC1918, IPv6 ULA, link-local, multicast, and reserved destinations;
- cloud metadata addresses and metadata hostnames;
- Ollama, the AETHER API, databases, Docker socket, host services, or another worker;
- public internet destinations except through the proxy.

Also prove that the proxy rejects mixed DNS answers containing even one prohibited address, revalidates redirects, and cannot be bypassed with direct IPs, alternate DNS, DoH, UDP, WebSocket, or proxy environment-variable removal.

Tests must include DNS rebinding/answer changes between requests and connection reuse. A passing unit test of a hostname parser is not sufficient.

### Operational checks

- Confirm firewall rules are active on the actual deployment network and survive container restart.
- Confirm proxy and browser logs are correlated to task IDs and redact secrets.
- Confirm task cancellation terminates the browser process and revokes proxy authorization.
- Confirm the model endpoint is reachable only from the intended coordinator/sidecar network.
- Record the exact tested proxy version, policy version, firewall ruleset hash, and test evidence.

## Rollout gate

Browser execution remains **disabled**. The CI topology tests are an initial network-boundary check only. Do not enable browser actions until an operator has reviewed the real firewall and proxy configuration, target-environment integration tests pass (including host-gateway and bypass checks), the model endpoint has a bounded private health check, Browser Use has the CI-tested proxy-enforcing Chromium/CDP adapter, and the production per-task network orchestration is deployed and verified, and approval/audit/worker teardown controls are implemented and tested. A successful CI build or readiness endpoint alone does not satisfy this gate.

## Cost and deployment boundary

Prefer a self-hosted open-source proxy and local browser/model runtime. Do not create paid infrastructure, purchase a proxy subscription, fund a wallet, or deploy this topology without separate explicit authorization. This design document does not create cloud resources or change Android signing/package identity.
