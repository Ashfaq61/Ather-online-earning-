"""Bounded Browserless CDP connector for public, read-only research only.

This connector does not provide per-task network isolation. Do not enable
agent execution or use it for authenticated/sensitive workflows. Production
execution remains fail-closed until independently verified egress policy,
redirect controls, sandbox, cancellation, and durable audit are available.
"""
import os
from urllib.parse import urlencode

from egress_policy import normalize_hostname

MAX_SESSION_SECONDS = 100
REGION_HOSTS = {
    "ams": "production-ams.browserless.io",
    "lon": "production-lon.browserless.io",
    "sfo": "production-sfo.browserless.io",
}


def validate_domains(domains):
    if not isinstance(domains, (list, tuple)) or not 1 <= len(domains) <= 10:
        raise ValueError("one to ten explicit public hostnames are required")
    result = []
    for domain in domains:
        normalized = normalize_hostname(domain)
        # Browserless is intended for explicitly named public DNS hosts, not
        # single-label names or numeric pseudo-TLDs that may be interpreted
        # inconsistently by URL parsers and resolvers.
        labels = normalized.split(".")
        if len(labels) < 2 or labels[-1].isdigit():
            raise ValueError("a fully qualified public hostname is required")
        if normalized not in result:
            result.append(normalized)
    return result


def build_browserless_cdp_url(token, region="ams", timeout_seconds=MAX_SESSION_SECONDS):
    """Build a secret-bearing URL without logging or persisting it."""
    if not isinstance(token, str) or not token.strip():
        raise ValueError("BROWSERLESS_TOKEN is not configured")
    if region not in REGION_HOSTS:
        raise ValueError("unsupported Browserless region")
    if isinstance(timeout_seconds, bool) or not isinstance(timeout_seconds, int):
        raise ValueError("timeout_seconds must be an integer")
    if not 5 <= timeout_seconds <= MAX_SESSION_SECONDS:
        raise ValueError("Browserless session timeout must be between 5 and 100 seconds")
    query = urlencode({"token": token.strip(), "timeout": timeout_seconds * 1000})
    return f"wss://{REGION_HOSTS[region]}?{query}"


class BrowserlessRemoteBrowser:
    """Context manager for one short-lived Browser Use 1.x remote session."""

    def __init__(self, allowed_domains, env=None):
        self.env = os.environ if env is None else env
        self.allowed_domains = validate_domains(allowed_domains)
        self.browser = None
        self._starting = False

    async def start(self):
        # Set synchronously before the first await so concurrent callers cannot
        # create two remote sessions for the same provider instance.
        if self.browser is not None or self._starting:
            raise RuntimeError("Browserless session already started or starting")
        self._starting = True
        try:
            token = self.env.get("BROWSERLESS_TOKEN", "")
            region = self.env.get("BROWSERLESS_REGION", "ams").strip().lower()
            cdp_url = build_browserless_cdp_url(token, region, MAX_SESSION_SECONDS)
            from browser_use import Browser

            browser = Browser(
                cdp_url=cdp_url,
                allowed_domains=self.allowed_domains,
                block_ip_addresses=True,
                live_view=False,
            )
            try:
                await browser.start()
            except BaseException:
                try:
                    await browser.stop()
                except Exception:
                    pass
                raise
            self.browser = browser
            return self
        finally:
            self._starting = False

    async def close(self):
        if self.browser is not None:
            browser, self.browser = self.browser, None
            await browser.stop()

    async def __aenter__(self):
        return await self.start()

    async def __aexit__(self, _exc_type, _exc, _tb):
        await self.close()
