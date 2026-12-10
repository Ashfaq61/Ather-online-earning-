"""Exercise the Docker network boundary and Browser Use CDP proxy adapter."""
import asyncio
import os
import socket
import struct
import urllib.error
import urllib.request


def direct_egress_is_blocked():
    try:
        connection = socket.create_connection(("1.1.1.1", 443), timeout=3)
    except OSError:
        return
    else:
        connection.close()
        raise AssertionError("browser namespace unexpectedly reached the public internet directly")


def direct_udp_dns_is_blocked():
    query = (
        struct.pack("!HHHHHH", 0xA37E, 0x0100, 1, 0, 0, 0)
        + b"\\x07example\\x03com\\x00"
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
    with open("/proc/net/route", encoding="ascii") as routes:
        next(routes, None)
        for line in routes:
            fields = line.split()
            if len(fields) >= 4 and fields[1] == "00000000":
                gateway = struct.unpack("<I", bytes.fromhex(fields[2]))[0]
                return socket.inet_ntoa(struct.pack("<I", gateway))
    return None


def host_gateway_services_are_unreachable():
    gateway = default_gateway()
    if gateway is None:
        return
    for port in (22, 2375, 2376, 3000, 8090, 11434):
        probe = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        probe.settimeout(0.5)
        try:
            result = probe.connect_ex((gateway, port))
        finally:
            probe.close()
        if result == 0:
            raise AssertionError(f"browser namespace reached host-gateway service on port {port}")


def proxy_url():
    return "http://egress-proxy:8888"


def proxy_allows_approved_https():
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"https": proxy_url()})
    )
    with opener.open("https://example.com/", timeout=20) as response:
        assert 200 <= response.status < 400, response.status


def proxy_blocks_unapproved_host():
    opener = urllib.request.build_opener(
        urllib.request.ProxyHandler({"https": proxy_url()})
    )
    try:
        opener.open("https://example.org/", timeout=10)
    except urllib.error.URLError as exc:
        reason = str(exc.reason)
        assert "403" in reason, reason
        return
    raise AssertionError("proxy unexpectedly allowed a host outside the task allow-list")


async def browser_use_cdp_proxy_smoke():
    from browser_use import Browser
    from chromium_proxy import IsolatedChromium
    from playwright.async_api import async_playwright

    session = IsolatedChromium(["example.com"])
    await session.start()
    try:
        # Browser Use itself must attach to the locally launched Chromium.
        assert session.browser is not None
        assert session.cdp_url.startswith("http://127.0.0.1:")
        async with async_playwright() as playwright:
            browser = await playwright.chromium.connect_over_cdp(session.cdp_url)
            context = browser.contexts[0]
            page = await context.new_page()
            response = await page.goto(
                "https://example.com/",
                wait_until="domcontentloaded",
                timeout=25000,
            )
            assert response is not None and response.status == 200
            assert "Example Domain" in await page.title()
            try:
                await page.goto(
                    "https://example.org/",
                    wait_until="domcontentloaded",
                    timeout=15000,
                )
            except Exception:
                pass
            else:
                raise AssertionError("Chromium reached a domain outside the task policy")
            await page.close()
    finally:
        await session.close()


if __name__ == "__main__":
    direct_egress_is_blocked()
    direct_udp_dns_is_blocked()
    host_gateway_services_are_unreachable()
    proxy_allows_approved_https()
    proxy_blocks_unapproved_host()
    asyncio.run(browser_use_cdp_proxy_smoke())
    assert "AETHER_PROXY_TOKEN" not in os.environ, "browser worker must not receive proxy or coordinator secrets"
    print("Isolated network, peer-bound proxy, Browser Use CDP, Chromium proxy enforcement, and domain-denial tests passed")
