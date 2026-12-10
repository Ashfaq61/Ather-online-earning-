import asyncio
import os
import sys
from urllib.parse import quote

from playwright.async_api import async_playwright

async def main():
    token = os.environ.get("BROWSERLESS_TOKEN", "").strip()
    if not token:
        print("DIAGNOSTIC_FAIL: BROWSERLESS_TOKEN is missing", flush=True)
        return 2

    region = os.environ.get("BROWSERLESS_REGION", "ams").strip().lower()
    if region not in {"ams", "lon", "sfo"}:
        print("DIAGNOSTIC_FAIL: unsupported region", flush=True)
        return 2

    endpoint = f"wss://production-{region}.browserless.io?token={quote(token, safe='')}&timeout=100000"
    async with async_playwright() as p:
        browser = None
        try:
            browser = await asyncio.wait_for(p.chromium.connect_over_cdp(endpoint), timeout=35)
            contexts = browser.contexts
            context = contexts[0] if contexts else await browser.new_context()
            page = await context.new_page()
            response = await asyncio.wait_for(page.goto("https://example.com", wait_until="domcontentloaded", timeout=20000), timeout=25)
            title = await page.title()
            status = response.status if response else "no-response"
            print(f"DIAGNOSTIC_PASS: authenticated CDP connection; example.com status={status}; title={title!r}", flush=True)
            return 0
        except Exception as exc:
            # Never print endpoint, token, or exception strings that may contain URL credentials.
            print(f"DIAGNOSTIC_FAIL: {type(exc).__name__}", flush=True)
            return 1
        finally:
            if browser is not None:
                try:
                    await browser.close()
                except Exception:
                    pass

if __name__ == "__main__":
    try:
        code = asyncio.run(main())
    except Exception as exc:
        print(f"DIAGNOSTIC_FAIL: {type(exc).__name__}", flush=True)
        code = 1
    sys.exit(code)
