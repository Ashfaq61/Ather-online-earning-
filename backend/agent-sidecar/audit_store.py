"""Tamper-evident SQLite audit journal for trusted AETHER coordinators.

The journal records bounded metadata only (never task prompts, URLs, credentials,
or page contents). A persistent, backed-up filesystem volume is still required
for production durability; this module cannot certify its own storage substrate.
"""
from __future__ import annotations

import hashlib
import hmac
import json
import os
import sqlite3
import threading
import time
from pathlib import Path

GENESIS = "0" * 64
_ALLOWED = {"event", "task_id", "state", "cleanup_errors", "error_code"}


class AuditStoreError(RuntimeError):
    pass


def _canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), ensure_ascii=True)


class SQLiteAuditWriter:
    """Callable append-only writer with a SHA-256 hash chain and integrity check."""

    def __init__(self, database_path, *, require_existing_parent=True):
        requested = Path(os.path.abspath(os.path.expanduser(str(database_path))))
        if requested.is_symlink():
            raise AuditStoreError("audit_database_must_not_be_symlink")
        if require_existing_parent and not requested.parent.is_dir():
            raise AuditStoreError("audit_parent_directory_missing")
        requested.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        self.path = requested.parent.resolve() / requested.name
        if self.path.is_symlink():
            raise AuditStoreError("audit_database_must_not_be_symlink")
        if self.path.exists() and not self.path.is_file():
            raise AuditStoreError("audit_database_must_be_regular_file")
        self._lock = threading.RLock()
        self._db = sqlite3.connect(str(self.path), timeout=5, isolation_level=None, check_same_thread=False)
        os.chmod(self.path, 0o600)
        self._db.execute("PRAGMA journal_mode=WAL")
        self._db.execute("PRAGMA synchronous=FULL")
        self._db.execute("PRAGMA foreign_keys=ON")
        self._db.execute("""
            CREATE TABLE IF NOT EXISTS audit_events (
                sequence INTEGER PRIMARY KEY AUTOINCREMENT,
                recorded_at REAL NOT NULL,
                event_json TEXT NOT NULL,
                previous_hash TEXT NOT NULL,
                event_hash TEXT NOT NULL UNIQUE
            )
        """)
        self._db.executescript("""
            CREATE TRIGGER IF NOT EXISTS audit_no_update
            BEFORE UPDATE ON audit_events BEGIN
                SELECT RAISE(ABORT, 'audit_rows_are_immutable');
            END;
            CREATE TRIGGER IF NOT EXISTS audit_no_delete
            BEFORE DELETE ON audit_events BEGIN
                SELECT RAISE(ABORT, 'audit_rows_are_immutable');
            END;
        """)
        os.chmod(self.path, 0o600)
        self.verify()

    def __call__(self, event):
        if not isinstance(event, dict) or set(event) - _ALLOWED:
            raise AuditStoreError("audit_event_contains_unsupported_fields")
        safe = {
            "event": str(event.get("event", ""))[:64],
            "task_id": str(event.get("task_id", ""))[:64],
            "state": str(event.get("state", ""))[:32],
            "cleanup_errors": [str(x)[:64] for x in event.get("cleanup_errors", [])][:16],
            "error_code": str(event.get("error_code", ""))[:128],
        }
        if not safe["event"] or not safe["task_id"]:
            raise AuditStoreError("audit_event_missing_identity")
        body = _canonical(safe)
        timestamp = time.time()
        with self._lock:
            self._db.execute("BEGIN IMMEDIATE")
            try:
                row = self._db.execute(
                    "SELECT event_hash FROM audit_events ORDER BY sequence DESC LIMIT 1"
                ).fetchone()
                previous = row[0] if row else GENESIS
                digest = hashlib.sha256((previous + "|" + repr(timestamp) + "|" + body).encode()).hexdigest()
                self._db.execute(
                    "INSERT INTO audit_events(recorded_at,event_json,previous_hash,event_hash) VALUES(?,?,?,?)",
                    (timestamp, body, previous, digest),
                )
                self._db.execute("COMMIT")
                # Force the WAL and database file to stable storage as far as SQLite/OS allow.
                self._db.execute("PRAGMA wal_checkpoint(PASSIVE)")
                for candidate in (self.path, Path(str(self.path) + "-wal")):
                    try:
                        fd = os.open(candidate, os.O_RDONLY)
                        try:
                            os.fsync(fd)
                        finally:
                            os.close(fd)
                    except FileNotFoundError:
                        pass
            except Exception:
                if self._db.in_transaction:
                    self._db.execute("ROLLBACK")
                raise

    def verify(self):
        with self._lock:
            previous = GENESIS
            rows = self._db.execute(
                "SELECT sequence,recorded_at,event_json,previous_hash,event_hash FROM audit_events ORDER BY sequence"
            ).fetchall()
            for expected, (sequence, timestamp, body, linked_previous, digest) in enumerate(rows, 1):
                if sequence != expected or linked_previous != previous:
                    raise AuditStoreError("audit_chain_sequence_or_link_invalid")
                calculated = hashlib.sha256((previous + "|" + repr(timestamp) + "|" + body).encode()).hexdigest()
                if not hmac.compare_digest(calculated, digest):
                    raise AuditStoreError("audit_chain_hash_invalid")
                try:
                    decoded = json.loads(body)
                except ValueError as exc:
                    raise AuditStoreError("audit_event_json_invalid") from exc
                if set(decoded) != _ALLOWED:
                    raise AuditStoreError("audit_event_schema_invalid")
                previous = digest
            return {"valid": True, "events": len(rows), "head": previous}

    def close(self):
        with self._lock:
            self._db.close()
