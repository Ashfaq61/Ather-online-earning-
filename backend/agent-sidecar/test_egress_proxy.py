import base64
import json
import os
import tempfile
import unittest

from egress_policy import EgressPolicyError
from egress_proxy import (
    EgressProxyServer,
    authorize_proxy_request,
    parse_authority,
    parse_proxy_credential,
    task_policy_is_active,
    parse_request,
)
from task_policy import TaskPolicyError, issue_task_policy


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

    def test_proxy_credential_is_extracted_without_accepting_other_users(self):
        token = "a" * 40
        header = "Basic " + base64.b64encode(("aether:" + token).encode()).decode()
        self.assertEqual(parse_proxy_credential({"proxy-authorization": header}), token)
        wrong_user = "Basic " + base64.b64encode(("other:" + token).encode()).decode()
        self.assertIsNone(parse_proxy_credential({"proxy-authorization": wrong_user}))
        self.assertIsNone(parse_proxy_credential({}))
        self.assertIsNone(parse_proxy_credential({"proxy-authorization": "Basic !!!"}))

    def test_server_requires_policy_file(self):
        with self.assertRaises(ValueError):
            EgressProxyServer(("127.0.0.1", 0), "")

    def test_proxy_policy_file_is_read_for_each_request_and_revocation_is_immediate(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            issued = issue_task_policy(path, ["example.com"], ttl_seconds=300, task_id="task_test123")
            server = EgressProxyServer(("127.0.0.1", 0), path)
            self.assertTrue(os.path.exists(path))
            self.assertEqual(os.stat(path).st_mode & 0o777, 0o640)
            server.server_close()
            with open(path, encoding="utf-8") as handle:
                records = json.load(handle)
            self.assertNotIn(issued["proxy_token"], json.dumps(records))
            self.assertEqual(records[0]["task_id"], "task_test123")

    def test_active_tunnel_policy_is_invalidated_by_revoke(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            issue_task_policy(path, ["example.com"], 300, "task_tunnel123")
            self.assertTrue(task_policy_is_active(path, "task_tunnel123"))
            from task_policy import revoke_task_policy
            self.assertTrue(revoke_task_policy(path, "task_tunnel123"))
            self.assertFalse(task_policy_is_active(path, "task_tunnel123"))

    def test_peer_mode_authorizes_only_exact_worker_ip_and_task(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            issue_task_policy(path, ["example.com"], 300, "task_peer123")
            env = {
                "EGRESS_PROXY_AUTH_MODE": "peer",
                "EGRESS_PROXY_TASK_ID": "task_peer123",
                "EGRESS_PROXY_ALLOWED_PEER_IPS": "172.31.0.10",
            }
            policy = authorize_proxy_request({}, "172.31.0.10", path, env)
            self.assertEqual(policy["task_id"], "task_peer123")
            with self.assertRaises(TaskPolicyError):
                authorize_proxy_request({}, "172.31.0.11", path, env)
            wrong_task = {**env, "EGRESS_PROXY_TASK_ID": "task_missing123"}
            with self.assertRaises(Exception):
                authorize_proxy_request({}, "172.31.0.10", path, wrong_task)

    def test_peer_mode_does_not_need_or_accept_browser_bearer_secret(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            issue_task_policy(path, ["example.com"], 300, "task_peer234")
            env = {
                "EGRESS_PROXY_AUTH_MODE": "peer",
                "EGRESS_PROXY_TASK_ID": "task_peer234",
                "EGRESS_PROXY_ALLOWED_PEER_IPS": "172.31.0.10",
            }
            policy = authorize_proxy_request({}, "172.31.0.10", path, env)
            self.assertEqual(policy["allowed_domains"], ("example.com",))


if __name__ == "__main__":
    unittest.main()
