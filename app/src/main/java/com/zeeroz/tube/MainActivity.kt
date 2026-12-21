package com.zeeroz.tube

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private lateinit var browser: WebView
    private lateinit var address: EditText
    private lateinit var status: TextView
    private lateinit var pageTitle: TextView
    private var currentTab = "Home"
    private val ink = Color.rgb(17, 17, 17)
    private val panel = Color.rgb(43, 43, 43)
    private val mint = Color.rgb(255, 212, 0)
    private val downloads by lazy { getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ink
        window.navigationBarColor = ink
        buildLayout()
        configureBrowser()
        showHome()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_SEND_MULTIPLE -> intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.joinToString(" ")
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }?.trim().orEmpty()
        val url = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
            .find(shared)?.value?.trimEnd('.', ',', ')', ']', '!', '?')
        if (!url.isNullOrBlank()) {
            address.setText(url)
            val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
            val directFile = listOf(".mp4", ".m4v", ".webm", ".mov", ".mp3", ".m4a", ".aac", ".wav", ".ogg", ".flac", ".pdf", ".zip")
                .any { path.endsWith(it) }
            if (directFile && platformName(url) == null) {
                enqueueDownload(url, browser.settings.userAgentString, "", "")
            } else {
                navigate(url)
                status.text = "Link received. Use an official download option when the source provides one."
            }
            return
        }
        val sharedUri = intent.data ?: runCatching {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }.getOrNull() ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        if (sharedUri != null && intent.action in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE, Intent.ACTION_VIEW)) {
            importSharedFile(sharedUri)
        }
    }

    private fun importSharedFile(uri: Uri) {
        try {
            val resolver = contentResolver
            var displayName = "shared_media_" + System.currentTimeMillis()
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) displayName = cursor.getString(index) ?: displayName
                }
            }
            displayName = displayName.replace(Regex("""[\\\\/:*?"<>|]"""), "_")
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Zeeroz Tube")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val destination = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create a Downloads file")
                resolver.openInputStream(uri)?.use { input ->
                    resolver.openOutputStream(destination)?.use { output -> input.copyTo(output) }
                        ?: throw IllegalStateException("Could not write the shared file")
                } ?: throw IllegalStateException("Could not read the shared file")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(destination, values, null, null)
            } else {
                val folder = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                val target = File(folder, displayName)
                resolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read the shared file")
            }
            status.text = "Shared file saved: " + displayName
            Toast.makeText(this, "Saved to Downloads / Zeeroz Tube", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not save shared file: " + e.message, Toast.LENGTH_LONG).show()
        }
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildLayout() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ink)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            clipToPadding = false
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "▶  ZEEROZ TUBE"
            textSize = 19f
            setTextColor(mint)
            gravity = Gravity.CENTER_VERTICAL
            letterSpacing = 0.04f
            maxLines = 1
        }
        brandRow.addView(brand, LinearLayout.LayoutParams(0, dp(42), 1f))
        brandRow.addView(makeAction("↓", 44) { showDownloads() },
            LinearLayout.LayoutParams(dp(44), dp(40)))
        root.addView(brandRow, LinearLayout.LayoutParams(-1, dp(42)))

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        address = EditText(this).apply {
            hint = "Search or paste a media URL"
            textSize = 14f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(dp(11), 0, dp(8), 0)
            setBackgroundColor(panel)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) {
                    navigate(text.toString())
                    true
                } else false
            }
        }
        addressRow.addView(address, LinearLayout.LayoutParams(0, dp(46), 1f))
        addressRow.addView(makeAction("GO", 52) { navigate(address.text.toString()) },
            LinearLayout.LayoutParams(dp(56), dp(46)))
        root.addView(addressRow, LinearLayout.LayoutParams(-1, dp(46)))

        pageTitle = TextView(this).apply {
            text = "Your media, your way"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        root.addView(pageTitle, LinearLayout.LayoutParams(-1, dp(28)))

        browser = WebView(this).apply {
            setBackgroundColor(ink)
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            isNestedScrollingEnabled = true
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))

        status = TextView(this).apply {
            text = "Ready"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(24)))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        nav.addView(makeAction("HOME", 0) { showHome() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        nav.addView(makeAction("BROWSER", 0) { showBrowser() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        nav.addView(makeAction("FILES", 0) { showDownloads() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        nav.addView(makeAction("BACK", 0) {
            if (browser.canGoBack()) browser.goBack() else showHome()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(nav, LinearLayout.LayoutParams(-1, dp(46)))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(dp(10) + bars.left, dp(4) + bars.top, dp(10) + bars.right, dp(4) + bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    dp(10) + insets.systemWindowInsetLeft,
                    dp(4) + insets.systemWindowInsetTop,
                    dp(10) + insets.systemWindowInsetRight,
                    dp(4) + insets.systemWindowInsetBottom
                )
            }
            insets
        }
        root.requestApplyInsets()
    }

    private fun makeAction(label: String, minWidth: Int, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(if (label == "GO" || label == "↓") ink else Color.WHITE)
            setBackgroundColor(if (label == "GO" || label == "↓") mint else panel)
            gravity = Gravity.CENTER
            includeFontPadding = false
            isSingleLine = true
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setOnClickListener { action() }
        }
    }

    private fun configureBrowser() {
        browser.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }
        browser.addJavascriptInterface(DownloadBridge(), "Zeeroz")
        browser.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                status.text = "Loading…"
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                address.setText(url ?: "")
                pageTitle.text = view?.title ?: "Browsing"
                status.text = "Ready"
            }
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url.isNullOrBlank()) return true
                val uri = Uri.parse(url)
                return if (uri.scheme == "http" || uri.scheme == "https") false else true
            }
        }
        browser.webChromeClient = WebChromeClient()
        browser.setDownloadListener { url, userAgent, disposition, mime, _ ->
            enqueueDownload(url, userAgent, disposition, mime)
        }
    }

    private inner class DownloadBridge {
        @JavascriptInterface
        fun download(url: String) {
            runOnUiThread { enqueueDownload(url, browser.settings.userAgentString, "", "") }
        }
        @JavascriptInterface
        fun play(url: String) {
            runOnUiThread { previewMedia(url) }
        }
        @JavascriptInterface
        fun open(id: Long) {
            runOnUiThread { openDownloadedFile(id) }
        }
        @JavascriptInterface
        fun remove(id: Long) {
            runOnUiThread {
                downloads.remove(id)
                showDownloads()
            }
        }
    }

    private fun isYouTubeUrl(raw: String): Boolean {
        val host = runCatching { Uri.parse(raw.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "youtu.be" || host.endsWith(".youtu.be") ||
            host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
    }

    private fun showUnsupportedYouTube() {
        status.text = "YouTube link detected — direct downloading is not supported"
        Toast.makeText(this, "YouTube links are not direct media files. Use direct media URLs or downloads officially provided by the source.", Toast.LENGTH_LONG).show()
    }

    private fun platformName(raw: String): String? {
        val host = runCatching { Uri.parse(raw.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" || host.endsWith(".youtu.be") -> "YouTube"
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> "TikTok"
            host == "instagram.com" || host.endsWith(".instagram.com") -> "Instagram"
            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" -> "Facebook"
            host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com") -> "X"
            else -> null
        }
    }

    private fun navigate(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        val url = when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.contains(".") && !value.contains(" ") -> "https://$value"
            else -> "https://www.google.com/search?q=" + Uri.encode(value)
        }
        currentTab = "Browser"
        platformName(url)?.let { status.text = "$it opened. Downloads depend on official source options and permissions." }
        browser.loadUrl(url)
    }

    private fun enqueueDownload(url: String, userAgent: String, disposition: String, mime: String) {
        try {
            val platform = platformName(url)
            if (platform != null) {
                status.text = "$platform link detected. Use the platform's own download/share options where available; protected streams are not extracted."
                Toast.makeText(this, "$platform media can only be saved when the source provides an authorized downloadable file.", Toast.LENGTH_LONG).show()
                return
            }
            val uri = Uri.parse(url)
            require(uri.scheme == "https" || uri.scheme == "http") { "Only HTTP/HTTPS links are supported" }
            var filename = URLUtil.guessFileName(url, disposition, mime).replace(Regex("""[\\/:*?"<>|]"""), "_")
            if (filename.isBlank() || filename == "downloadfile") filename = "zeeroz_download"
            val resolvedMime = mime.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(filename.substringAfterLast('.', "").lowercase())
            val request = DownloadManager.Request(uri)
                .setMimeType(resolvedMime ?: "application/octet-stream")
                .setTitle(filename)
                .setDescription("Downloading with Zeeroz Tube")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                request.addRequestHeader("Cookie", it)
            }
            if (userAgent.isNotBlank()) request.addRequestHeader("User-Agent", userAgent)
            downloads.enqueue(request)
            status.text = "Download started: $filename"
            Toast.makeText(this, "Download started. Check the Downloads tab.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun previewMedia(rawUrl: String) {
        val uri = Uri.parse(rawUrl.trim())
        if (uri.scheme != "https" && uri.scheme != "http") {
            Toast.makeText(this, "Enter a valid HTTP/HTTPS media URL", Toast.LENGTH_LONG).show()
            return
        }
        val path = uri.path?.lowercase() ?: ""
        val audio = listOf(".mp3", ".m4a", ".aac", ".wav", ".ogg", ".flac").any { path.endsWith(it) }
        val mediaUrl = escapeHtml(uri.toString())
        val player = if (audio) {
            "<audio controls autoplay style='width:100%'><source src=\"$mediaUrl\"></audio>"
        } else {
            "<video controls autoplay playsinline style='width:100%;max-height:65vh;background:#000'><source src=\"$mediaUrl\"></video>"
        }
        pageTitle.text = "Media player"
        browser.loadDataWithBaseURL("https://zeeroz.com", """
            <html><meta name="viewport" content="width=device-width, initial-scale=1">
            <body style="background:#111111;color:white;font-family:Arial;padding:18px">
            <h2 style="color:#ffd400">Zeeroz Player</h2>
            $player
            <p style="color:#c4c4c4;font-size:12px">Playback depends on the media format and source server.</p>
            </body></html>
        """.trimIndent(), "text/html", "UTF-8", null)
    }

    private fun openDownloadedFile(id: Long) {
        try {
            val uri = downloads.getUriForDownloadedFile(id)
            if (uri == null) {
                Toast.makeText(this, "File is not ready yet", Toast.LENGTH_SHORT).show()
                return
            }
            val storedMime = downloads.getMimeTypeForDownloadedFile(id)
            val extension = runCatching { URLUtil.guessFileName(uri.toString(), null, storedMime).substringAfterLast('.', "").lowercase() }.getOrDefault("")
            val mime = storedMime?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
            if (mime.startsWith("text/html") || mime == "application/xhtml+xml") {
                Toast.makeText(this, "This is a webpage, not a playable media file. Use a direct MP4/MP3 link.", Toast.LENGTH_LONG).show()
                return
            }
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Open with"))
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "No app can open this file. Install a compatible video or music player.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Unable to open this download: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showHome() {
        currentTab = "Home"
        address.setText("")
        pageTitle.text = "Welcome to Zeeroz Tube"
        browser.loadDataWithBaseURL("https://zeeroz.com", homeHtml(), "text/html", "UTF-8", null)
    }

    private fun showBrowser() {
        currentTab = "Browser"
        pageTitle.text = "Built-in browser"
        if (browser.url.isNullOrBlank() || browser.url == "about:blank") {
            browser.loadDataWithBaseURL("https://www.google.com", "<meta name='viewport' content='width=device-width, initial-scale=1'><body style='background:#111111;color:white;font-family:Arial;padding:24px'><h2>Browse the web</h2><p>Search above or paste a website address.</p></body>", "text/html", "UTF-8", null)
        }
    }

    private fun showDownloads() {
        currentTab = "Downloads"
        pageTitle.text = "Download manager"
        val rows = StringBuilder()
        val query = DownloadManager.Query()
        downloads.query(query)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val soFarCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol) ?: "Download"
                val stateCode = cursor.getInt(statusCol)
                val state = when (stateCode) {
                    DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                    DownloadManager.STATUS_FAILED -> "Failed"
                    DownloadManager.STATUS_PAUSED -> "Paused"
                    DownloadManager.STATUS_PENDING -> "Queued"
                    DownloadManager.STATUS_RUNNING -> "Downloading"
                    else -> "Unknown"
                }
                val total = if (totalCol >= 0) cursor.getLong(totalCol) else -1L
                val done = if (soFarCol >= 0) cursor.getLong(soFarCol) else 0L
                val size = if (total > 0) "${done / 1024} / ${total / 1024} KB" else "Size unknown"
                val action = if (stateCode == DownloadManager.STATUS_SUCCESSFUL) {
                    "<button onclick='Zeeroz.open($id)'>OPEN</button>"
                } else if (stateCode == DownloadManager.STATUS_RUNNING || stateCode == DownloadManager.STATUS_PENDING || stateCode == DownloadManager.STATUS_PAUSED) {
                    "<button onclick='Zeeroz.remove($id)'>CANCEL</button>"
                } else {
                    "<button onclick='Zeeroz.remove($id)'>REMOVE</button>"
                }
                rows.append("<div style='background:#2b2b2b;border:1px solid #555555;border-radius:12px;padding:13px;margin:12px 0'><b>${escapeHtml(title)}</b><p style='color:#d1d1d1'>$state · $size</p>$action</div>")
            }
        }
        if (rows.isEmpty()) rows.append("<p>No downloads yet. Use a direct MP4, MP3 or other file link from a source that permits downloading.</p>")
        val html = """
            <html><head><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
            <style>*{box-sizing:border-box}html,body{margin:0;min-height:100%;width:100%;overflow-x:hidden}body{background:#111111;color:#f4f7fb;font-family:Arial,sans-serif;padding:18px 14px 28px;overflow-y:auto}button{min-height:42px;padding:10px 18px;border:0;border-radius:9px;background:#ffd400;color:#111;font-weight:700}p{line-height:1.5;overflow-wrap:anywhere}</style></head><body>
            <h2 style="color:#ffd400">Downloads</h2>$rows
            <p style="color:#bdbdbd;font-size:12px">Files are saved in your device's Downloads folder. Use the Android Files app to open them.</p>
            </body></html>
        """.trimIndent()
        browser.loadDataWithBaseURL("https://zeeroz.com", html, "text/html", "UTF-8", null)
    }

    private fun escapeHtml(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun homeHtml() = """
        <html><head><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
        <style>
          *{box-sizing:border-box}html,body{margin:0;min-height:100%;width:100%;overflow-x:hidden}
          body{background:#111111;color:#f4f7fb;font-family:Arial,sans-serif;padding:18px 14px 28px;overflow-y:auto}
          h1{font-size:clamp(26px,7vw,34px);overflow-wrap:anywhere}p{line-height:1.55;overflow-wrap:anywhere}
          a{max-width:100%;overflow-wrap:anywhere}input,button{font:inherit;max-width:100%}button{min-height:44px;cursor:pointer}
          .platform-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px;margin-top:18px}
          .platform-card{min-width:0;min-height:82px;display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:14px;color:#fff;overflow-wrap:anywhere}
          @media(max-width:340px){.platform-grid{grid-template-columns:1fr}}
        </style></head><body>
        <div style="color:#ffd400;font-size:12px;letter-spacing:3px;font-weight:bold">WELCOME TO</div>
        <h1 style="font-size:32px;margin:8px 0">Zeeroz Tube</h1>
        <p style="color:#c8c8c8;line-height:1.5">Your all-in-one media hub. Browse popular platforms, preview permitted media and manage your downloads in one place.</p>
        <div class="platform-grid">
          <a href="https://www.tiktok.com" class="platform-card"><b style="color:#ffd400">TikTok</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open platform</div></a>
          <a href="https://www.youtube.com" style="display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:15px;color:#fff"><b style="color:#ffd400">YouTube</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open platform</div></a>
          <a href="https://www.instagram.com" style="display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:15px;color:#fff"><b style="color:#ffd400">Instagram</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open platform</div></a>
          <a href="https://www.facebook.com" style="display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:15px;color:#fff"><b style="color:#ffd400">Facebook</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open platform</div></a>
          <a href="https://x.com" style="display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:15px;color:#fff"><b style="color:#ffd400">X</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open platform</div></a>
          <a href="https://commons.wikimedia.org" style="display:block;text-decoration:none;background:#2b2b2b;border:1px solid #555;border-radius:13px;padding:15px;color:#fff"><b style="color:#ffd400">Public media</b><div style="font-size:11px;color:#bbb;margin-top:5px">Open Commons</div></a>
        </div>
        <div style="background:#2b2b2b;border:1px solid #555555;border-radius:16px;padding:16px;margin-top:16px">
        <b style="color:#ffd400">Download permitted media</b>
        <input id="url" type="url" inputmode="url" autocomplete="url" placeholder="Paste a permitted MP4, MP3 or file URL" style="box-sizing:border-box;width:100%;padding:13px;margin-top:12px;border:0;border-radius:9px;background:#3a3a3a;color:white">
        <button onclick="let u=document.getElementById('url').value.trim();if(u)Zeeroz.download(u)" style="margin-top:10px;width:100%;padding:13px;border:0;border-radius:9px;background:#ffd400;color:#111111;font-weight:bold">DOWNLOAD FILE</button>
        <button onclick="let u=document.getElementById('url').value.trim();if(u)Zeeroz.play(u)" style="margin-top:8px;width:100%;padding:13px;border:1px solid #ffd400;border-radius:9px;background:#2b2b2b;color:#ffd400;font-weight:bold">PLAY / PREVIEW MEDIA</button>
        </div>
        <div style="margin-top:20px;background:#2b2b2b;border-radius:16px;padding:16px">
        <b style="color:#ffd400">Explore public media</b>
        <p><a style="color:white" href="https://commons.wikimedia.org">Wikimedia Commons</a></p>
        <p><a style="color:white" href="https://archive.org">Internet Archive</a></p>
        <p><a style="color:white" href="https://www.google.com">Google Search</a></p>
        </div>
        <p style="font-size:12px;color:#a8a8a8;margin-top:22px;line-height:1.5">Platform links open for browsing. Download only media the platform or creator makes available through an authorized download option, or direct files you have permission to save. This app does not extract protected streams or bypass DRM, paywalls, login controls or platform restrictions.</p>
        </body></html>
    """.trimIndent()

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::browser.isInitialized && browser.canGoBack()) browser.goBack() else showHome()
    }

    override fun onDestroy() {
        if (::browser.isInitialized) {
            browser.removeJavascriptInterface("Zeeroz")
            browser.destroy()
        }
        super.onDestroy()
    }
}
