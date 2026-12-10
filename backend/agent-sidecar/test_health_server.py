import unittest
from unittest.mock import patch

import health_server


class ReadinessTests(unittest.TestCase):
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


if __name__ == "__main__":
    unittest.main()
