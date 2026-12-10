import os
import tempfile
import unittest

from docker_task_adapters import DockerAdapterError, DockerTaskAdapters


DIGEST = "registry.example/aether@sha256:" + ("a" * 64)
TASK = "task_" + ("b" * 32)


class FakeNetwork:
    def __init__(self, name, network_id, attrs=None):
        self.name = name
        self.id = network_id
        self.attrs = attrs or {}
        self.removed = False
        self.connected = []

    def connect(self, container):
        self.connected.append(container)

    def remove(self):
        self.removed = True


class FakeContainer:
    def __init__(self, name, container_id, kwargs):
        self.name = name
        self.id = container_id
        self.kwargs = kwargs
        self.started = False
        self.removed = False

    def start(self):
        self.started = True

    def remove(self, force=False, v=False):
        self.removed = True


class FakeNetworks:
    def __init__(self):
        self.created = []
        self.egress = FakeNetwork("egress", "egress-id", {"Internal": False, "EnableIPv6": False})

    def get(self, _name):
        return self.egress

    def create(self, **kwargs):
        network = FakeNetwork(kwargs["name"], "net-id-" + str(len(self.created)))
        network.kwargs = kwargs
        self.created.append(network)
        return network


class FakeContainers:
    def __init__(self):
        self.created = []

    def create(self, image, **kwargs):
        container = FakeContainer(kwargs["name"], "container-" + str(len(self.created)), {"image": image, **kwargs})
        self.created.append(container)
        return container

    def get(self, container_id):
        return next(c for c in self.created if c.id == container_id)


class FakeAPI:
    @staticmethod
    def create_endpoint_config(**kwargs):
        return kwargs

    @staticmethod
    def create_networking_config(value):
        return value


class FakeDocker:
    def __init__(self):
        self.networks = FakeNetworks()
        self.containers = FakeContainers()
        self.api = FakeAPI()


class DockerAdapterTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.policy = os.path.join(self.temp.name, "task-policies.json")
        with open(self.policy, "w", encoding="utf-8") as handle:
            handle.write("[]")
        self.docker = FakeDocker()
        self.adapter = DockerTaskAdapters(
            policy_file=self.policy,
            egress_network="egress",
            proxy_image=DIGEST,
            worker_image=DIGEST,
            docker_client=self.docker,
            worker_runner=lambda _container, task, _timeout: {"accepted": task},
            audit_writer=lambda _event: None,
        )

    def tearDown(self):
        self.temp.cleanup()

    def test_rejects_mutable_image_tags(self):
        with self.assertRaisesRegex(DockerAdapterError, "pinned_by_sha256"):
            DockerTaskAdapters(
                policy_file=self.policy, egress_network="egress",
                proxy_image="latest", worker_image=DIGEST, docker_client=self.docker,
            )

    def test_worker_network_is_internal_and_proxy_is_only_egress_peer(self):
        policy = self.adapter.issue_policy(TASK, ["example.com"], 300)
        network = self.adapter.provision_network(TASK)
        self.assertEqual(network["worker_ip"], network["proxy_peer_ip"])
        created_network = self.docker.networks.created[0]
        self.assertTrue(created_network.kwargs["internal"])
        proxy = self.adapter.provision_proxy(TASK, policy, network)
        worker = self.adapter.provision_worker(TASK, network, proxy)

        proxy_container = self.docker.containers.created[0]
        worker_container = self.docker.containers.created[1]
        self.assertEqual(proxy_container.kwargs["environment"]["EGRESS_PROXY_AUTH_MODE"], "peer")
        self.assertEqual(
            proxy_container.kwargs["environment"]["EGRESS_PROXY_ALLOWED_PEER_IPS"],
            network["worker_ip"],
        )
        self.assertEqual(proxy_container.kwargs["volumes"][os.path.dirname(self.policy)]["mode"], "ro")
        self.assertNotIn("environment", worker_container.kwargs)
        self.assertTrue(worker_container.kwargs["read_only"])
        self.assertEqual(worker_container.kwargs["cap_drop"], ["ALL"])
        self.assertEqual(worker["network_mode"], "task_private")
        result = self.adapter.run_worker(worker, "inspect public docs", 30)
        self.assertEqual(result, {"accepted": "inspect public docs"})

        self.adapter.revoke_policy(TASK)
        self.adapter.destroy_worker(worker)
        self.adapter.destroy_proxy(proxy)
        self.adapter.destroy_network(network)
        self.assertTrue(worker_container.removed)
        self.assertTrue(proxy_container.removed)
        self.assertTrue(created_network.removed)

    def test_execution_fails_closed_without_worker_runner(self):
        self.adapter.worker_runner = None
        with self.assertRaisesRegex(DockerAdapterError, "runner_not_configured"):
            self.adapter.run_worker({"id": "x"}, "task", 30)

    def test_refuses_internal_egress_network(self):
        self.docker.networks.egress.attrs["Internal"] = True
        with self.assertRaisesRegex(DockerAdapterError, "must_allow_outbound"):
            DockerTaskAdapters(
                policy_file=self.policy, egress_network="egress",
                proxy_image=DIGEST, worker_image=DIGEST, docker_client=self.docker,
            )


if __name__ == "__main__":
    unittest.main()
