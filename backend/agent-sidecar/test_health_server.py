import http.client
import json
import threading
import unittest
from unittest.mock import patch

import health_server


class ReadinessTests(unittest.TestCase):
    def test_only_private_ollama_service_endpoint_is_accepted(self):
        self.assertTrue(health_server.is_safe_local_ollama_endpoint("http://ollama:11434"))
        for endpoint in (
            "http://127.0.0.1:11434",
            "http://169.254.169.254",
            "https://example.com",
            "http://user:pass@ollama:11434",
            "http://ollama:11434/api/tags",
            "http://ollama:11434?token=secret",
            "http://ollama:8080",
        ):
            self.assertFalse(health_server.is_safe_local_ollama_endpoint(endpoint), endpoint)

    def test_missing_model_configuration_is_not_ready(self):
        with patch.object(health_server, "browser_use_version", return_value="1.0.11"):
            payload, ready = health_server.readiness_payload({})
        self.assertFalse(ready)
        self.assertEqual(payload["status"], "NOT_CONFIGURED")
        self.assertFalse(payload["executionEnabled"])

    def test_requires_provider_model_and_base_url(self):
        env = {
            "AGENT_MODEL_PROVIDER": "ollama",
            "AGENT_MODEL_NAME": "qwen2.5",
        }
        with patch.object(health_server, "browser_use_version", return_value="1.0.11"):
            payload, ready = health_server.readiness_payload(env)
        self.assertFalse(ready)
        self.assertFalse(payload["modelConfigured"])

    def test_configured_model_is_ready_but_execution_stays_disabled(self):
        env = {
            "AGENT_MODEL_PROVIDER": "ollama",
            "AGENT_MODEL_NAME": "qwen2.5",
            "AGENT_MODEL_BASE_URL": "http://ollama:11434",
        }
        with patch.object(health_server, "browser_use_version", return_value="1.0.11"):
            payload, ready = health_server.readiness_payload(env)
        self.assertTrue(ready)
        self.assertEqual(payload["status"], "READY")
        self.assertFalse(payload["executionEnabled"])


class HttpEndpointTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = health_server.ThreadingHTTPServer(("127.0.0.1", 0), health_server.Handler)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.port = cls.server.server_address[1]

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join(timeout=2)

    def request(self, path, headers=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=2)
        connection.request("GET", path, headers=headers or {})
        response = connection.getresponse()
        body = response.read()
        content_type = response.getheader("Content-Type", "")
        connection.close()
        payload = json.loads(body) if body and "application/json" in content_type else {}
        return response.status, payload

    def test_health_endpoint_exposes_only_liveness(self):
        status, payload = self.request("/health")
        self.assertEqual(status, 200)
        self.assertEqual(payload, {"status": "ok"})

    def test_ready_endpoint_requires_bearer_token(self):
        with patch.dict("os.environ", {"AETHER_SIDECAR_TOKEN": "test-token"}):
            status, _ = self.request("/ready")
            self.assertEqual(status, 401)
            status, _ = self.request("/ready", {"Authorization": "Bearer wrong"})
            self.assertEqual(status, 401)

    def test_ready_endpoint_returns_503_when_not_configured(self):
        env = {
            "AETHER_SIDECAR_TOKEN": "test-token",
            "AGENT_MODEL_PROVIDER": "ollama",
            "AGENT_MODEL_NAME": "qwen2.5",
        }
        with patch.dict("os.environ", env, clear=True):
            with patch.object(health_server, "browser_use_version", return_value="1.0.11"):
                status, payload = self.request("/ready", {"Authorization": "Bearer test-token"})
        self.assertEqual(status, 503)
        self.assertEqual(payload["status"], "NOT_CONFIGURED")
        self.assertFalse(payload["executionEnabled"])

    def test_unknown_route_returns_404(self):
        status, _ = self.request("/not-a-route")
        self.assertEqual(status, 404)


if __name__ == "__main__":
    unittest.main()
