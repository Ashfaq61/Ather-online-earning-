import unittest
from chromium_proxy import build_chromium_args, validate_task_domains


class ChromiumProxyTests(unittest.TestCase):
    def test_task_domains_are_normalized_and_deduplicated(self):
        self.assertEqual(validate_task_domains(["EXAMPLE.com", "example.com"]), ["example.com"])

    def test_task_domains_reject_ip_literals_and_local_hosts(self):
        for value in (["127.0.0.1"], ["localhost"], ["example.com", "*.example.net"]):
            with self.subTest(value=value), self.assertRaises(ValueError):
                validate_task_domains(value)

    def test_chromium_is_pinned_to_private_proxy_and_loopback_cdp(self):
        args = build_chromium_args("/usr/bin/chromium", "/tmp/profile")
        joined = " ".join(args)
        self.assertIn("--proxy-server=http://egress-proxy:8888", args)
        self.assertIn("--proxy-bypass-list=<-loopback>", args)
        self.assertIn("--remote-debugging-address=127.0.0.1", args)
        self.assertIn("--remote-debugging-port=0", args)
        self.assertNotIn("--no-sandbox", args)
        self.assertNotIn("aether:", joined)
        self.assertNotIn("token", joined)

    def test_no_sandbox_requires_explicit_opt_in(self):
        safe_args = build_chromium_args("/usr/bin/chromium", "/tmp/profile")
        test_args = build_chromium_args("/usr/bin/chromium", "/tmp/profile", no_sandbox=True)
        self.assertNotIn("--no-sandbox", safe_args)
        self.assertIn("--no-sandbox", test_args)

    def test_proxy_url_cannot_be_overridden_with_external_or_credentialed_url(self):
        for value in ("http://example.com:8888", "http://user:pass@egress-proxy:8888", "https://egress-proxy:8888"):
            with self.subTest(value=value), self.assertRaises(ValueError):
                build_chromium_args("/usr/bin/chromium", "/tmp/profile", value)


if __name__ == "__main__":
    unittest.main()
