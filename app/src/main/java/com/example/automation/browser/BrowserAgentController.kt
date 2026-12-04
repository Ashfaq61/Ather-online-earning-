package com.example.automation.browser

import android.graphics.Bitmap
import android.webkit.WebView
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
    val screenshotBitmap: Bitmap? = null
)

/**
 * Provides real WebView DOM inspection, permitted action execution,
 * bitmap screenshot capture, and post-action verification.
 */
object BrowserAgentController {

    fun isUrlPermitted(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return false
        return true
    }

    fun inspectDom(webView: WebView, onResult: (BrowserDomSnapshot) -> Unit) {
        val script = """
            (function() {
              var els = [];
              var nodes = document.querySelectorAll('a, button, input, textarea, select, [role="button"]');
              for (var i = 0; i < Math.min(nodes.length, 25); i++) {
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
              return JSON.stringify({
                url: window.location.href,
                title: document.title || '',
                text: (document.body ? document.body.innerText : '').slice(0, 800),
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
            onResult(
                BrowserDomSnapshot(
                    url = parsed.optString("url", webView.url.orEmpty()),
                    title = parsed.optString("title", webView.title.orEmpty()),
                    textPreview = parsed.optString("text"),
                    interactiveElements = list,
                    screenshotBitmap = bitmap
                )
            )
        }
    }

    fun clickSelector(webView: WebView, selector: String, onVerified: (Boolean, String) -> Unit) {
        val safeSelector = JSONObject.quote(selector)
        val script = """
            (function() {
              var el = document.querySelector($safeSelector);
              if (!el) return "NOT_FOUND";
              el.scrollIntoView({behavior: 'smooth', block: 'center'});
              el.click();
              return "CLICKED:" + (el.innerText || el.tagName);
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { raw ->
            val cleaned = cleanJsString(raw)
            val ok = cleaned.startsWith("CLICKED:")
            onVerified(ok, cleaned)
        }
    }

    fun fillInputSelector(webView: WebView, selector: String, value: String, onVerified: (Boolean, String) -> Unit) {
        val safeSelector = JSONObject.quote(selector)
        val safeValue = JSONObject.quote(value)
        val script = """
            (function() {
              var el = document.querySelector($safeSelector);
              if (!el) return "NOT_FOUND";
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
            onVerified(ok, cleaned)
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
