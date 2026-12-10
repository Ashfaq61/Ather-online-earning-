"""Private readiness-only endpoint. Browser task execution is deliberately absent."""
import hmac
import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from importlib.metadata import PackageNotFoundError, version
from urllib.parse import urlsplit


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


def readiness_payload(env=None):
    env = os.environ if env is None else env
    installed = browser_use_version()
    provider = env.get("AGENT_MODEL_PROVIDER", "").strip().lower()
    model_name = env.get("AGENT_MODEL_NAME", "").strip()
    endpoint_valid = provider == "ollama" and is_safe_local_ollama_endpoint(
        env.get("AGENT_MODEL_BASE_URL", "")
    )
    model_configured = bool(provider and model_name and endpoint_valid)
    ready = bool(installed and model_configured)
    return {
        "service": "aether-browser-agent-sidecar",
        "status": "READY" if ready else "NOT_CONFIGURED",
        "browserUseVersion": installed,
        "modelConfigured": model_configured,
        "executionEnabled": False,
        "note": "Readiness only; browser task execution is disabled.",
    }, ready


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        route = urlsplit(self.path).path
        if route == "/health":
            payload = {"status": "ok"}
            status = 200
        elif route == "/ready":
            token = os.environ.get("AETHER_SIDECAR_TOKEN", "")
            supplied = self.headers.get("Authorization", "")
            if not token or not hmac.compare_digest(supplied, f"Bearer {token}"):
                self.send_error(401)
                return
            payload, ready = readiness_payload()
            status = 200 if ready else 503
        else:
            self.send_error(404)
            return

        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, _format, *_args):
        return


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", int(os.environ.get("PORT", "8090"))), Handler)
    server.serve_forever()
