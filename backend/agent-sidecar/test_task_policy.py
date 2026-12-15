"""Tests for short-lived task-scoped egress authorization."""
import hashlib
import json
import os
import tempfile
import unittest

from task_policy import (
    TaskPolicyError,
    authorize_task_credential,
    load_task_policies,
    task_allows_hostname,
    issue_task_policy,
    revoke_task_policy,
    revoke_all_task_policies,
)


class TaskPolicyTests(unittest.TestCase):
    def setUp(self):
        self.token = "t" * 48
        self.record = {
            "task_id": "task_12345678",
            "credential_sha256": hashlib.sha256(self.token.encode()).hexdigest(),
            "expires_at": 1500,
            "allowed_domains": ["example.com", "api.example.net"],
        }

    def load(self, records, now=1000):
        handle = tempfile.NamedTemporaryFile("w", encoding="utf-8", delete=False)
        try:
            json.dump(records, handle)
            handle.close()
            return load_task_policies(handle.name, now=now)
        finally:
            os.unlink(handle.name)

    def test_active_credential_authorizes_only_its_task(self):
        policies = self.load([self.record])
        policy = authorize_task_credential(self.token, policies, now=1000)
        self.assertEqual(policy["task_id"], "task_12345678")
        self.assertTrue(task_allows_hostname("docs.example.com", policy))
        self.assertFalse(task_allows_hostname("example.org", policy))
        self.assertFalse(task_allows_hostname("notexample.com", policy))

    def test_expired_policy_is_not_loaded(self):
        policies = self.load([self.record], now=1500)
        with self.assertRaises(TaskPolicyError):
            authorize_task_credential(self.token, policies, now=1500)

    def test_wrong_credential_is_denied(self):
        policies = self.load([self.record])
        with self.assertRaises(TaskPolicyError):
            authorize_task_credential("x" * 48, policies, now=1000)

    def test_policy_lifetime_over_one_hour_is_rejected(self):
        record = dict(self.record, expires_at=4601)
        with self.assertRaises(TaskPolicyError):
            self.load([record], now=1000)

    def test_duplicate_credentials_are_rejected(self):
        second = dict(self.record, task_id="task_87654321")
        with self.assertRaises(TaskPolicyError):
            self.load([self.record, second])

    def test_wildcard_and_ip_literal_domains_are_rejected(self):
        for domain in ("*.example.com", "127.0.0.1"):
            record = dict(self.record, allowed_domains=[domain])
            with self.assertRaises(ValueError):
                self.load([record])

    def test_issue_persists_only_digest_and_revoke_invalidates_token(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            issued = issue_task_policy(
                path, ["example.com", "api.example.net"], ttl_seconds=120,
                task_id="task_issue123", now=1000
            )
            self.assertEqual(issued["task_id"], "task_issue123")
            with open(path, encoding="utf-8") as handle:
                raw = handle.read()
            self.assertNotIn(issued["proxy_token"], raw)
            policies = load_task_policies(path, now=1001)
            self.assertEqual(
                authorize_task_credential(issued["proxy_token"], policies, now=1001)["task_id"],
                "task_issue123",
            )
            self.assertTrue(revoke_task_policy(path, "task_issue123"))
            self.assertFalse(revoke_task_policy(path, "task_issue123"))
            with self.assertRaises(TaskPolicyError):
                authorize_task_credential(issued["proxy_token"], load_task_policies(path), now=1002)

    def test_revoke_all_invalidates_every_active_credential(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            first = issue_task_policy(path, ["example.com"], 120, "task_first123", now=1000)
            second = issue_task_policy(path, ["example.net"], 120, "task_second123", now=1000)
            self.assertEqual(revoke_all_task_policies(path), 2)
            policies = load_task_policies(path, now=1001)
            for token in (first["proxy_token"], second["proxy_token"]):
                with self.assertRaises(TaskPolicyError):
                    authorize_task_credential(token, policies, now=1001)

    def test_issue_rejects_bad_ttl_and_ip_allowlist(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "policies.json")
            with self.assertRaises(TaskPolicyError):
                issue_task_policy(path, ["example.com"], ttl_seconds=3601)
            with self.assertRaises(ValueError):
                issue_task_policy(path, ["127.0.0.1"], ttl_seconds=60)

    def test_empty_policy_document_authorizes_no_task(self):
        policies = self.load([])
        self.assertEqual(policies, ())
        with self.assertRaises(TaskPolicyError):
            authorize_task_credential(self.token, policies, now=1000)


if __name__ == "__main__":
    unittest.main()
