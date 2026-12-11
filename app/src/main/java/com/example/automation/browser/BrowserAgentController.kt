package com.example.automation.browser

import android.graphics.Bitmap
import android.webkit.WebView
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject

data class BrowserDomElement(
    val tag: String,
    val label: String,
    val selector: String,
    val href: String = ""
)

data class BrowserDomSnapshot(
    val url: String,
    val title: String,
    val textPreview: String,
    val interactiveElements: List<BrowserDomElement>,
    val securityBarrierDetected: String? = null,
    val screenshotBitmap: Bitmap? = null
)

data class BrowserJobLink(
    val title: String,
    val url: String,
    val summary: String
)

/**
 * Provides real WebView DOM inspection, permitted action execution,
 * CAPTCHA/login barrier detection, bitmap screenshot capture, and post-action verification.
 */
object BrowserAgentController {

    fun isUrlPermitted(url: String): Boolean {
        // Preserve AETHER's general research browser support for public HTTPS sites and
        // explicitly entered local HTTP endpoints (for example an on-device Ollama server).
        // Dedicated Fiverr/Freelancer profile windows apply their own strict host allowlist.
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        if (uri.userInfo != null) return false
        return !uri.host.isNullOrBlank()
    }
    fun detectSecurityBarrier(title: String, bodyText: String, url: String, hasPasswordInput: Boolean, hasCaptchaFrame: Boolean): String? {
        val combined = "$title $bodyText $url".lowercase()
        return when {
            hasCaptchaFrame || "captcha" in combined || "cf-challenge" in combined ||
                "verify you are human" in combined || "cloudflare" in title.lowercase() ->
                "CAPTCHA / anti-bot challenge detected — manual human completion required (no automated bypass)."
            hasPasswordInput || "sign in" in title.lowercase() || "log in" in title.lowercase() ||
                "two-factor" in combined || "enter otp" in combined ->
                "Login / 2FA authentication screen detected — human approval & manual credential entry required."
            else -> null
        }
    }

    fun inspectDom(webView: WebView, onResult: (BrowserDomSnapshot) -> Unit) {
        val script = """
            (function() {
              var els = [];
              var nodes = document.querySelectorAll('a, button, input, textarea, select, [role="button"]');
              for (var i = 0; i < Math.min(nodes.length, 30); i++) {
                var n = nodes[i];
                var text = (n.innerText || n.value || n.placeholder || n.getAttribute('aria-label') || n.name || '').trim();
                var idSel = n.id ? ('#' + n.id) : (n.tagName.toLowerCase() + (n.name ? ('[name="' + n.name + '"]') : (':nth-of-type(' + (i+1) + ')')));
                els.push({
                  tag: n.tagName.toLowerCase(),
                  label: text.slice(0, 60),
                  selector: idSel,
                  href: n.href || ''
                });
              }
              var hasPwd = !!document.querySelector('input[type="password"]');
              var hasCaptcha = !!document.querySelector('iframe[src*="recaptcha"], iframe[src*="hcaptcha"], iframe[src*="turnstile"], .g-recaptcha, .h-captcha');
              return JSON.stringify({
                url: window.location.href,
                title: document.title || '',
                text: (document.body ? document.body.innerText : '').slice(0, 1000),
                hasPwd: hasPwd,
                hasCaptcha: hasCaptcha,
                elements: els
              });
            })();
        """.trimIndent()

        webView.evaluateJavascript(script) { raw ->
            val parsed = parseJsJson(raw)
            val bitmap = captureWebViewBitmap(webView)
            if (parsed == null) {
                onResult(
                    BrowserDomSnapshot(
                        url = webView.url.orEmpty(),
                        title = webView.title.orEmpty(),
                        textPreview = "Unable to inspect DOM on current page.",
                        interactiveElements = emptyList(),
                        securityBarrierDetected = null,
                        screenshotBitmap = bitmap
                    )
                )
                return@evaluateJavascript
            }
            val arr = parsed.optJSONArray("elements") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        BrowserDomElement(
                            tag = o.optString("tag"),
                            label = o.optString("label").ifBlank { "[${o.optString("tag")}]" },
                            selector = o.optString("selector"),
                            href = o.optString("href")
                        )
                    )
                }
            }
            val urlStr = parsed.optString("url", webView.url.orEmpty())
            val titleStr = parsed.optString("title", webView.title.orEmpty())
            val textStr = parsed.optString("text")
            val barrier = detectSecurityBarrier(
                title = titleStr,
                bodyText = textStr,
                url = urlStr,
                hasPasswordInput = parsed.optBoolean("hasPwd", false),
                hasCaptchaFrame = parsed.optBoolean("hasCaptcha", false)
            )
            onResult(
                BrowserDomSnapshot(
                    url = urlStr,
                    title = titleStr,
                    textPreview = textStr,
                    interactiveElements = list,
                    securityBarrierDetected = barrier,
                    screenshotBitmap = bitmap
                )
            )
        }
    }

    /** Read-only extraction of visible anchor cards; callers must apply marketplace URL policy. */
    fun inspectJobLinks(webView: WebView, onResult: (List<BrowserJobLink>) -> Unit) {
        val script = """
            (function() {
              var links = [];
              var anchors = document.querySelectorAll('a[href]');
              for (var i = 0; i < Math.min(anchors.length, 150); i++) {
                var a = anchors[i];
                if (!a.getClientRects().length) continue;
                var title = (a.innerText || a.getAttribute('aria-label') || a.title || '').trim();
                if (title.length < 8) continue;
                var url = new URL(a.href, window.location.href).href;
                var card = a.closest('article, li, [role="listitem"]') || a.parentElement;
                var summary = ((card && card.innerText) || title).replace(/\\s+/g, ' ').trim();
                links.push({ title: title.slice(0, 180), url: url, summary: summary.slice(0, 700) });
              }
              return JSON.stringify({ links: links });
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { raw ->
            val parsed = parseJsJson(raw)
            val arr = parsed?.optJSONArray("links") ?: JSONArray()
            val links = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val url = item.optString("url").trim()
                    val title = item.optString("title").trim()
                    if (url.isNotBlank() && title.isNotBlank()) {
                        add(BrowserJobLink(title, url, item.optString("summary").trim()))
                    }
                }
            }
            onResult(links)
        }
    }

    fun clickSelector(webView: WebView, selector: String, onVerified: (Boolean, String) -> Unit) {
        val safeSelector = JSONObject.quote(selector)
        val script = """
            (function() {
              var el = document.querySelector($safeSelector);
              if (!el) return "NOT_FOUND";
              var host = (window.location.hostname || '').toLowerCase();
              var isMarketplace = ['upwork.com','www.upwork.com','fiverr.com','www.fiverr.com','freelancer.com','www.freelancer.com'].indexOf(host) >= 0;
              var label = ((el.innerText || el.value || el.getAttribute('aria-label') || '') + ' ' + (el.name || '')).toLowerCase();
              var isCommit = (el.type || '').toLowerCase() === 'submit' ||
                /send|submit proposal|accept offer|accept contract|hire|place bid|withdraw|release milestone|create milestone|start contract/.test(label);
              if (isMarketplace && isCommit) return "BLOCKED_APPROVAL_REQUIRED";
              el.scrollIntoView({behavior: 'smooth', block: 'center'});
              el.click();
              return "CLICKED:" + (el.innerText || el.tagName);
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { raw ->
            val cleaned = cleanJsString(raw)
            val ok = cleaned.startsWith("CLICKED:")
            onVerified(ok, if (cleaned == "BLOCKED_APPROVAL_REQUIRED") "Blocked: marketplace submission/action requires human approval." else cleaned)
        }
    }

    fun fillInputSelector(webView: WebView, selector: String, value: String, onVerified: (Boolean, String) -> Unit) {
        val safeSelector = JSONObject.quote(selector)
        val safeValue = JSONObject.quote(value)
        val script = """
            (function() {
              var el = document.querySelector($safeSelector);
              if (!el) return "NOT_FOUND";
              var kind = (el.type || '').toLowerCase();
              var autocomplete = (el.autocomplete || '').toLowerCase();
              var name = (el.name || el.id || '').toLowerCase();
              if (kind === 'password' || kind === 'hidden' || kind === 'tel' ||
                  autocomplete === 'one-time-code' || /otp|one.?time.?code|verification.?code/.test(name)) return "BLOCKED_SENSITIVE_FIELD";
              el.focus();
              el.value = $safeValue;
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
              return el.value === $safeValue ? "VERIFIED_VALUE" : "MISMATCH";
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { raw ->
            val cleaned = cleanJsString(raw)
            val ok = cleaned == "VERIFIED_VALUE"
            onVerified(ok, if (cleaned == "BLOCKED_SENSITIVE_FIELD") "Blocked: password, OTP, telephone and hidden fields require manual entry." else cleaned)
        }
    }

    fun scrollPage(webView: WebView, down: Boolean, onVerified: (Boolean, String) -> Unit) {
        val delta = if (down) 520 else -520
        val script = """
            (function() {
              var before = window.scrollY;
              window.scrollBy(0, $delta);
              return "SCROLL:" + before + "->" + window.scrollY;
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { raw ->
            val cleaned = cleanJsString(raw)
            onVerified(cleaned.startsWith("SCROLL:"), cleaned)
        }
    }

    fun captureWebViewBitmap(webView: WebView): Bitmap? {
        return runCatching {
            val w = webView.width.coerceAtLeast(1)
            val h = webView.height.coerceAtLeast(1)
            if (w <= 1 || h <= 1) return null
            val bitmap = Bitmap.createBitmap(w, h.coerceAtMost(1200), Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            webView.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun cleanJsString(raw: String?): String {
        if (raw == null || raw == "null") return ""
        return runCatching { JSONObject("{\"v\":$raw}").getString("v") }
            .getOrDefault(raw.trim('"'))
    }

    private fun parseJsJson(raw: String?): JSONObject? {
        val unescaped = cleanJsString(raw)
        if (unescaped.isBlank()) return null
        return runCatching { JSONObject(unescaped) }.getOrNull()
    }
}
