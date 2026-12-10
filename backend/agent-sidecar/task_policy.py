"""Fail-closed, short-lived per-task egress policy primitives.

This module validates a coordinator-produced policy document. It does not
issue credentials or provide secure policy-file delivery; those integrations
must be implemented before browser execution can be enabled.
"""
import hashlib
import hmac
import json
import math
import re
import time

from egress_policy import EgressPolicyError, normalize_hostname


class TaskPolicyError(ValueError):
    """Raised when task authorization is missing, expired, or malformed."""


def load_task_policies(path, now=None):
    """Load and validate a JSON array of task policy records."""
    current = time.time() if now is None else float(now)
    try:
        with open(path, "r", encoding="utf-8") as policy_file:
            records = json.load(policy_file)
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        raise TaskPolicyError("task policy file unavailable or invalid") from exc

    if not isinstance(records, list) or not records:
        raise TaskPolicyError("task policy document must be a non-empty array")

    policies = []
    seen_tasks = set()
    seen_credentials = set()
    for record in records:
        if not isinstance(record, dict):
            raise TaskPolicyError("task policy record must be an object")
        task_id = record.get("task_id")
        credential_hash = record.get("credential_sha256")
        expires_at = record.get("expires_at")
        domains = record.get("allowed_domains")
        if not isinstance(task_id, str) or not re.fullmatch(r"[A-Za-z0-9_-]{8,80}", task_id):
            raise TaskPolicyError("invalid task ID")
        if task_id in seen_tasks:
            raise TaskPolicyError("duplicate task ID")
        if not isinstance(credential_hash, str) or not re.fullmatch(r"[a-f0-9]{64}", credential_hash):
            raise TaskPolicyError("invalid credential digest")
        if credential_hash in seen_credentials:
            raise TaskPolicyError("duplicate task credential")
        if isinstance(expires_at, bool) or not isinstance(expires_at, (int, float)) or not math.isfinite(expires_at):
            raise TaskPolicyError("invalid task expiry")
        if expires_at <= current:
            continue
        if expires_at - current > 3600:
            raise TaskPolicyError("task credential lifetime exceeds one hour")
        if not isinstance(domains, list) or not domains:
            raise TaskPolicyError("task allow-list must be a non-empty array")
        normalized_domains = []
        for domain in domains:
            normalized = normalize_hostname(domain)
            if normalized in normalized_domains:
                continue
            normalized_domains.append(normalized)
        seen_tasks.add(task_id)
        seen_credentials.add(credential_hash)
        policies.append({
            "task_id": task_id,
            "credential_sha256": credential_hash,
            "expires_at": float(expires_at),
            "allowed_domains": tuple(normalized_domains),
        })
    return tuple(policies)


def authorize_task_credential(token, policies, now=None):
    """Return one active policy only when its one-time task token matches."""
    if not isinstance(token, str) or len(token) < 32:
        raise TaskPolicyError("missing or weak task credential")
    digest = hashlib.sha256(token.encode("utf-8")).hexdigest()
    current = time.time() if now is None else float(now)
    matches = [
        policy for policy in policies
        if hmac.compare_digest(policy["credential_sha256"], digest)
        and policy["expires_at"] > current
    ]
    if len(matches) != 1:
        raise TaskPolicyError("task credential is invalid, expired, or ambiguous")
    return matches[0]


def task_allows_hostname(hostname, policy):
    host = normalize_hostname(hostname)
    return any(
        host == domain or host.endswith("." + domain)
        for domain in policy["allowed_domains"]
    )
