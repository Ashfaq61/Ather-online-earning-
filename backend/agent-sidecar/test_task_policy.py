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

    def test_empty_policy_document_fails_closed(self):
        with self.assertRaises(TaskPolicyError):
            self.load([])


if __name__ == "__main__":
    unittest.main()
