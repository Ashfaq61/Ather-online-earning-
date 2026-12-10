"""Exercise the Docker network boundary from the isolated browser namespace."""
import os
import socket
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
        # HTTPS CONNECT failures are surfaced by urllib as URLError wrapping
        # an OSError rather than as HTTPError.
        reason = str(exc.reason)
        assert "403" in reason, reason
        return
    raise AssertionError("proxy unexpectedly allowed a host outside the allow-list")


if __name__ == "__main__":
    direct_egress_is_blocked()
    proxy_allows_approved_https()
    proxy_blocks_unapproved_host()
    print("Docker network isolation and proxy integration tests passed")
