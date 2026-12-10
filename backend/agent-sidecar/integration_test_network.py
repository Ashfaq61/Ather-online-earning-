"""Exercise the Docker network boundary from the isolated browser namespace."""
import os
import socket
import struct
import urllib.error
import urllib.request


def direct_egress_is_blocked():
    # A literal IP avoids relying on DNS behavior in the isolated namespace.
    try:
        connection = socket.create_connection(("1.1.1.1", 443), timeout=3)
    except OSError:
        return
    else:
        connection.close()
        raise AssertionError("browser namespace unexpectedly reached the public internet directly")


def direct_udp_dns_is_blocked():
    # A real DNS query detects an accidental UDP/53 route, not just TCP egress.
    query = (
        struct.pack("!HHHHHH", 0xA37E, 0x0100, 1, 0, 0, 0)
        + b"\x07example\x03com\x00"
        + struct.pack("!HH", 1, 1)
    )
    client = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    client.settimeout(2)
    try:
        client.sendto(query, ("1.1.1.1", 53))
        try:
            response, _ = client.recvfrom(512)
        except socket.timeout:
            return
        raise AssertionError(f"browser namespace received direct UDP DNS response ({len(response)} bytes)")
    except OSError:
        return
    finally:
        client.close()


def default_gateway():
    # Linux /proc/net/route stores the IPv4 gateway in little-endian hex.
    with open("/proc/net/route", encoding="ascii") as routes:
        next(routes, None)
        for line in routes:
            fields = line.split()
            if len(fields) >= 4 and fields[1] == "00000000":
                gateway = struct.unpack("<I", bytes.fromhex(fields[2]))[0]
                return socket.inet_ntoa(struct.pack("<I", gateway))
    # An internal Docker network intentionally has no default route. This is
    # stronger than probing a gateway: there is no host-gateway next hop.
    return None


def host_gateway_services_are_unreachable():
    gateway = default_gateway()
    if gateway is None:
        return
    # These cover common host control planes and AETHER/model service ports.
    for port in (22, 2375, 2376, 3000, 8090, 11434):
        probe = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        probe.settimeout(0.5)
        try:
            result = probe.connect_ex((gateway, port))
        finally:
            probe.close()
        if result == 0:
            raise AssertionError(f"browser namespace reached host-gateway service on port {port}")


def proxy_allows_approved_https():
    token = os.environ["AETHER_PROXY_TOKEN"]
    proxy = f"http://aether:{token}@egress-proxy:8888"
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"https": proxy})
    )
    with opener.open("https://example.com/", timeout=20) as response:
        assert 200 <= response.status < 400, response.status


def proxy_blocks_unapproved_host():
    token = os.environ["AETHER_PROXY_TOKEN"]
    proxy = f"http://aether:{token}@egress-proxy:8888"
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"https": proxy})
    )
    try:
        opener.open("https://example.org/", timeout=10)
    except urllib.error.URLError as exc:
        reason = str(exc.reason)
        assert "403" in reason, reason
        return
    raise AssertionError("proxy unexpectedly allowed a host outside the task allow-list")


def proxy_rejects_invalid_task_credential():
    proxy = "http://aether:" + ("x" * 48) + "@egress-proxy:8888"
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"https": proxy})
    )
    try:
        opener.open("https://example.com/", timeout=10)
    except urllib.error.URLError as exc:
        reason = str(exc.reason)
        assert "407" in reason, reason
        return
    raise AssertionError("proxy unexpectedly accepted an invalid task credential")


if __name__ == "__main__":
    direct_egress_is_blocked()
    direct_udp_dns_is_blocked()
    host_gateway_services_are_unreachable()
    proxy_allows_approved_https()
    proxy_blocks_unapproved_host()
    proxy_rejects_invalid_task_credential()
    print("Docker network isolation, UDP DNS, per-task proxy allow-list, and credential integration tests passed")
