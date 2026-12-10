"""Task-scoped HTTP CONNECT proxy with fail-closed DNS pinning."""
import base64
import hmac
import ipaddress
import json
import os
import select
import socket
import socketserver
import time

from egress_policy import EgressPolicyError, resolve_and_validate
from task_policy import (
    TaskPolicyError,
    authorize_task_credential,
    load_task_policies,
    task_allows_hostname,
)

MAX_HEADER_BYTES = 16 * 1024
CONNECT_TIMEOUT_SECONDS = 8
IDLE_TIMEOUT_SECONDS = 60
MAX_TUNNEL_SECONDS = 300
MAX_TUNNEL_BYTES = 50 * 1024 * 1024


def parse_authority(authority):
    if not isinstance(authority, str) or authority.count(":") != 1:
        raise EgressPolicyError("CONNECT authority must be hostname:443")
    host, port = authority.rsplit(":", 1)
    if port != "443":
        raise EgressPolicyError("only port 443 is permitted")
    return host


def parse_proxy_credential(headers):
    value = headers.get("proxy-authorization", "")
    if not value.startswith("Basic "):
        return None
    try:
        decoded = base64.b64decode(value[6:], validate=True).decode("utf-8")
    except (ValueError, UnicodeDecodeError):
        return None
    username, separator, password = decoded.partition(":")
    if not separator or username != "aether":
        return None
    return password


def parse_request(raw):
    if len(raw) > MAX_HEADER_BYTES or b"\r\n\r\n" not in raw:
        raise EgressPolicyError("invalid or oversized proxy request")
    try:
        lines = raw.split(b"\r\n")
        method, authority, version = lines[0].decode("ascii").split(" ")
    except (UnicodeDecodeError, ValueError, IndexError) as exc:
        raise EgressPolicyError("malformed proxy request") from exc
    if method != "CONNECT" or version not in ("HTTP/1.0", "HTTP/1.1"):
        raise EgressPolicyError("only HTTP CONNECT is supported")
    headers = {}
    for line in lines[1:]:
        if not line:
            break
        if b":" not in line:
            raise EgressPolicyError("malformed proxy header")
        key, value = line.split(b":", 1)
        try:
            name = key.decode("ascii").strip().lower()
            text = value.decode("latin-1").strip()
        except UnicodeDecodeError as exc:
            raise EgressPolicyError("malformed proxy header") from exc
        if name in headers:
            raise EgressPolicyError("duplicate proxy header")
        headers[name] = text
    return parse_authority(authority), headers


def connect_pinned(address_records, timeout=CONNECT_TIMEOUT_SECONDS):
    """Connect directly to an already validated sockaddr; never re-resolve."""
    last_error = None
    for family, socktype, proto, sockaddr in address_records:
        candidate = socket.socket(family, socktype, proto)
        candidate.settimeout(timeout)
        try:
            candidate.connect(sockaddr)
            candidate.settimeout(IDLE_TIMEOUT_SECONDS)
            return candidate
        except OSError as exc:
            last_error = exc
            candidate.close()
    raise OSError("no validated destination address could be reached") from last_error


def audit_event(task_id, hostname, decision, address=None):
    """Emit metadata-only audit events; never include credentials or URLs."""
    print(json.dumps({
        "timestamp": time.time(),
        "task_id": task_id,
        "hostname": str(hostname)[:253],
        "decision": decision,
        "resolved_address": address,
    }, separators=(",", ":")), flush=True)


def task_policy_is_active(policy_file, task_id):
    try:
        return any(policy["task_id"] == task_id for policy in load_task_policies(policy_file))
    except TaskPolicyError:
        return False


def authorize_proxy_request(headers, peer_ip, policy_file, env=None):
    """Authorize either a task token or a peer-bound isolated worker network."""
    env = os.environ if env is None else env
    mode = env.get("EGRESS_PROXY_AUTH_MODE", "token").strip().lower()
    policies = load_task_policies(policy_file)
    if mode == "peer":
        task_id = env.get("EGRESS_PROXY_TASK_ID", "")
        allowed_raw = env.get("EGRESS_PROXY_ALLOWED_PEER_IPS", "")
        try:
            peer = ipaddress.ip_address(peer_ip)
            allowed = {
                ipaddress.ip_address(value.strip())
                for value in allowed_raw.split(",") if value.strip()
            }
        except ValueError as exc:
            raise TaskPolicyError("invalid peer authorization configuration") from exc
        if not task_id or peer not in allowed:
            raise TaskPolicyError("browser peer is not authorized")
        matches = [policy for policy in policies if policy["task_id"] == task_id]
        if len(matches) != 1:
            raise TaskPolicyError("isolated task policy is missing or ambiguous")
        return matches[0]
    if mode != "token":
        raise TaskPolicyError("unsupported proxy authentication mode")
    token = parse_proxy_credential(headers)
    if not token:
        raise TaskPolicyError("missing proxy credential")
    return authorize_task_credential(token, policies)


class ProxyHandler(socketserver.BaseRequestHandler):
    def handle(self):
        self.request.settimeout(5)
        upstream = None
        try:
            raw = bytearray()
            while b"\r\n\r\n" not in raw and len(raw) <= MAX_HEADER_BYTES:
                chunk = self.request.recv(2048)
                if not chunk:
                    return
                raw.extend(chunk)
            host, headers = parse_request(bytes(raw))
            try:
                policy = authorize_proxy_request(
                    headers, self.client_address[0], self.server.policy_file
                )
            except TaskPolicyError:
                audit_event(None, host, "unauthorized_proxy_client")
                self._respond(407, "Proxy Client Not Authorized")
                return
            if not task_allows_hostname(host, policy):
                audit_event(policy["task_id"], host, "domain_denied")
                self._respond(403, "Destination Outside Task Allow-list")
                return
            _normalized, records = resolve_and_validate(host)
            upstream = connect_pinned(records)
            audit_event(policy["task_id"], _normalized, "connected", upstream.getpeername()[0])
            self.request.sendall(
                b"HTTP/1.1 200 Connection Established\r\nProxy-Agent: AETHER\r\n\r\n"
            )
            relay(self.request, upstream, self.server.policy_file, policy["task_id"])
        except (EgressPolicyError, OSError, ValueError):
            self._respond(403, "Egress Policy Denied")
        finally:
            if upstream:
                upstream.close()

    def _respond(self, status, reason):
        try:
            body = f"{status} {reason}".encode("ascii", errors="replace")
            self.request.sendall(
                f"HTTP/1.1 {status} {reason}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n".encode("ascii")
            )
        except OSError:
            pass


def relay(client, upstream, policy_file=None, task_id=None):
    deadline = time.monotonic() + MAX_TUNNEL_SECONDS
    transferred = 0
    sockets = (client, upstream)
    while time.monotonic() < deadline and transferred < MAX_TUNNEL_BYTES:
        # Revocation and expiry also terminate already-open tunnels, not only new CONNECTs.
        if policy_file and task_id and not task_policy_is_active(policy_file, task_id):
            audit_event(task_id, "active-tunnel", "revoked_or_expired")
            return
        readable, _, exceptional = select.select(sockets, (), sockets, 1)
        if exceptional:
            return
        for source in readable:
            destination = upstream if source is client else client
            data = source.recv(65536)
            if not data:
                return
            transferred += len(data)
            if transferred > MAX_TUNNEL_BYTES:
                return
            destination.sendall(data)


class EgressProxyServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(self, address, policy_file):
        if not isinstance(policy_file, str) or not policy_file:
            raise ValueError("EGRESS_TASK_POLICY_FILE is required")
        self.policy_file = policy_file
        super().__init__(address, ProxyHandler)


def main():
    policy_file = os.environ.get("EGRESS_TASK_POLICY_FILE", "")
    bind_host = os.environ.get("EGRESS_PROXY_BIND", "127.0.0.1")
    bind_port = int(os.environ.get("EGRESS_PROXY_PORT", "8888"))
    server = EgressProxyServer((bind_host, bind_port), policy_file)
    try:
        server.serve_forever(poll_interval=0.5)
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
