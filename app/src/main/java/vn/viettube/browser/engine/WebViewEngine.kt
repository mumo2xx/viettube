package vn.viettube.browser.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import vn.viettube.browser.diag.Diagnostics
import java.io.ByteArrayInputStream
import java.util.Locale

class WebViewEngine(
    private val activity: Activity,
    private val listener: Listener
) : BrowserEngine {

    interface Listener {
        fun onPageStarted(url: String)
        fun onPageFinished(url: String)
        fun onProgress(progress: Int)
        fun onTitle(title: String)
        fun onPlaybackInfo(info: PlaybackInfo)
        fun onAuthState(signedIn: Boolean)
        fun onDiag(message: String)
        fun onRecoverySignal(kind: String)
        fun onError(message: String)
        fun onShowFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
        fun onHideFullscreen()
        fun onRendererGone()
    }

    private val mobileUa = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    private val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    // Chi chan cac domain quang cao rieng (khong chan duong dan API cua player -
    // v1.1 tung chan /youtubei/v1/player/ad_break lam video loi sau vai phut).
    private val blockedHosts = arrayOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "2mdn.net", "googletagservices.com",
        "ads.youtube.com", "ad.youtube.com"
    )
    private val allowedHosts = arrayOf(
        "youtube.com", "youtu.be", "google.com", "googlevideo.com", "ytimg.com",
        "gstatic.com", "googleusercontent.com", "ggpht.com", "googleapis.com"
    )

    private var desktopMode = false
    private var contentFilter = true
    private var pendingPermission: PermissionRequest? = null

    val webView: WebView = WebView(activity)

    init {
        configure()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = mobileUa
            builtInZoomControls = false
            displayZoomControls = false
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                return handleUrl(url)
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (request?.isForMainFrame == true) return super.shouldInterceptRequest(view, request)
                if (contentFilter && isBlocked(url)) {
                    Diagnostics.log("FILTER", "blocked host=" + (request?.url?.host ?: ""))
                    return WebResourceResponse(
                        "text/plain", "utf-8", 200, "OK",
                        mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "no-store"),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                Diagnostics.log("WEB", "start " + (url ?: ""))
                listener.onPageStarted(url ?: "")
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                Diagnostics.log("WEB", "finish " + (url ?: ""))
                listener.onPageFinished(url ?: "")
                injectScripts()
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    Diagnostics.log("WEB", "error main-frame " + (error?.errorCode ?: -1) + " " + (error?.description ?: ""))
                    listener.onError(error?.description?.toString() ?: "Lỗi kết nối")
                }
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                super.onReceivedHttpError(view, request, errorResponse)
                try {
                    val host = request?.url?.host ?: ""
                    val code = errorResponse?.statusCode ?: 0
                    if (request?.isForMainFrame == true || host.contains("googlevideo") || host.endsWith("youtube.com")) {
                        Diagnostics.log("HTTP", code.toString() + " " + host + " " + (request?.url?.path ?: ""))
                    }
                } catch (_: Exception) {
                }
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                Diagnostics.log("WEB", "render-process-gone crashed=" + (detail?.didCrash() ?: false))
                listener.onRendererGone()
                return true
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                listener.onProgress(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                listener.onTitle(title ?: "")
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val msg = consoleMessage?.message() ?: return true
                if (msg.startsWith("VT_STATE ")) {
                    try {
                        val j = JSONObject(msg.substring("VT_STATE ".length))
                        listener.onPlaybackInfo(
                            PlaybackInfo(
                                videoId = j.optString("id", ""),
                                title = j.optString("title", ""),
                                channelName = j.optString("channel", ""),
                                channelKey = j.optString("channelKey", ""),
                                channelUrl = j.optString("channelUrl", ""),
                                durationMs = j.optLong("dur", 0L),
                                positionMs = j.optLong("pos", 0L),
                                playing = j.optBoolean("playing", false),
                                ended = j.optBoolean("ended", false),
                                isLive = j.optBoolean("live", false),
                                isShort = j.optBoolean("short", false),
                                adShowing = j.optBoolean("ad", false)
                            )
                        )
                    } catch (_: Exception) {
                    }
                } else if (msg.startsWith("VT_AUTH ")) {
                    listener.onAuthState(msg.substring("VT_AUTH ".length).trim() == "1")
                } else if (msg.startsWith("VT_DIAG ")) {
                    Diagnostics.log("JS", msg.substring("VT_DIAG ".length))
                    listener.onDiag(msg.substring("VT_DIAG ".length))
                } else if (msg.startsWith("VT_RECOVER ")) {
                    val kind = msg.substring("VT_RECOVER ".length).trim()
                    Diagnostics.log("RECOVER", "js-signal " + kind)
                    listener.onRecoverySignal(kind)
                } else if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Diagnostics.log("JSERR", msg)
                }
                return true
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) listener.onShowFullscreen(view, callback)
            }

            override fun onHideCustomView() {
                listener.onHideFullscreen()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                activity.runOnUiThread {
                    val wantsAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                    if (!wantsAudio) {
                        request.deny()
                        return@runOnUiThread
                    }
                    if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    } else {
                        try {
                            pendingPermission?.deny()
                        } catch (_: Exception) {
                        }
                        pendingPermission = request
                        ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
                    }
                }
            }
        }
    }

    fun onRequestPermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == REQ_MIC && pendingPermission != null) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            try {
                if (granted) pendingPermission?.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                else pendingPermission?.deny()
            } catch (_: Exception) {
            }
            pendingPermission = null
        }
    }

    private fun handleUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.toLowerCase(Locale.ROOT) ?: ""
        if (scheme != "http" && scheme != "https") return true
        val host = uri.host?.toLowerCase(Locale.ROOT) ?: ""
        if (host.isEmpty()) return false
        for (h in allowedHosts) {
            if (host == h || host.endsWith("." + h)) return false
        }
        Diagnostics.log("WEB", "blocked-redirect " + host)
        return true
    }

    private fun isBlocked(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase(Locale.ROOT) ?: ""
        for (h in blockedHosts) {
            if (host == h || host.endsWith("." + h)) return true
        }
        return false
    }

    private fun normalize(url: String): String {
        val u = url.trim()
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        if (u.contains(".")) return "https://" + u
        return "https://m.youtube.com/results?search_query=" + Uri.encode(u)
    }

    fun injectScripts() {
        try {
            webView.evaluateJavascript(YouTubeJs.MAIN_SCRIPT, null)
        } catch (_: Exception) {
        }
    }

    fun keepAlive() {
        try {
            webView.resumeTimers()
            webView.evaluateJavascript("window.__vtEnsure&&window.__vtEnsure();", null)
        } catch (_: Exception) {
        }
    }

    fun forcePlay() {
        try {
            webView.evaluateJavascript("window.__vtForcePlay&&window.__vtForcePlay();", null)
        } catch (_: Exception) {
        }
    }

    override fun loadUrl(url: String) {
        webView.loadUrl(normalize(url))
    }

    override fun reload() {
        webView.reload()
    }

    override fun goBack(): Boolean {
        if (webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return false
    }

    override fun goForward(): Boolean {
        if (webView.canGoForward()) {
            webView.goForward()
            return true
        }
        return false
    }

    override fun canGoBack(): Boolean = webView.canGoBack()

    override fun canGoForward(): Boolean = webView.canGoForward()

    override fun evaluate(js: String) {
        webView.evaluateJavascript(js, null)
    }

    override fun setDesktopMode(enabled: Boolean) {
        desktopMode = enabled
        webView.settings.userAgentString = if (enabled) desktopUa else mobileUa
        if (webView.url != null) webView.reload()
    }

    override fun setContentFilter(enabled: Boolean) {
        contentFilter = enabled
        Diagnostics.log("FILTER", "enabled=" + enabled)
    }

    override fun clearCookies() {
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
    }

    override fun clearCache() {
        try {
            webView.clearCache(true)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        try {
            webView.onResume()
            webView.resumeTimers()
            injectScripts()
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        try {
            webView.resumeTimers()
            webView.evaluateJavascript("window.__vtEnsure&&window.__vtEnsure();", null)
        } catch (_: Exception) {
        }
    }

    override fun destroy() {
        try {
            webView.destroy()
        } catch (_: Exception) {
        }
    }

    companion object {
        const val REQ_MIC = 1002
    }
}
