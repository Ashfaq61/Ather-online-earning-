import asyncio
import unittest
from unittest.mock import patch

from browserless_provider import (
    BrowserlessRemoteBrowser,
    MAX_SESSION_SECONDS,
    build_browserless_cdp_url,
    validate_domains,
)


class BrowserlessProviderTests(unittest.TestCase):
    def test_builds_bounded_region_url_and_encodes_token(self):
        url = build_browserless_cdp_url("secret token", "ams", 90)
        self.assertTrue(url.startswith("wss://production-ams.browserless.io?"))
        self.assertIn("token=secret+token", url)
        self.assertIn("timeout=90000", url)

    def test_rejects_missing_token_unknown_region_and_long_session(self):
        for args in [("", "ams", 90), ("token", "unknown", 90), ("token", "ams", 101)]:
            with self.subTest(args=args), self.assertRaises(ValueError):
                build_browserless_cdp_url(*args)

    def test_rejects_ip_and_local_domains(self):
        with self.assertRaises(ValueError):
            validate_domains(["127.0.0.1"])
        with self.assertRaises(ValueError):
            validate_domains(["metadata.google.internal"])

    def test_domain_allowlist_is_normalized_and_deduplicated(self):
        self.assertEqual(validate_domains(["Example.com", "example.com"]), ["example.com"])

    def test_provider_requires_token_before_importing_browser_use(self):
        provider = BrowserlessRemoteBrowser(["example.com"], env={})

        async def attempt_start():
            # Patch only after asyncio has created its event loop; otherwise
            # the mock also blocks asyncio's own lazy imports.
            with patch("builtins.__import__", side_effect=AssertionError("must not import Browser Use")):
                with self.assertRaisesRegex(ValueError, "BROWSERLESS_TOKEN"):
                    await provider.start()

        asyncio.run(attempt_start())

    def test_free_plan_cap_is_under_two_minutes(self):
        self.assertEqual(MAX_SESSION_SECONDS, 100)


if __name__ == "__main__":
    unittest.main()


class BrowserlessLifecycleTests(unittest.IsolatedAsyncioTestCase):
    async def test_start_uses_allowlist_and_close_stops_browser(self):
        from types import SimpleNamespace
        from unittest.mock import AsyncMock, Mock
        from unittest.mock import patch

        fake_browser = SimpleNamespace(start=AsyncMock(), stop=AsyncMock())
        browser_factory = Mock(return_value=fake_browser)
        provider = BrowserlessRemoteBrowser(
            ["example.com"], env={"BROWSERLESS_TOKEN": "test-token", "BROWSERLESS_REGION": "lon"}
        )
        with patch.dict("sys.modules", {"browser_use": SimpleNamespace(Browser=browser_factory)}):
            self.assertIs(await provider.start(), provider)
            browser_factory.assert_called_once_with(
                cdp_url=build_browserless_cdp_url("test-token", "lon", MAX_SESSION_SECONDS),
                allowed_domains=["example.com"],
                block_ip_addresses=True,
                live_view=False,
            )
            fake_browser.start.assert_awaited_once_with()
            await provider.close()
            fake_browser.stop.assert_awaited_once_with()
            self.assertIsNone(provider.browser)

    async def test_failed_start_attempts_cleanup_and_does_not_retain_browser(self):
        from types import SimpleNamespace
        from unittest.mock import AsyncMock, Mock, patch

        fake_browser = SimpleNamespace(
            start=AsyncMock(side_effect=RuntimeError("connection failed")),
            stop=AsyncMock(),
        )
        provider = BrowserlessRemoteBrowser(
            ["example.com"], env={"BROWSERLESS_TOKEN": "test-token"}
        )
        with patch.dict("sys.modules", {"browser_use": SimpleNamespace(Browser=Mock(return_value=fake_browser))}):
            with self.assertRaisesRegex(RuntimeError, "connection failed"):
                await provider.start()
        fake_browser.stop.assert_awaited_once_with()
        self.assertIsNone(provider.browser)

    async def test_concurrent_start_is_rejected_without_opening_second_session(self):
        from types import SimpleNamespace
        from unittest.mock import AsyncMock, Mock, patch

        started = asyncio.Event()
        release = asyncio.Event()

        async def delayed_start():
            started.set()
            await release.wait()

        fake_browser = SimpleNamespace(start=delayed_start, stop=AsyncMock())
        browser_factory = Mock(return_value=fake_browser)
        provider = BrowserlessRemoteBrowser(
            ["example.com"], env={"BROWSERLESS_TOKEN": "test-token"}
        )
        with patch.dict("sys.modules", {"browser_use": SimpleNamespace(Browser=browser_factory)}):
            first = asyncio.create_task(provider.start())
            await started.wait()
            with self.assertRaisesRegex(RuntimeError, "already started or starting"):
                await provider.start()
            browser_factory.assert_called_once()
            release.set()
            self.assertIs(await first, provider)
            await provider.close()

    async def test_close_is_idempotent_without_active_session(self):
        provider = BrowserlessRemoteBrowser(["example.com"], env={})
        await provider.close()
        await provider.close()
        self.assertIsNone(provider.browser)


class BrowserlessInputBoundaryTests(unittest.TestCase):
    def test_rejects_empty_or_oversized_domain_lists(self):
        for domains in ([], [f"host{i}.example" for i in range(11)]):
            with self.subTest(domains=domains), self.assertRaises(ValueError):
                validate_domains(domains)

    def test_rejects_non_list_domain_input(self):
        with self.assertRaises(ValueError):
            validate_domains("example.com")

    def test_rejects_single_label_and_numeric_pseudo_tld_domains(self):
        for domain in ("localhostname", "service.123"):
            with self.subTest(domain=domain), self.assertRaises(ValueError):
                validate_domains([domain])

    def test_rejects_invalid_timeout_types_and_lower_bound(self):
        for timeout in (True, 4, 101, "30"):
            with self.subTest(timeout=timeout), self.assertRaises(ValueError):
                build_browserless_cdp_url("token", "ams", timeout)
