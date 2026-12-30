"""Private readiness and authenticated task-policy control endpoints."""
import hmac
import json
import os
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from importlib.metadata import PackageNotFoundError, version
from urllib.parse import urlsplit

from task_policy import TaskPolicyError, issue_task_policy, revoke_all_task_policies, revoke_task_policy


def browser_use_version():
    try:
        return version("browser-use")
    except PackageNotFoundError:
        return None


def is_safe_local_ollama_endpoint(raw_url):
    """Allow only the private Docker service endpoint; never arbitrary URLs."""
    try:
        parsed = urlsplit(raw_url.strip())
        port = parsed.port
    except (AttributeError, ValueError):
        return False
    return bool(
        parsed.scheme == "http"
        and parsed.hostname == "ollama"
        and port == 11434
        and not parsed.username
        and not parsed.password
        and parsed.path in ("", "/")
        and not parsed.query
        and not parsed.fragment
    )


def ollama_model_status(model_name, endpoint_valid):
    """Bounded check against the one permitted private Ollama service."""
    if not model_name or not endpoint_valid:
        return False, False
    request = urllib.request.Request(
        "http://ollama:11434/api/tags",
        headers={"Accept": "application/json"},
        method="GET",
    )
    try:
        local_opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        with local_opener.open(request, timeout=3) as response:
            if response.status != 200:
                return False, False
            payload = json.loads(response.read(1024 * 1024))
    except (OSError, urllib.error.URLError, ValueError, json.JSONDecodeError):
        return False, False
    models = payload.get("models", []) if isinstance(payload, dict) else []
    available = any(
        isinstance(item, dict)
        and str(item.get("name") or item.get("model") or "").split(":")[0] == model_name.split(":")[0]
        for item in models
    ) if isinstance(models, list) else False
    return True, available


def readiness_payload(env=None):
    env = os.environ if env is None else env
    installed = browser_use_version()
    provider = env.get("AGENT_MODEL_PROVIDER", "").strip().lower()
    model_name = env.get("AGENT_MODEL_NAME", "").strip()
    endpoint_valid = provider == "ollama" and is_safe_local_ollama_endpoint(
        env.get("AGENT_MODEL_BASE_URL", "")
    )
    model_configured = bool(provider and model_name and endpoint_valid)
    model_reachable, model_available = ollama_model_status(model_name, endpoint_valid)
    ready = bool(installed and model_configured and model_reachable and model_available)
    return {
        "service": "aether-browser-agent-sidecar",
        "status": "READY" if ready else "NOT_CONFIGURED",
        "browserUseVersion": installed,
        "modelConfigured": model_configured,
        "modelReachable": model_reachable,
        "modelAvailable": model_available,
        "executionEnabled": False,
        "note": "Readiness only; browser task execution remains disabled pending deployment security gates.",
    }, ready


class Handler(BaseHTTPRequestHandler):
    def _json(self, status, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _authorized(self):
        token = os.environ.get("AETHER_SIDECAR_TOKEN", "")
        supplied = self.headers.get("Authorization", "")
        configured = len(token) >= 32 and "replace-with" not in token.lower() and "change_me" not in token.lower()
        return bool(configured and hmac.compare_digest(supplied, f"Bearer {token}"))

    def do_GET(self):
        route = urlsplit(self.path).path
        if route == "/health":
            self._json(200, {"status": "ok"})
        elif route == "/ready":
            if not self._authorized():
                self.send_error(401)
                return
            payload, ready = readiness_payload()
            self._json(200 if ready else 503, payload)
        else:
            self.send_error(404)

    def do_POST(self):
        route = urlsplit(self.path).path
        if route not in ("/tasks/issue", "/tasks/revoke", "/tasks/revoke-all"):
            self.send_error(404)
            return
        if not self._authorized():
            self.send_error(401)
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_error(400)
            return
        if length <= 0 or length > 16 * 1024:
            self.send_error(413 if length > 16 * 1024 else 400)
            return
        try:
            payload = json.loads(self.rfile.read(length))
            if not isinstance(payload, dict):
                raise ValueError("JSON object required")
            policy_path = os.environ.get("EGRESS_TASK_POLICY_FILE", "/run/aether/task-policies.json")
            if route == "/tasks/issue":
                issued = issue_task_policy(
                    policy_path,
                    payload.get("allowed_domains"),
                    payload.get("ttl_seconds", 900),
                    payload.get("task_id"),
                )
                # The proxy password is returned once; only its digest is stored.
                self._json(201, issued)
            elif route == "/tasks/revoke":
                revoked = revoke_task_policy(policy_path, payload.get("task_id"))
                self._json(200, {"revoked": revoked, "task_id": payload.get("task_id")})
            else:
                revoked_count = revoke_all_task_policies(policy_path)
                self._json(200, {"revokedCount": revoked_count})
        except (TaskPolicyError, ValueError, TypeError) as exc:
            self._json(400, {"error": str(exc)[:180]})

    def log_message(self, _format, *_args):
        return


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", int(os.environ.get("PORT", "8090"))), Handler)
    server.serve_forever()
