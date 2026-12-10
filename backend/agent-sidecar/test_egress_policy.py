import socket
import unittest

from egress_policy import (
    EgressPolicyError,
    hostname_is_allowed,
    normalize_hostname,
    resolve_and_validate,
    validate_public_ip,
)


class HostnamePolicyTests(unittest.TestCase):
    def test_normalizes_case_trailing_dot_and_idn(self):
        self.assertEqual(normalize_hostname("Example.COM."), "example.com")
        self.assertEqual(normalize_hostname("bücher.example"), "xn--bcher-kva.example")

    def test_rejects_ip_literals_and_malformed_names(self):
        for host in ("127.0.0.1", "2001:4860:4860::8888", "bad..example", "user@example.com", "https://example.com"):
            with self.subTest(host=host), self.assertRaises(EgressPolicyError):
                normalize_hostname(host)

    def test_rejects_local_and_reserved_dns_suffixes(self):
        for host in ("localhost", "api.localhost", "printer.local", "ollama.internal",
                     "site.test", "host.invalid", "router.home.arpa", "device.lan"):
            with self.subTest(host=host), self.assertRaises(EgressPolicyError):
                normalize_hostname(host)

    def test_allowlist_requires_exact_or_dot_boundary_subdomain(self):
        self.assertTrue(hostname_is_allowed("www.example.com", ["example.com"]))
        self.assertTrue(hostname_is_allowed("example.com.", ["example.com"]))
        self.assertFalse(hostname_is_allowed("example.com.evil.test", ["example.com"]))
        self.assertFalse(hostname_is_allowed("notexample.com", ["example.com"]))


class AddressPolicyTests(unittest.TestCase):
    def test_accepts_public_unicast(self):
        self.assertEqual(validate_public_ip("8.8.8.8"), "8.8.8.8")
        self.assertEqual(validate_public_ip("2606:4700:4700::1111"), "2606:4700:4700::1111")

    def test_blocks_non_global_and_metadata_ranges(self):
        for address in (
            "127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.1.1",
            "169.254.169.254", "100.64.0.1", "224.0.0.1", "::1",
            "fc00::1", "fe80::1", "ff02::1", "0.0.0.0",
            "::ffff:8.8.8.8", "100.100.100.200",
        ):
            with self.subTest(address=address), self.assertRaises(EgressPolicyError):
                validate_public_ip(address)

    def test_rejects_mixed_public_and_private_dns_answers(self):
        def mixed(_host, _port, type):
            return [
                (socket.AF_INET, socket.SOCK_STREAM, 6, "", ("8.8.8.8", 443)),
                (socket.AF_INET, socket.SOCK_STREAM, 6, "", ("10.0.0.9", 443)),
            ]
        with self.assertRaises(EgressPolicyError):
            resolve_and_validate("example.com", resolver=mixed)

    def test_returns_validated_sockaddrs_for_pinning(self):
        def public(_host, _port, type):
            return [(socket.AF_INET, socket.SOCK_STREAM, 6, "", ("1.1.1.1", 443))]
        host, addresses = resolve_and_validate("example.com", resolver=public)
        self.assertEqual(host, "example.com")
        self.assertEqual(addresses[0][3][0], "1.1.1.1")

    def test_dns_failure_and_empty_answers_fail_closed(self):
        def failure(*_args, **_kwargs):
            raise OSError("resolver unavailable")
        with self.assertRaises(EgressPolicyError):
            resolve_and_validate("example.com", resolver=failure)
        with self.assertRaises(EgressPolicyError):
            resolve_and_validate("example.com", resolver=lambda *_a, **_k: [])


if __name__ == "__main__":
    unittest.main()
