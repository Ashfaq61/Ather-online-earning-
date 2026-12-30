import os
import sqlite3
import tempfile
import unittest

from audit_store import AuditStoreError, SQLiteAuditWriter


class AuditStoreTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.path = os.path.join(self.temp.name, "audit.sqlite3")

    def tearDown(self):
        self.temp.cleanup()

    def test_append_and_verify_hash_chain(self):
        writer = SQLiteAuditWriter(self.path)
        writer({"event": "task_finished", "task_id": "task_abc", "state": "SUCCEEDED",
                "cleanup_errors": [], "error_code": ""})
        writer({"event": "task_finished", "task_id": "task_def", "state": "FAILED",
                "cleanup_errors": ["destroy_worker"], "error_code": "timeout"})
        self.assertEqual(writer.verify()["events"], 2)
        writer.close()
        reopened = SQLiteAuditWriter(self.path)
        self.assertTrue(reopened.verify()["valid"])
        reopened.close()

    def test_rejects_prompt_or_secret_fields(self):
        writer = SQLiteAuditWriter(self.path)
        with self.assertRaisesRegex(AuditStoreError, "unsupported_fields"):
            writer({"event": "task_finished", "task_id": "task_abc", "prompt": "private"})
        writer.close()

    def test_sql_rows_are_immutable(self):
        writer = SQLiteAuditWriter(self.path)
        writer({"event": "task_finished", "task_id": "task_abc"})
        with self.assertRaises(sqlite3.IntegrityError):
            writer._db.execute("DELETE FROM audit_events")
        writer.close()

    def test_rejects_database_symlink(self):
        target = os.path.join(self.temp.name, "target.sqlite3")
        open(target, "wb").close()
        link = os.path.join(self.temp.name, "linked.sqlite3")
        os.symlink(target, link)
        with self.assertRaisesRegex(AuditStoreError, "must_not_be_symlink"):
            SQLiteAuditWriter(link)

    def test_hash_tampering_is_detected(self):
        writer = SQLiteAuditWriter(self.path)
        writer({"event": "task_finished", "task_id": "task_abc"})
        writer._db.execute("DROP TRIGGER audit_no_update")
        writer._db.execute("UPDATE audit_events SET event_json='{}' WHERE sequence=1")
        with self.assertRaisesRegex(AuditStoreError, "hash_invalid"):
            writer.verify()
        writer.close()


if __name__ == "__main__":
    unittest.main()
