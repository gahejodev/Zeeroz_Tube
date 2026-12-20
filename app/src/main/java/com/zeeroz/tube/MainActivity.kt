package com.zeeroz.tube

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 19, 31)
        window.navigationBarColor = Color.rgb(8, 19, 31)
        buildScreen()
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true
        web.settings.mediaPlaybackRequiresUserGesture = true
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                address.setText(url ?: "")
                status.text = "Ready"
            }
        }
        web.webChromeClient = WebChromeClient()
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            startDownload(url, userAgent, contentDisposition, mimeType)
        }
        web.loadDataWithBaseURL(
            "https://zeeroz.com",
            homeHtml(),
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 19, 31))
            setPadding(14, 12, 14, 8)
        }
        val brand = TextView(this).apply {
            text = "▶  ZEEROZ TUBE"
            textSize = 21f
            setTextColor(Color.rgb(22, 214, 176))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 4, 4, 12)
        }
        root.addView(brand, LinearLayout.LayoutParams(-1, 48))
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        address = EditText(this).apply {
            hint = "Search or enter website address"
            textSize = 14f
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(12, 0, 12, 0)
            setBackgroundColor(Color.rgb(26, 42, 58))
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) { navigate(text.toString()); true } else false
            }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, 48, 1f))
        val go = Button(this).apply {
            text = "GO"
            setOnClickListener { navigate(address.text.toString()) }
        }
        bar.addView(go, LinearLayout.LayoutParams(64, 48))
        root.addView(bar)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun action(label: String, fn: () -> Unit) {
            actions.addView(Button(this@MainActivity).apply { text = label; textSize = 11f; setOnClickListener { fn() } },
                LinearLayout.LayoutParams(0, 44, 1f))
        }
        action("HOME") { web.loadDataWithBaseURL("https://zeeroz.com", homeHtml(), "text/html", "UTF-8", null) }
        action("BACK") { if (web.canGoBack()) web.goBack() }
        action("FORWARD") { if (web.canGoForward()) web.goForward() }
        action("REFRESH") { web.reload() }
        root.addView(actions)
        status = TextView(this).apply { text = "Browse the web and download directly available files"; textSize = 11f; setTextColor(Color.LTGRAY); setPadding(4, 5, 4, 5) }
        root.addView(status)
        web = WebView(this).apply { setBackgroundColor(Color.rgb(8, 19, 31)) }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun navigate(input: String) {
        val value = input.trim()
        if (value.isEmpty()) return
        val url = when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.contains(".") && !value.contains(" ") -> "https://$value"
            else -> "https://www.google.com/search?q=" + Uri.encode(value)
        }
        web.loadUrl(url)
    }

    private fun startDownload(url: String, userAgent: String, disposition: String, mime: String) {
        try {
            val uri = Uri.parse(url)
            require(uri.scheme == "https" || uri.scheme == "http") { "Unsupported download link" }
            val request = DownloadManager.Request(uri)
                .setTitle(URLUtil.guessFileName(url, disposition, mime))
                .setDescription("Downloading with Zeeroz Tube")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(url, disposition, mime))
            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) request.addRequestHeader("Cookie", cookie)
            if (userAgent.isNotBlank()) request.addRequestHeader("User-Agent", userAgent)
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(this, "Download started. Check notifications.", Toast.LENGTH_LONG).show()
            status.text = "Download started"
        } catch (e: Exception) {
            Toast.makeText(this, "Unable to download: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun homeHtml() = """
        <html><meta name="viewport" content="width=device-width, initial-scale=1">
        <body style="margin:0;background:#08131f;color:#f4f7fb;font-family:Arial;padding:22px">
        <div style="color:#16d6b0;font-size:13px;letter-spacing:3px;font-weight:bold">WELCOME TO</div>
        <h1 style="font-size:32px;margin:8px 0">Zeeroz Tube</h1>
        <p style="color:#aebdca">Browse the web. Save directly downloadable media and files.</p>
        <div style="background:#142638;border:1px solid #28465a;border-radius:16px;padding:16px;margin-top:24px">
        <b style="color:#16d6b0">Quick access</b><p><a style="color:white" href="https://www.google.com">Google Search</a></p>
        <p><a style="color:white" href="https://www.archive.org">Internet Archive</a></p>
        <p><a style="color:white" href="https://commons.wikimedia.org">Wikimedia Commons</a></p>
        </div><p style="font-size:12px;color:#8193a3;margin-top:24px">Downloads work for direct files that the source website makes available. Zeeroz Tube does not bypass DRM, paywalls, or platform restrictions.</p>
        </body></html>
    """.trimIndent()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
