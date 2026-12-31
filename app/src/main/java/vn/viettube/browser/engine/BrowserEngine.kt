package vn.viettube.browser.engine

/** Lớp trừu tượng cho browser engine để có thể thay WebView bằng engine khác (ví dụ GeckoView). */
interface BrowserEngine {
    fun loadUrl(url: String)
    fun reload()
    fun goBack(): Boolean
    fun goForward(): Boolean
    fun canGoBack(): Boolean
    fun canGoForward(): Boolean
    fun evaluate(js: String)
    fun setDesktopMode(enabled: Boolean)
    fun setContentFilter(enabled: Boolean)
    fun clearCookies()
    fun clearCache()
    fun onResume()
    fun onStop()
    fun destroy()
}
