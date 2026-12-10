"""Private readiness-only endpoint. No browser actions are exposed in this phase."""
import json
import os
from http.server import BaseHTTPRequestHandler, HTTPServer
from importlib.metadata import PackageNotFoundError, version


def browser_use_version():
    try:
        return version("browser-use")
    except PackageNotFoundError:
        return None


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path not in ("/health", "/ready"):
            self.send_error(404)
            return
        token = os.environ.get("AETHER_SIDECAR_TOKEN", "")
        supplied = self.headers.get("Authorization", "")
        if self.path == "/ready" and (not token or supplied != f"Bearer {token}"):
            self.send_error(401)
            return
        model_configured = bool(os.environ.get("AGENT_MODEL_PROVIDER") and os.environ.get("AGENT_MODEL_NAME"))
        payload = {
            "service": "aether-browser-agent-sidecar",
            "status": "READY" if model_configured and browser_use_version() else "NOT_CONFIGURED",
            "browserUseVersion": browser_use_version(),
            "modelConfigured": model_configured,
            "executionEnabled": False,
            "note": "Readiness only; task execution is intentionally disabled in this integration phase.",
        }
        body = json.dumps(payload).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, _format, *_args):
        return


if __name__ == "__main__":
    server = HTTPServer(("0.0.0.0", int(os.environ.get("PORT", "8090"))), Handler)
    server.serve_forever()
