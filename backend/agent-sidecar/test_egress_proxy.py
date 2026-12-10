import base64
import unittest

from egress_policy import EgressPolicyError
from egress_proxy import (
    EgressProxyServer,
    authorized,
    parse_authority,
    parse_request,
)


class ProxyParsingTests(unittest.TestCase):
    def test_only_dns_hostname_on_tls_port_is_accepted(self):
        self.assertEqual(parse_authority("example.com:443"), "example.com")
        for value in ("127.0.0.1:443", "[::1]:443", "example.com:80", "example.com:8443", "example.com"):
            with self.subTest(value=value):
                try:
                    host = parse_authority(value)
                    from egress_policy import normalize_hostname
                    normalize_hostname(host)
                except EgressPolicyError:
                    continue
                self.fail(f"unsafe authority accepted: {value}")

    def test_only_connect_requests_are_accepted(self):
        raw = b"CONNECT example.com:443 HTTP/1.1\r\nHost: example.com:443\r\n\r\n"
        authority, headers = parse_request(raw)
        self.assertEqual(authority, "example.com")
        self.assertEqual(headers["host"], "example.com:443")
        for raw_bad in (
            b"GET http://example.com/ HTTP/1.1\r\n\r\n",
            b"CONNECT example.com:443 HTTP/1.1\r\nX: 1\r\nX: 2\r\n\r\n",
            b"CONNECT example.com:443 HTTP/1.1\r\nBadHeader\r\n\r\n",
        ):
            with self.subTest(raw=raw_bad), self.assertRaises(EgressPolicyError):
                parse_request(raw_bad)

    def test_proxy_auth_uses_constant_time_token_compare(self):
        token = "a" * 40
        header = "Basic " + base64.b64encode(("aether:" + token).encode()).decode()
        self.assertTrue(authorized({"proxy-authorization": header}, token))
        self.assertFalse(authorized({"proxy-authorization": header}, "b" * 40))
        self.assertFalse(authorized({}, token))
        self.assertFalse(authorized({"proxy-authorization": "Basic !!!"}, token))

    def test_server_requires_long_token_and_nonempty_allowlist(self):
        with self.assertRaises(ValueError):
            EgressProxyServer(("127.0.0.1", 0), "short", ["example.com"])
        with self.assertRaises(ValueError):
            EgressProxyServer(("127.0.0.1", 0), "a" * 40, [])
        with self.assertRaises(ValueError):
            EgressProxyServer(("127.0.0.1", 0), "a" * 40, ["*.example.com"])


if __name__ == "__main__":
    unittest.main()
