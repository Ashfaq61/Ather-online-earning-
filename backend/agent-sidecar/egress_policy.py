"""Fail-closed policy primitives for a future AETHER egress proxy.

This module does not open sockets, proxy traffic, or enforce firewall rules.
The deployment network must still deny browser-worker direct egress.
"""
import ipaddress
import re
import socket


class EgressPolicyError(ValueError):
    """Raised when a destination cannot be proven safe."""


def normalize_hostname(hostname):
    if not isinstance(hostname, str):
        raise EgressPolicyError("hostname must be text")
    value = hostname.strip().rstrip(".").lower()
    if not value or len(value) > 253 or any(ch in value for ch in "/\\@:#"):
        raise EgressPolicyError("invalid hostname")
    try:
        value = value.encode("idna").decode("ascii")
    except UnicodeError as exc:
        raise EgressPolicyError("invalid IDN hostname") from exc
    reserved_suffixes = ("localhost", "local", "internal", "test", "invalid", "home.arpa", "lan", "onion")
    if any(value == suffix or value.endswith("." + suffix) for suffix in reserved_suffixes):
        raise EgressPolicyError("local or reserved hostname is not allowed")
    labels = value.split(".")
    if any(not label or len(label) > 63 or not re.fullmatch(r"[a-z0-9](?:[a-z0-9-]*[a-z0-9])?", label) for label in labels):
        raise EgressPolicyError("invalid hostname labels")
    try:
        ipaddress.ip_address(value)
    except ValueError:
        return value
    raise EgressPolicyError("IP-literal destinations are not allowed")


def hostname_is_allowed(hostname, allowed_domains):
    host = normalize_hostname(hostname)
    allowed = [normalize_hostname(item) for item in allowed_domains]
    return any(host == domain or host.endswith("." + domain) for domain in allowed)


def validate_public_ip(address):
    try:
        ip = ipaddress.ip_address(address)
    except ValueError as exc:
        raise EgressPolicyError("invalid resolved IP address") from exc
    # is_global excludes private, loopback, link-local, multicast,
    # unspecified, reserved, and shared address space.
    if isinstance(ip, ipaddress.IPv6Address) and ip.ipv4_mapped is not None:
        raise EgressPolicyError("IPv4-mapped IPv6 is not allowed")
    if (
        not ip.is_global
        or ip.is_private
        or ip.is_loopback
        or ip.is_link_local
        or ip.is_multicast
        or ip.is_reserved
        or ip.is_unspecified
    ):
        raise EgressPolicyError("non-public destination address is blocked")
    if ip in ipaddress.ip_network("169.254.0.0/16") or ip in ipaddress.ip_network("100.100.100.200/32"):
        raise EgressPolicyError("metadata destination is blocked")
    return str(ip)


def resolve_and_validate(hostname, resolver=socket.getaddrinfo):
    """Resolve once; reject the entire answer set if any address is unsafe.

    A future proxy must connect to one of these validated sockaddr values
    directly, not resolve the hostname a second time.
    """
    host = normalize_hostname(hostname)
    try:
        records = resolver(host, 443, type=socket.SOCK_STREAM)
    except OSError as exc:
        raise EgressPolicyError("DNS resolution failed") from exc
    if not records:
        raise EgressPolicyError("DNS returned no addresses")
    validated = []
    seen = set()
    for family, socktype, proto, _canonname, sockaddr in records:
        if family not in (socket.AF_INET, socket.AF_INET6) or socktype != socket.SOCK_STREAM:
            raise EgressPolicyError("unsupported DNS record type")
        address = validate_public_ip(sockaddr[0])
        if address not in seen:
            validated.append((family, socktype, proto, sockaddr))
            seen.add(address)
    if not validated:
        raise EgressPolicyError("DNS returned no usable addresses")
    return host, tuple(validated)
