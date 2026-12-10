"""Minimal fail-closed HTTP CONNECT proxy prototype.

Not wired into Docker or production. Deploy only behind a host firewall and
isolated browser network after network-level integration tests pass.
"""
import base64
import hmac
import os
import select
import socket
import socketserver
import threading

from egress_policy import EgressPolicyError, hostname_is_allowed, resolve_and_validate

MAX_HEADER_BYTES = 16 * 1024
CONNECT_TIMEOUT_SECONDS = 8
IDLE_TIMEOUT_SECONDS = 60
MAX_TUNNEL_SECONDS = 300


def parse_authority(authority):
    # Deliberately accept DNS hostnames only; reject IPv6 literals and ambiguity.
    if not isinstance(authority, str) or authority.count(":") != 1:
        raise EgressPolicyError("CONNECT authority must be hostname:443")
    host, port = authority.rsplit(":", 1)
    if port != "443":
        raise EgressPolicyError("only port 443 is permitted")
    return host


def authorized(headers, token):
    if not token:
        return False
    value = headers.get("proxy-authorization", "")
    if not value.startswith("Basic "):
        return False
    try:
        decoded = base64.b64decode(value[6:], validate=True).decode("utf-8")
    except (ValueError, UnicodeDecodeError):
        return False
    username, separator, password = decoded.partition(":")
    return bool(separator and username == "aether" and hmac.compare_digest(password, token))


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
    """Connect directly to a previously validated sockaddr; never re-resolve."""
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


class ProxyHandler(socketserver.BaseRequestHandler):
    def handle(self):
        self.request.settimeout(5)
        try:
            raw = bytearray()
            while b"\r\n\r\n" not in raw and len(raw) <= MAX_HEADER_BYTES:
                chunk = self.request.recv(2048)
                if not chunk:
                    return
                raw.extend(chunk)
            host, headers = parse_request(bytes(raw))
            if not authorized(headers, self.server.token):
                self.request.sendall(b"HTTP/1.1 407 Proxy Authentication Required\r\nProxy-Authenticate: Basic realm=\"AETHER\"\r\nConnection: close\r\n\r\n")
                return
            if not hostname_is_allowed(host, self.server.allowed_domains):
                raise EgressPolicyError("destination is outside task allow-list")
            _normalized, records = resolve_and_validate(host)
            upstream = connect_pinned(records)
        except (EgressPolicyError, OSError, ValueError):
            try:
                self.request.sendall(b"HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n")
            except OSError:
                pass
            return

        try:
            self.request.sendall(b"HTTP/1.1 200 Connection Established\r\nProxy-Agent: AETHER\r\n\r\n")
            relay(self.request, upstream)
        finally:
            upstream.close()


def relay(client, upstream):
    deadline = __import__("time").monotonic() + MAX_TUNNEL_SECONDS
    sockets = (client, upstream)
    while __import__("time").monotonic() < deadline:
        readable, _, exceptional = select.select(sockets, (), sockets, 1)
        if exceptional:
            return
        for source in readable:
            destination = upstream if source is client else client
            data = source.recv(65536)
            if not data:
                return
            destination.sendall(data)


class EgressProxyServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(self, address, token, allowed_domains):
        if not token or len(token) < 32:
            raise ValueError("EGRESS_PROXY_TOKEN must be at least 32 characters")
        if not allowed_domains:
            raise ValueError("EGRESS_ALLOWED_DOMAINS must not be empty")
        self.token = token
        self.allowed_domains = tuple(allowed_domains)
        # Validate configured allow-list at startup; no wildcard support.
        for domain in self.allowed_domains:
            if "*" in domain:
                raise ValueError("wildcards are not allowed in egress allow-list")
            from egress_policy import normalize_hostname
            normalize_hostname(domain)
        super().__init__(address, ProxyHandler)


def main():
    token = os.environ.get("EGRESS_PROXY_TOKEN", "")
    domains = [part.strip() for part in os.environ.get("EGRESS_ALLOWED_DOMAINS", "").split(",") if part.strip()]
    bind_host = os.environ.get("EGRESS_PROXY_BIND", "127.0.0.1")
    bind_port = int(os.environ.get("EGRESS_PROXY_PORT", "8888"))
    server = EgressProxyServer((bind_host, bind_port), token, domains)
    try:
        server.serve_forever(poll_interval=0.5)
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
