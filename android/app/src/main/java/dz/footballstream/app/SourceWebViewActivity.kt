package dz.footballstream.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

class SourceWebViewActivity : ComponentActivity() {
    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.rgb(8, 17, 27))
        }
        val matchTitle = intent.getStringExtra(EXTRA_MATCH_TITLE).orEmpty()
        val matchMeta = intent.getStringExtra(EXTRA_MATCH_META).orEmpty()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 12, 20, 12)
            setBackgroundColor(android.graphics.Color.rgb(16, 27, 39))
        }
        val back = TextView(this).apply {
            text = "‹   رجوع إلى المباريات"
            textSize = 15f
            setTextColor(android.graphics.Color.rgb(36, 209, 139))
            setPadding(0, 4, 0, 8)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = if (matchTitle.isBlank()) "مشغل البث المباشر" else matchTitle
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
        }
        val subtitle = TextView(this).apply {
            text = if (matchMeta.isBlank()) "البث يعمل داخل تطبيق FootballStream" else matchMeta
            textSize = 12f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 4, 0, 0)
        }
        header.addView(back)
        header.addView(title)
        header.addView(subtitle)
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    return uri.scheme != "https" && uri.scheme != "about"
                }
            }
            val requestedUrl = intent.getStringExtra(EXTRA_SOURCE_URL).orEmpty()
            val safeUrl = if (requestedUrl.startsWith("https://")) requestedUrl else SOURCE_URL
            loadUrl(safeUrl)
        }
        root.addView(header)
        root.addView(webView)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MATCH_TITLE = "dz.footballstream.app.MATCH_TITLE"
        const val EXTRA_MATCH_META = "dz.footballstream.app.MATCH_META"
        const val EXTRA_SOURCE_URL = "dz.footballstream.app.SOURCE_URL"
        private const val SOURCE_URL = "https://livesoccer911.com/"
    }
}
