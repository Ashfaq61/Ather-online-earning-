"""Docker Engine adapter for per-task network, proxy, and worker isolation.

The adapter provisions Docker resources but never self-certifies host firewall,
metadata, renderer sandbox, Ollama, or durable-audit gates. A separately reviewed
worker_runner callback is required; without it execution fails closed.
"""
from __future__ import annotations

import ipaddress
import json
import os
import re
import threading
from pathlib import Path


class DockerAdapterError(RuntimeError):
    pass


def _require_digest_image(value: str, name: str) -> str:
    if not isinstance(value, str) or not re.fullmatch(r"[^\\s]+@sha256:[a-f0-9]{64}", value):
        raise DockerAdapterError(name + "_image_must_be_pinned_by_sha256")
    return value


def _safe_task_id(value: str) -> str:
    if not isinstance(value, str) or not re.fullmatch(r"task_[a-f0-9]{32}", value):
        raise DockerAdapterError("invalid_task_id")
    return value


class DockerTaskAdapters:
    """Implements the PerTaskOrchestrator adapter contract using docker-py.

    Access to the Docker socket is root-equivalent. This class belongs only in a
    dedicated trusted coordinator, never in the Browser Use worker.
    """
    def __init__(
        self, *, policy_file, policy_mount_path="/run/aether/task-policies.json",
        egress_network, proxy_image, worker_image, worker_runner=None,
        audit_writer=None, docker_client=None, subnet_pool="10.231.0.0/16",
        worker_memory="1g", worker_pids_limit=256,
    ):
        self.policy_file = str(Path(policy_file).resolve())
        self.policy_mount_path = policy_mount_path
        self.proxy_image = _require_digest_image(proxy_image, "proxy")
        self.worker_image = _require_digest_image(worker_image, "worker")
        self.worker_runner = worker_runner
        self.audit_writer = audit_writer
        self.worker_memory = worker_memory
        self.worker_pids_limit = int(worker_pids_limit)
        if not 32 <= self.worker_pids_limit <= 1024:
            raise DockerAdapterError("worker_pids_limit_out_of_range")
        self.pool = ipaddress.ip_network(subnet_pool, strict=True)
        if self.pool.version != 4 or not 16 <= self.pool.prefixlen <= 24:
            raise DockerAdapterError("subnet_pool_must_be_ipv4_between_16_and_24")
        if not os.path.isfile(self.policy_file):
            raise DockerAdapterError("host_policy_file_missing")
        if Path(policy_mount_path).name != Path(self.policy_file).name or not policy_mount_path.startswith("/run/aether/"):
            raise DockerAdapterError("policy_file_must_be_mounted_by_shared_directory")
        if docker_client is None:
            try:
                import docker
                docker_client = docker.from_env()
            except Exception as exc:
                raise DockerAdapterError("docker_engine_client_unavailable") from exc
        self.client = docker_client
        self._lock = threading.RLock()
        self._resources = {}
        self._allocated_subnets = set()
        self._egress = self.client.networks.get(egress_network)
        attrs = getattr(self._egress, "attrs", {}) or {}
        if attrs.get("Internal") is True:
            raise DockerAdapterError("egress_network_must_allow_outbound_traffic")
        if attrs.get("EnableIPv6") is True:
            raise DockerAdapterError("egress_network_ipv6_must_be_disabled_until_verified")

    def issue_policy(self, task_id, domains, ttl):
        from task_policy import issue_task_policy
        _safe_task_id(task_id)
        result = issue_task_policy(self.policy_file, list(domains), ttl, task_id=task_id)
        # Raw token is intentionally discarded; peer-bound mode needs no worker secret.
        return {"task_id": task_id, "expires_at": result["expires_at"]}

    def _allocate_subnet(self, task_id):
        candidates = list(self.pool.subnets(new_prefix=24))
        start = int(task_id[-8:], 16) % len(candidates)
        with self._lock:
            for offset in range(len(candidates)):
                candidate = str(candidates[(start + offset) % len(candidates)])
                if candidate not in self._allocated_subnets:
                    self._allocated_subnets.add(candidate)
                    return candidate
        raise DockerAdapterError("task_network_subnet_pool_exhausted")

    def provision_network(self, task_id):
        _safe_task_id(task_id)
        subnet = self._allocate_subnet(task_id)
        try:
            network = self.client.networks.create(
                name="aether-" + task_id, driver="bridge", internal=True,
                enable_ipv6=False, check_duplicate=True,
                ipam={"Config": [{
                    "Subnet": subnet,
                    "Gateway": str(ipaddress.ip_network(subnet).network_address + 1),
                }]},
                labels={"aether.managed": "true", "aether.task_id": task_id},
                attachable=False,
            )
            block = ipaddress.ip_network(subnet)
            resource = {
                "network": network, "network_id": network.id, "subnet": subnet,
                "worker_ip": str(block.network_address + 2),
                "proxy_ip": str(block.network_address + 3),
            }
            with self._lock:
                self._resources[task_id] = resource
            return {
                "network_id": network.id,
                "worker_ip": resource["worker_ip"],
                "proxy_peer_ip": resource["worker_ip"],
            }
        except Exception:
            with self._lock:
                self._allocated_subnets.discard(subnet)
            raise

    def provision_proxy(self, task_id, policy, network):
        _safe_task_id(task_id)
        resource = self._resource(task_id)
        if network.get("network_id") != resource["network_id"]:
            raise DockerAdapterError("task_network_handle_mismatch")
        # Mount the directory, not the policy file: task_policy uses atomic
        # os.replace(), which would otherwise leave a file bind mount stale.
        proxy = self.client.containers.create(
            self.proxy_image, name="aether-proxy-" + task_id, detach=True,
            environment={
                "EGRESS_PROXY_BIND": "0.0.0.0",
                "EGRESS_PROXY_PORT": "8888",
                "EGRESS_TASK_POLICY_FILE": self.policy_mount_path,
                "EGRESS_PROXY_AUTH_MODE": "peer",
                "EGRESS_PROXY_TASK_ID": task_id,
                "EGRESS_PROXY_ALLOWED_PEER_IPS": resource["worker_ip"],
            },
            volumes={
                str(Path(self.policy_file).parent): {
                    "bind": "/run/aether", "mode": "ro",
                }
            },
            network=resource["network"].name,
            networking_config=self.client.api.create_networking_config({
                resource["network"].name: self.client.api.create_endpoint_config(
                    ipv4_address=resource["proxy_ip"]
                )
            }),
            read_only=True, cap_drop=["ALL"],
            security_opt=["no-new-privileges:true"], mem_limit="128m",
            pids_limit=64,
            tmpfs={"/tmp": "rw,noexec,nosuid,size=16m"},
            labels={"aether.managed": "true", "aether.task_id": task_id, "aether.role": "proxy"},
        )
        resource["proxy"] = proxy
        try:
            proxy.start()
            self._egress.connect(proxy)
        except Exception:
            try:
                proxy.remove(force=True, v=True)
            finally:
                resource.pop("proxy", None)
            raise
        return {"id": proxy.id, "name": proxy.name, "_container": proxy}

    def provision_worker(self, task_id, network, proxy):
        _safe_task_id(task_id)
        resource = self._resource(task_id)
        if network.get("network_id") != resource["network_id"] or not resource.get("proxy"):
            raise DockerAdapterError("task_proxy_network_not_ready")
        worker = self.client.containers.create(
            self.worker_image, name="aether-worker-" + task_id,
            command=["python", "-c", "import time; time.sleep(3600)"],
            detach=True, network=resource["network"].name,
            networking_config=self.client.api.create_networking_config({
                resource["network"].name: self.client.api.create_endpoint_config(
                    ipv4_address=resource["worker_ip"]
                )
            }),
            read_only=True, cap_drop=["ALL"],
            security_opt=["no-new-privileges:true"],
            mem_limit=self.worker_memory, pids_limit=self.worker_pids_limit,
            tmpfs={"/tmp": "rw,noexec,nosuid,size=512m"},
            labels={"aether.managed": "true", "aether.task_id": task_id, "aether.role": "worker"},
        )
        try:
            worker.start()
        except Exception:
            worker.remove(force=True, v=True)
            raise
        resource["worker"] = worker
        return {
            "_container": worker, "id": worker.id,
            "network_mode": "task_private", "read_only_root": True,
            "capabilities_dropped": True, "sidecar_token_present": False,
            "proxy_password_present": False,
        }

    def run_worker(self, worker, task, timeout_seconds):
        if not callable(self.worker_runner):
            raise DockerAdapterError("isolated_worker_runner_not_configured")
        container = self.client.containers.get(worker["id"])
        return self.worker_runner(container, task, timeout_seconds)

    def revoke_policy(self, task_id):
        from task_policy import revoke_task_policy
        return revoke_task_policy(self.policy_file, task_id)

    @staticmethod
    def _remove_container(handle):
        if handle is None:
            return
        container = handle.get("_container") if isinstance(handle, dict) else None
        if container is None or not handle.get("id"):
            raise DockerAdapterError("container_handle_not_resolvable")
        try:
            container.remove(force=True, v=True)
        except Exception as exc:
            if getattr(exc, "status_code", None) != 404:
                raise

    def destroy_worker(self, worker):
        self._remove_container(worker)

    def destroy_proxy(self, proxy):
        self._remove_container(proxy)

    def destroy_network(self, network):
        if network is None:
            return
        with self._lock:
            task_id = next((
                key for key, value in self._resources.items()
                if value["network_id"] == network.get("network_id")
            ), None)
            resource = self._resources.get(task_id) if task_id else None
        if resource is None:
            raise DockerAdapterError("network_handle_not_resolvable")
        # Keep the subnet reserved if Docker refuses removal; reusing it could
        # collide with a leaked network and route traffic into the wrong task.
        resource["network"].remove()
        with self._lock:
            self._resources.pop(task_id, None)
            self._allocated_subnets.discard(resource["subnet"])

    def audit(self, event):
        if not callable(self.audit_writer):
            raise DockerAdapterError("durable_audit_writer_not_configured")
        self.audit_writer(json.dumps(event, sort_keys=True, separators=(",", ":")))

    def _resource(self, task_id):
        with self._lock:
            value = self._resources.get(task_id)
        if value is None:
            raise DockerAdapterError("task_network_not_provisioned")
        return value
