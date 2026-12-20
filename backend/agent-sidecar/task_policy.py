"""Short-lived, per-task egress credentials and policy storage."""
import hashlib
import hmac
import json
import math
import os
import re
import secrets
import tempfile
import threading
import time
import uuid

from egress_policy import normalize_hostname


class TaskPolicyError(ValueError):
    """Raised when task authorization is missing, expired, or malformed."""


_POLICY_LOCK = threading.RLock()
MAX_ACTIVE_TASK_POLICIES = 1000


def _read_records(path):
    try:
        with open(path, "r", encoding="utf-8") as policy_file:
            records = json.load(policy_file)
    except FileNotFoundError:
        return []
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        raise TaskPolicyError("task policy store unavailable or invalid") from exc
    if not isinstance(records, list):
        raise TaskPolicyError("task policy store must contain an array")
    return records


def _write_records(path, records):
    directory = os.path.dirname(os.path.abspath(path))
    os.makedirs(directory, mode=0o700, exist_ok=True)
    fd, temporary_path = tempfile.mkstemp(prefix=".task-policy-", dir=directory, text=True)
    try:
        os.fchmod(fd, 0o640)
        with os.fdopen(fd, "w", encoding="utf-8") as policy_file:
            json.dump(records, policy_file, separators=(",", ":"), sort_keys=True)
            policy_file.flush()
            os.fsync(policy_file.fileno())
        os.replace(temporary_path, path)
        os.chmod(path, 0o640)
    finally:
        try:
            os.unlink(temporary_path)
        except FileNotFoundError:
            pass


def load_task_policies(path, now=None):
    """Load active policies, rejecting malformed records and duplicate IDs."""
    current = time.time() if now is None else float(now)
    records = _read_records(path)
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
        if not isinstance(domains, list) or not domains or len(domains) > 50:
            raise TaskPolicyError("task allow-list must contain 1 to 50 domains")
        normalized_domains = []
        for domain in domains:
            normalized = normalize_hostname(domain)
            if normalized not in normalized_domains:
                normalized_domains.append(normalized)
        seen_tasks.add(task_id)
        seen_credentials.add(credential_hash)
        if expires_at > current:
            if expires_at - current > 3600:
                raise TaskPolicyError("task credential lifetime exceeds one hour")
            policies.append({
                "task_id": task_id,
                "credential_sha256": credential_hash,
                "expires_at": float(expires_at),
                "allowed_domains": tuple(normalized_domains),
            })
    if len(policies) > MAX_ACTIVE_TASK_POLICIES:
        raise TaskPolicyError("active task policy limit exceeded")
    return tuple(policies)


def issue_task_policy(path, allowed_domains, ttl_seconds=900, task_id=None, now=None):
    """Create a random, short-lived proxy password; persist only its digest."""
    current = time.time() if now is None else float(now)
    if isinstance(ttl_seconds, bool) or not isinstance(ttl_seconds, int) or not 30 <= ttl_seconds <= 3600:
        raise TaskPolicyError("task TTL must be between 30 and 3600 seconds")
    if not isinstance(allowed_domains, list) or not allowed_domains or len(allowed_domains) > 50:
        raise TaskPolicyError("allowed_domains must contain 1 to 50 domains")
    domains = []
    for domain in allowed_domains:
        normalized = normalize_hostname(domain)
        if normalized not in domains:
            domains.append(normalized)
    identifier = task_id or "task_" + uuid.uuid4().hex
    if not isinstance(identifier, str) or not re.fullmatch(r"[A-Za-z0-9_-]{8,80}", identifier):
        raise TaskPolicyError("invalid task ID")
    token = secrets.token_urlsafe(32)
    record = {
        "task_id": identifier,
        "credential_sha256": hashlib.sha256(token.encode("utf-8")).hexdigest(),
        "expires_at": current + ttl_seconds,
        "allowed_domains": domains,
    }
    with _POLICY_LOCK:
        records = _read_records(path)
        # Validate the complete existing store before pruning or mutating it.
        load_task_policies(path, now=current)
        records = [item for item in records if item["expires_at"] > current]
        if any(item.get("task_id") == identifier for item in records):
            raise TaskPolicyError("task ID already exists")
        if len(records) >= MAX_ACTIVE_TASK_POLICIES:
            raise TaskPolicyError("active task policy limit exceeded")
        records.append(record)
        _write_records(path, records)
    return {"task_id": identifier, "proxy_token": token, "expires_at": record["expires_at"], "allowed_domains": domains}


def revoke_task_policy(path, task_id):
    """Remove one task's authorization immediately; idempotent for missing IDs."""
    if not isinstance(task_id, str) or not re.fullmatch(r"[A-Za-z0-9_-]{8,80}", task_id):
        raise TaskPolicyError("invalid task ID")
    with _POLICY_LOCK:
        records = _read_records(path)
        kept = [item for item in records if not isinstance(item, dict) or item.get("task_id") != task_id]
        removed = len(records) - len(kept)
        _write_records(path, kept)
    return removed > 0


def authorize_task_credential(token, policies, now=None):
    """Return one active policy only when its unique task token matches."""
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
    return any(host == domain or host.endswith("." + domain) for domain in policy["allowed_domains"])


def revoke_all_task_policies(path):
    """Remove every active task credential; used by the emergency stop."""
    with _POLICY_LOCK:
        records = _read_records(path)
        _write_records(path, [])
    return len(records)
