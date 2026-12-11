package com.example.automation.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Dedicated on-device marketplace profile window.
 * Credentials are entered manually by the account owner and never copied into app databases.
 */
abstract class MarketplaceProfileActivity : Activity() {
    protected abstract val marketplaceName: String
    protected abstract val marketplaceRoot: String

    private lateinit var browser: WebView
    private lateinit var address: EditText
    private lateinit var status: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P) {
            setContentView(TextView(this).apply {
                text = "Separate $marketplaceName browser profiles require Android 9 or newer."
                setPadding(24, 24, 24, 24)
            })
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.WHITE)
        }
        val heading = TextView(this).apply {
            text = "$marketplaceName — Private AETHER browser profile"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(4, 8, 4, 8)
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, -2))

        address = EditText(this).apply {
            setSingleLine(true)
            setText("https://$marketplaceRoot/")
            hint = "HTTPS marketplace address"
        }
        root.addView(address, LinearLayout.LayoutParams(-1, -2))
        val go = Button(this).apply {
            text = "Open address"
            setOnClickListener { navigate(address.text.toString()) }
        }
        root.addView(go, LinearLayout.LayoutParams(-1, -2))
        val inspect = Button(this).apply {
            text = "Inspect current page (read-only)"
            setOnClickListener {
                status.text = "Inspecting visible page…"
                BrowserAgentController.inspectDom(browser) { snapshot ->
                    val barrier = snapshot.securityBarrierDetected?.let { "\\nSafety barrier: $it" }.orEmpty()
                    status.text = "${snapshot.title}\\n${snapshot.url}\\n${snapshot.textPreview}$barrier"
                }
            }
        }
        root.addView(inspect, LinearLayout.LayoutParams(-1, -2))

        status = TextView(this).apply {
            text = "Sign in manually. Passwords and OTPs are not read or stored by AETHER."
            setTextColor(Color.DKGRAY)
            setPadding(4, 8, 4, 8)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))

        browser = WebView(this)
        browser.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser, true)
        browser.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                val target = request.url.toString()
                val allowed = isMarketplaceAddress(target)
                if (!allowed) status.text = "Blocked external redirect. This profile stays on $marketplaceRoot."
                return !allowed
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrBlank()) {
                    address.setText(url)
                    profilePreferences.edit().putString("last_url", url).apply()
                    status.text = "$marketplaceName page loaded. Login and verification remain manual."
                }
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        val restored = savedInstanceState?.getBundle("marketplace_webview_state")?.let { state ->
            browser.restoreState(state) != null
        } ?: false
        val savedUrl = profilePreferences.getString("last_url", null)
        if (!restored) navigate(savedUrl?.takeIf(::isMarketplaceAddress) ?: "https://$marketplaceRoot/")
    }

    private val profilePreferences by lazy {
        getSharedPreferences("aether_marketplace_${marketplaceRoot}", MODE_PRIVATE)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::browser.isInitialized) {
            val webState = Bundle()
            browser.saveState(webState)
            outState.putBundle("marketplace_webview_state", webState)
            browser.url?.let { profilePreferences.edit().putString("last_url", it).apply() }
        }
        super.onSaveInstanceState(outState)
    }

    private fun isMarketplaceAddress(raw: String): Boolean {
        val uri = runCatching { java.net.URI(raw) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", true) || uri.userInfo != null || uri.port !in listOf(-1, 443)) return false
        val host = uri.host ?: return false
        return host.equals(marketplaceRoot, true) || host.lowercase().endsWith(".$marketplaceRoot")
    }

    private fun navigate(raw: String) {
        if (!::browser.isInitialized) return
        if (!isMarketplaceAddress(raw)) {
            status.text = "Blocked: only HTTPS $marketplaceRoot addresses are allowed."
            return
        }
        address.setText(raw)
        browser.loadUrl(raw)
    }

    override fun onPause() {
        if (::browser.isInitialized) {
            browser.url?.let { profilePreferences.edit().putString("last_url", it).apply() }
            browser.onPause()
            CookieManager.getInstance().flush()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::browser.isInitialized) browser.onResume()
    }

    override fun onDestroy() {
        if (::browser.isInitialized) {
            CookieManager.getInstance().flush()
            (browser.parent as? ViewGroup)?.removeView(browser)
            browser.stopLoading()
            browser.destroy()
        }
        super.onDestroy()
    }
}

class FiverrBrowserActivity : MarketplaceProfileActivity() {
    override val marketplaceName = "Fiverr"
    override val marketplaceRoot = "fiverr.com"
}

class FreelancerBrowserActivity : MarketplaceProfileActivity() {
    override val marketplaceName = "Freelancer"
    override val marketplaceRoot = "freelancer.com"
}

/** Uses the main WebView data directory to retain an existing AETHER Upwork session. */
class UpworkBrowserActivity : MarketplaceProfileActivity() {
    override val marketplaceName = "Upwork"
    override val marketplaceRoot = "upwork.com"
}
