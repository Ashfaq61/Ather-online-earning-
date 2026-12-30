"""Launch an isolated Chromium instance attached through Browser Use CDP.

No proxy password or coordinator secret enters the Browser Use process. The
browser talks to a task-dedicated proxy whose source-peer IP is authorized by
the proxy on a one-task private Docker network.
"""
import asyncio
import os
import shutil
import subprocess
import tempfile
import time
from pathlib import Path
from urllib.parse import urlsplit

from egress_policy import normalize_hostname

PROXY_URL = "http://egress-proxy:8888"
DEVTOOLS_TIMEOUT_SECONDS = 20


def validate_task_domains(domains):
    if not isinstance(domains, list) or not domains or len(domains) > 50:
        raise ValueError("one to 50 explicit task domains are required")
    normalized = []
    for domain in domains:
        value = normalize_hostname(domain)
        if value not in normalized:
            normalized.append(value)
    return normalized


def chromium_executable(env=None):
    env = os.environ if env is None else env
    configured = env.get("CHROMIUM_EXECUTABLE", "").strip()
    candidates = [configured] if configured else []
    candidates.extend(("chromium", "chromium-browser", "google-chrome", "google-chrome-stable"))
    for candidate in candidates:
        found = shutil.which(candidate) if not os.path.isabs(candidate) else candidate
        if found and os.path.isfile(found) and os.access(found, os.X_OK):
            return found
    raise RuntimeError("No executable Chromium binary found in the worker image")


def build_chromium_args(executable, profile_dir, proxy_url=PROXY_URL, no_sandbox=False):
    parsed = urlsplit(proxy_url)
    if (
        parsed.scheme != "http"
        or parsed.hostname != "egress-proxy"
        or parsed.port != 8888
        or parsed.username
        or parsed.password
        or parsed.path not in ("", "/")
        or parsed.query
        or parsed.fragment
    ):
        raise ValueError("browser proxy must be the private task egress proxy")
    args = [
        executable,
        "--headless=new",
        "--disable-gpu",
        "--disable-dev-shm-usage",
        "--no-first-run",
        "--no-default-browser-check",
        "--disable-background-networking",
        "--dns-prefetch-disable",
        "--disable-sync",
        "--disable-component-update",
        "--disable-default-apps",
        "--disable-quic",
        "--force-webrtc-ip-handling-policy=disable_non_proxied_udp",
        "--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE egress-proxy",
        "--proxy-server=http://egress-proxy:8888",
        "--proxy-bypass-list=<-loopback>",
        "--remote-debugging-address=127.0.0.1",
        "--remote-debugging-port=0",
        f"--user-data-dir={profile_dir}",
        "about:blank",
    ]
    if no_sandbox:
        args.insert(1, "--no-sandbox")
    return args


class IsolatedChromium:
    def __init__(self, allowed_domains, executable=None):
        self.allowed_domains = validate_task_domains(allowed_domains)
        self.executable = executable or chromium_executable()
        self.temp_dir = None
        self.process = None
        self.browser = None
        self.cdp_url = None
        self.stderr_path = None
        self.stderr_handle = None

    async def start(self):
        if self.process is not None:
            raise RuntimeError("Chromium session already started")
        self.temp_dir = tempfile.mkdtemp(prefix="aether-chromium-")
        try:
            profile = str(Path(self.temp_dir) / "profile")
            os.makedirs(profile, mode=0o700)
            test_container = os.environ.get("AETHER_CONTAINER_ISOLATED", "").lower() == "true"
            no_sandbox = (
                test_container
                and os.environ.get("AETHER_CHROMIUM_NO_SANDBOX", "").lower() == "true"
            )
            args = build_chromium_args(self.executable, profile, no_sandbox=no_sandbox)
            self.stderr_path = str(Path(self.temp_dir) / "chromium.stderr.log")
            self.stderr_handle = open(self.stderr_path, "w", encoding="utf-8")
            self.process = subprocess.Popen(
                args,
                stdin=subprocess.DEVNULL,
                stdout=subprocess.DEVNULL,
                stderr=self.stderr_handle,
                close_fds=True,
                start_new_session=True,
            )
            active_port = Path(profile) / "DevToolsActivePort"
            deadline = time.monotonic() + DEVTOOLS_TIMEOUT_SECONDS
            port = None
            while time.monotonic() < deadline:
                if self.process.poll() is not None:
                    if self.stderr_handle:
                        self.stderr_handle.flush()
                    try:
                        detail = Path(self.stderr_path).read_text(encoding="utf-8", errors="replace")[-4000:]
                    except OSError:
                        detail = "no Chromium diagnostic output"
                    raise RuntimeError(
                        "Chromium exited before its private DevTools endpoint became ready: " + detail.strip()
                    )
                try:
                    lines = active_port.read_text(encoding="ascii").splitlines()
                    candidate = int(lines[0])
                    if 1 <= candidate <= 65535 and len(lines) >= 2 and lines[1].startswith("/devtools/browser/"):
                        port = candidate
                        break
                except (OSError, ValueError, IndexError):
                    pass
                await asyncio.sleep(0.1)
            if port is None:
                raise TimeoutError("Chromium DevTools endpoint did not become ready")
            self.cdp_url = f"http://127.0.0.1:{port}"
            from browser_use import Browser

            self.browser = Browser(
                cdp_url=self.cdp_url,
                allowed_domains=self.allowed_domains,
                block_ip_addresses=True,
                live_view=False,
            )
            await self.browser.start()
            return self
        except BaseException:
            await self.close()
            raise

    async def close(self):
        if self.browser is not None:
            try:
                await self.browser.stop()
            except Exception:
                # Chromium process teardown below is the final cleanup boundary.
                pass
            finally:
                self.browser = None
        if self.process is not None:
            if self.process.poll() is None:
                self.process.terminate()
                try:
                    self.process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    self.process.kill()
                    self.process.wait(timeout=3)
            self.process = None
        if self.stderr_handle is not None:
            try:
                self.stderr_handle.close()
            except OSError:
                pass
            self.stderr_handle = None
        if self.temp_dir:
            shutil.rmtree(self.temp_dir, ignore_errors=True)
            self.temp_dir = None
        self.stderr_path = None
        self.cdp_url = None

    async def __aenter__(self):
        return await self.start()

    async def __aexit__(self, _exc_type, _exc, _tb):
        await self.close()
