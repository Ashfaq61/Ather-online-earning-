"""Fail-closed per-task orchestration contract.

This module coordinates injected deployment adapters; it does not pretend that
Docker/network isolation exists when the deployment has not supplied it.
Execution is denied unless every production gate is explicitly verified.
"""
from dataclasses import dataclass
from enum import Enum
import re
import threading
import time
import uuid


class OrchestrationError(RuntimeError):
    pass


class TaskState(str, Enum):
    CREATED = "CREATED"
    POLICY_ISSUED = "POLICY_ISSUED"
    NETWORK_READY = "NETWORK_READY"
    WORKER_READY = "WORKER_READY"
    RUNNING = "RUNNING"
    SUCCEEDED = "SUCCEEDED"
    FAILED = "FAILED"
    CANCELLED = "CANCELLED"


@dataclass(frozen=True)
class ProductionGates:
    host_default_deny: bool = False
    metadata_blocked: bool = False
    renderer_sandbox_verified: bool = False
    bypass_tests_passed: bool = False
    ollama_model_verified: bool = False
    durable_audit_ready: bool = False

    @property
    def passed(self):
        return all((
            self.host_default_deny,
            self.metadata_blocked,
            self.renderer_sandbox_verified,
            self.bypass_tests_passed,
            self.ollama_model_verified,
            self.durable_audit_ready,
        ))


@dataclass
class TaskRecord:
    task_id: str
    state: TaskState
    created_at: float
    updated_at: float
    error_code: str = ""


class PerTaskOrchestrator:
    """Adapter-driven lifecycle; adapters must provision one network/proxy/worker per task.

    Required adapter methods:
      issue_policy(task_id, domains, ttl) -> opaque policy handle
      provision_network(task_id) -> {network_id, worker_ip, proxy_peer_ip}
      provision_proxy(task_id, policy, network) -> opaque proxy handle
      provision_worker(task_id, network, proxy) -> opaque worker handle
      run_worker(worker, task, timeout_seconds) -> result
      revoke_policy(task_id), destroy_worker(worker), destroy_proxy(proxy),
      destroy_network(network), audit(event_dict)
    """
    def __init__(self, adapters, gates, emergency_stop=lambda: False, max_concurrent=2):
        self.adapters = adapters
        self.gates = gates
        self.emergency_stop = emergency_stop
        self.max_concurrent = max(1, min(int(max_concurrent), 10))
        self._semaphore = threading.BoundedSemaphore(self.max_concurrent)
        self._lock = threading.RLock()
        self._records = {}

    def status(self):
        with self._lock:
            return {
                "executionEnabled": bool(self.gates.passed and not self.emergency_stop()),
                "productionGatesPassed": bool(self.gates.passed),
                "activeTasks": sum(r.state in {
                    TaskState.CREATED, TaskState.POLICY_ISSUED, TaskState.NETWORK_READY,
                    TaskState.WORKER_READY, TaskState.RUNNING
                } for r in self._records.values()),
                "tasks": {key: value.state.value for key, value in self._records.items()},
            }

    def execute(self, task, allowed_domains, ttl_seconds=900, timeout_seconds=120):
        if not self.gates.passed:
            raise OrchestrationError("production_security_gates_incomplete")
        if self.emergency_stop():
            raise OrchestrationError("emergency_stop_active")
        if not isinstance(task, str) or not task.strip() or len(task) > 2000:
            raise OrchestrationError("invalid_task")
        if not isinstance(allowed_domains, (list, tuple)) or not 1 <= len(allowed_domains) <= 50:
            raise OrchestrationError("invalid_domain_allowlist")
        if isinstance(timeout_seconds, bool) or not isinstance(timeout_seconds, int) or not 5 <= timeout_seconds <= 300:
            raise OrchestrationError("invalid_timeout")
        if isinstance(ttl_seconds, bool) or not isinstance(ttl_seconds, int) or not 30 <= ttl_seconds <= 3600:
            raise OrchestrationError("invalid_policy_ttl")
        domains = []
        for domain in allowed_domains:
            if not isinstance(domain, str) or not re.fullmatch(
                r"(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}",
                domain,
            ):
                raise OrchestrationError("invalid_domain_allowlist")
            normalized = domain.lower().rstrip(".")
            if normalized not in domains:
                domains.append(normalized)
        if not self._semaphore.acquire(blocking=False):
            raise OrchestrationError("worker_capacity_exhausted")

        task_id = "task_" + uuid.uuid4().hex
        record = TaskRecord(task_id, TaskState.CREATED, time.time(), time.time())
        with self._lock:
            self._records[task_id] = record
        policy = network = proxy = worker = None
        result = None
        primary_error = None
        cleanup_errors = []
        outcome = TaskState.FAILED
        try:
            self._check_live()
            policy = self.adapters.issue_policy(task_id, domains, ttl_seconds)
            self._transition(record, TaskState.POLICY_ISSUED)
            network = self.adapters.provision_network(task_id)
            self._assert_network_binding(network)
            self._transition(record, TaskState.NETWORK_READY)
            proxy = self.adapters.provision_proxy(task_id, policy, network)
            worker = self.adapters.provision_worker(task_id, network, proxy)
            self._assert_worker_isolated(worker)
            self._transition(record, TaskState.WORKER_READY)
            self._check_live()
            self._transition(record, TaskState.RUNNING)
            result = self.adapters.run_worker(worker, task, timeout_seconds)
            self._check_live()
            outcome = TaskState.SUCCEEDED
        except Exception as exc:
            primary_error = exc
            outcome = TaskState.CANCELLED if str(exc) == "emergency_stop_active" else TaskState.FAILED
            record.error_code = str(exc)[:100]
        finally:
            # Revoke first so active CONNECT tunnels terminate before containers disappear.
            for method, value in (
                ("revoke_policy", task_id), ("destroy_worker", worker),
                ("destroy_proxy", proxy), ("destroy_network", network),
            ):
                if value is None and method != "revoke_policy":
                    continue
                try:
                    getattr(self.adapters, method)(value)
                except Exception:
                    cleanup_errors.append(method)
            if cleanup_errors and outcome == TaskState.SUCCEEDED:
                outcome = TaskState.FAILED
                record.error_code = "cleanup_failed:" + ",".join(cleanup_errors)
            record.state = outcome
            record.updated_at = time.time()
            try:
                self.adapters.audit({
                    "event": "task_finished", "task_id": task_id,
                    "state": outcome.value, "cleanup_errors": cleanup_errors,
                    "error_code": record.error_code,
                })
            except Exception:
                cleanup_errors.append("audit")
                if outcome == TaskState.SUCCEEDED:
                    outcome = TaskState.FAILED
                    record.state = outcome
                    record.error_code = "audit_failed"
            finally:
                self._semaphore.release()

        if primary_error is not None:
            raise primary_error
        if cleanup_errors:
            raise OrchestrationError("task_cleanup_or_audit_failed")
        return {"taskId": task_id, "state": outcome.value, "result": result}

    def _check_live(self):
        if self.emergency_stop():
            raise OrchestrationError("emergency_stop_active")

    @staticmethod
    def _transition(record, state):
        record.state = state
        record.updated_at = time.time()

    @staticmethod
    def _assert_network_binding(network):
        if not isinstance(network, dict) or not all(
            isinstance(network.get(k), str) and network[k]
            for k in ("network_id", "worker_ip", "proxy_peer_ip")
        ):
            raise OrchestrationError("task_network_not_peer_bound")
        if network["worker_ip"] != network["proxy_peer_ip"]:
            raise OrchestrationError("worker_proxy_peer_mismatch")

    @staticmethod
    def _assert_worker_isolated(worker):
        if not isinstance(worker, dict):
            raise OrchestrationError("worker_isolation_unverified")
        if worker.get("sidecar_token_present") or worker.get("proxy_password_present"):
            raise OrchestrationError("worker_received_privileged_credential")
        if worker.get("network_mode") != "task_private":
            raise OrchestrationError("worker_network_not_task_private")
        if worker.get("read_only_root") is not True or worker.get("capabilities_dropped") is not True:
            raise OrchestrationError("worker_hardening_unverified")
