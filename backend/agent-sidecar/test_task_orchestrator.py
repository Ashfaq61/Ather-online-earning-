import unittest
from task_orchestrator import (
    OrchestrationError, PerTaskOrchestrator, ProductionGates, TaskState
)


class Adapters:
    def __init__(self):
        self.calls = []
    def issue_policy(self, task_id, domains, ttl):
        self.calls.append("issue")
        return {"task_id": task_id}
    def provision_network(self, task_id):
        self.calls.append("network")
        return {"network_id": "net-" + task_id, "worker_ip": "10.1.0.2", "proxy_peer_ip": "10.1.0.2"}
    def provision_proxy(self, task_id, policy, network):
        self.calls.append("proxy")
        return {"id": "proxy-" + task_id}
    def provision_worker(self, task_id, network, proxy):
        self.calls.append("worker")
        return {"network_mode": "task_private", "read_only_root": True,
                "capabilities_dropped": True, "sidecar_token_present": False,
                "proxy_password_present": False}
    def run_worker(self, worker, task, timeout):
        self.calls.append("run")
        return {"visited": False, "note": "adapter test only"}
    def revoke_policy(self, task_id): self.calls.append("revoke")
    def destroy_worker(self, worker): self.calls.append("destroy_worker")
    def destroy_proxy(self, proxy): self.calls.append("destroy_proxy")
    def destroy_network(self, network): self.calls.append("destroy_network")
    def audit(self, event): self.calls.append("audit")


ALL_GATES = ProductionGates(True, True, True, True, True, True)


class OrchestratorTests(unittest.TestCase):
    def test_fails_closed_without_all_production_gates(self):
        adapter = Adapters()
        runtime = PerTaskOrchestrator(adapter, ProductionGates())
        with self.assertRaisesRegex(OrchestrationError, "production_security_gates_incomplete"):
            runtime.execute("research docs", ["example.com"])
        self.assertEqual(adapter.calls, [])
        self.assertFalse(runtime.status()["executionEnabled"])

    def test_complete_lifecycle_and_cleanup_order(self):
        adapter = Adapters()
        runtime = PerTaskOrchestrator(adapter, ALL_GATES)
        result = runtime.execute("research docs", ["example.com"])
        self.assertEqual(result["state"], TaskState.SUCCEEDED.value)
        self.assertLess(adapter.calls.index("revoke"), adapter.calls.index("destroy_worker"))
        self.assertIn("audit", adapter.calls)
        self.assertEqual(runtime.status()["activeTasks"], 0)

    def test_worker_cannot_receive_privileged_credentials(self):
        adapter = Adapters()
        original = adapter.provision_worker
        def bad_worker(*args):
            result = original(*args)
            result["sidecar_token_present"] = True
            return result
        adapter.provision_worker = bad_worker
        runtime = PerTaskOrchestrator(adapter, ALL_GATES)
        with self.assertRaisesRegex(OrchestrationError, "worker_received_privileged_credential"):
            runtime.execute("research docs", ["example.com"])
        self.assertIn("revoke", adapter.calls)
        self.assertIn("destroy_network", adapter.calls)

    def test_worker_and_proxy_must_share_task_peer_identity(self):
        adapter = Adapters()
        adapter.provision_network = lambda task_id: {
            "network_id": "net", "worker_ip": "10.1.0.2", "proxy_peer_ip": "10.1.0.3"
        }
        runtime = PerTaskOrchestrator(adapter, ALL_GATES)
        with self.assertRaisesRegex(OrchestrationError, "worker_proxy_peer_mismatch"):
            runtime.execute("research docs", ["example.com"])
        self.assertIn("revoke", adapter.calls)

    def test_cleanup_failure_never_reports_success(self):
        adapter = Adapters()
        adapter.destroy_worker = lambda worker: (_ for _ in ()).throw(RuntimeError("cleanup failed"))
        runtime = PerTaskOrchestrator(adapter, ALL_GATES)
        with self.assertRaisesRegex(OrchestrationError, "task_cleanup_or_audit_failed"):
            runtime.execute("research docs", ["example.com"])
        self.assertEqual(runtime.status()["activeTasks"], 0)
        self.assertIn("revoke", adapter.calls)
        self.assertIn("destroy_network", adapter.calls)

    def test_wildcards_and_invalid_domains_rejected(self):
        runtime = PerTaskOrchestrator(Adapters(), ALL_GATES)
        for domain in ("*.example.com", "127.0.0.1", "localhost", "example.com/path"):
            with self.subTest(domain=domain):
                with self.assertRaises(OrchestrationError):
                    runtime.execute("research docs", [domain])


if __name__ == "__main__":
    unittest.main()
