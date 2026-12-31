package vn.viettube.browser.vm

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.viettube.browser.VietTubeApp
import vn.viettube.browser.data.Bookmark
import vn.viettube.browser.data.HistoryEntry
import vn.viettube.browser.diag.Diagnostics
import vn.viettube.browser.engine.BrowserEngine
import vn.viettube.browser.engine.YouTubeJs
import vn.viettube.browser.media.PlaybackService
import java.net.URLEncoder

data class BrowserState(
    val url: String = YouTubeJs.HOME_URL,
    val title: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val accessibilityMode: Boolean = false,
    val toolbarVisible: Boolean = true,
    val privateMode: Boolean = false,
    val contentFilter: Boolean = true,
    val themeMode: String = "dark",
    val showSettings: Boolean = false,
    val showSleepTimer: Boolean = false,
    val showSearchDialog: Boolean = false,
    val showBookmarks: Boolean = false,
    val showDiag: Boolean = false,
    val diagText: String = "",
    val diagEnabled: Boolean = false,
    val recoveryMessage: String? = null,
    val mediaPlaying: Boolean = false,
    val mediaTitle: String = "",
    val error: String? = null,
    val sleepRemainingMinutes: Int? = null,
    val isFullscreen: Boolean = false,
    val pipMode: Boolean = false,
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val snackbar: String? = null
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VietTubeApp
    private val store = app.prefs
    private var engine: BrowserEngine? = null
    private var sleepJob: Job? = null
    private var recoveryJob: Job? = null
    private var recoveryAttempts = 0

    private val _state = MutableStateFlow(
        BrowserState(
            url = store.lastUrl.ifBlank { YouTubeJs.HOME_URL },
            desktopMode = store.desktopMode,
            accessibilityMode = store.accessibilityMode,
            toolbarVisible = store.toolbarVisible,
            privateMode = store.privateBrowsing,
            contentFilter = store.contentFilter,
            themeMode = store.themeMode,
            bookmarks = store.bookmarks(),
            history = store.history(),
            diagEnabled = store.diagEnabled
        )
    )
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    var onExitFullscreen: (() -> Unit)? = null
    var onEnterPip: (() -> Unit)? = null
    var onShare: ((String) -> Unit)? = null
    var onShareText: ((String) -> Unit)? = null

    fun attachEngine(e: BrowserEngine) {
        Diagnostics.log("VM", "attachEngine url-host=" + hostOf(_state.value.url))
        engine = e
        e.setDesktopMode(_state.value.desktopMode)
        e.setContentFilter(_state.value.contentFilter)
        PlaybackService.commandHandler = { cmd -> handleMediaCommand(cmd) }
        e.loadUrl(_state.value.url)
    }

    fun detachEngine() {
        engine = null
        PlaybackService.commandHandler = null
    }

    private fun hostOf(url: String): String {
        return try {
            java.net.URI(url).host ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun handleMediaCommand(cmd: String) {
        when (cmd) {
            "play" -> engine?.evaluate(YouTubeJs.PLAY)
            "pause" -> engine?.evaluate(YouTubeJs.PAUSE)
            "next" -> engine?.evaluate(YouTubeJs.NEXT)
            "prev" -> engine?.evaluate(YouTubeJs.PREV)
        }
    }

    fun onPageStarted(url: String) {
        _state.update {
            it.copy(
                url = url,
                isLoading = true,
                error = null,
                canGoBack = engine?.canGoBack() ?: false,
                canGoForward = engine?.canGoForward() ?: false
            )
        }
    }

    fun onPageFinished(url: String) {
        _state.update {
            it.copy(
                url = url,
                isLoading = false,
                progress = 100,
                canGoBack = engine?.canGoBack() ?: false,
                canGoForward = engine?.canGoForward() ?: false
            )
        }
        if (!_state.value.privateMode && url.startsWith("http")) {
            store.lastUrl = url
        }
        recordHistory(url)
    }

    fun onProgress(progress: Int) {
        _state.update { it.copy(progress = progress) }
    }

    fun onTitle(title: String) {
        _state.update { it.copy(title = title) }
    }

    fun onMediaState(playing: Boolean, title: String) {
        if (playing) {
            recoveryAttempts = 0
            recoveryJob?.cancel()
            if (_state.value.recoveryMessage != null) {
                Diagnostics.log("RECOVER", "playback-ok - an thong bao loi")
                _state.update { it.copy(recoveryMessage = null) }
            }
        }
        _state.update { it.copy(mediaPlaying = playing, mediaTitle = title) }
        if (playing) {
            PlaybackService.start(app)
        }
        PlaybackService.update(playing, title.ifBlank { _state.value.title.ifBlank { "VietTube" } })
    }

    fun onError(message: String) {
        _state.update { it.copy(isLoading = false, error = message) }
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val net = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    /** Tin hieu tu JS: 'stall <giay>' (buffering keo dai) hoac 'error' (overlay loi cua YouTube). */
    fun onRecoverySignal(kind: String) {
        if (recoveryJob?.isActive == true) return
        if (recoveryAttempts >= 3) {
            showRecoveryError("Không thể phát video sau 3 lần thử. Hãy kiểm tra kết nối mạng rồi bấm Thử lại.")
            return
        }
        val delayMs = when (recoveryAttempts) {
            0 -> 2000L
            1 -> 5000L
            else -> 10000L
        }
        Diagnostics.log("RECOVER", "signal=" + kind + " attempt=" + (recoveryAttempts + 1) + " delayMs=" + delayMs)
        recoveryJob = viewModelScope.launch {
            delay(delayMs)
            if (_state.value.mediaPlaying) return@launch
            if (!isNetworkAvailable()) {
                Diagnostics.log("RECOVER", "no-network")
                recoveryAttempts = 0
                showRecoveryError("Không có kết nối mạng. Hãy kiểm tra Wi-Fi hoặc dữ liệu di động rồi bấm Thử lại.")
                return@launch
            }
            recoveryAttempts += 1
            if (recoveryAttempts == 1) {
                engine?.evaluate("window.__vtRecover&&window.__vtRecover();")
            } else if (recoveryAttempts == 2) {
                engine?.evaluate("window.__vtRecover&&window.__vtRecover();")
                delay(1500L)
                if (!_state.value.mediaPlaying) engine?.reload()
            } else {
                engine?.reload()
            }
            Diagnostics.log("RECOVER", "attempt-" + recoveryAttempts + "-sent")
        }
    }

    private fun showRecoveryError(message: String) {
        if (_state.value.recoveryMessage == message) return
        _state.update { it.copy(recoveryMessage = message) }
    }

    fun retryRecovery() {
        Diagnostics.log("RECOVER", "user-retry")
        recoveryAttempts = 0
        recoveryJob?.cancel()
        _state.update { it.copy(recoveryMessage = null) }
        engine?.reload()
    }

    fun dismissRecovery() {
        _state.update { it.copy(recoveryMessage = null) }
    }

    fun setDiagEnabled(v: Boolean) {
        store.diagEnabled = v
        Diagnostics.setEnabledState(v)
        Diagnostics.log("DIAG", "enabled=" + v)
        _state.update { it.copy(diagEnabled = v) }
    }

    private fun recordHistory(url: String) {
        if (_state.value.privateMode) return
        if (!url.startsWith("http")) return
        if (url == YouTubeJs.HOME_URL || url == YouTubeJs.HOME_URL + "/") return
        val title = _state.value.title.ifBlank { url }
        val list = (listOf(HistoryEntry(title, url, System.currentTimeMillis())) + _state.value.history)
            .distinctBy { it.url }
            .take(200)
        store.saveHistory(list)
        _state.update { it.copy(history = list) }
    }

    fun loadHome() = navigate(YouTubeJs.HOME_URL)

    fun navigate(url: String) {
        _state.update { it.copy(url = url, error = null) }
        engine?.loadUrl(url)
    }

    fun goBack(): Boolean = engine?.goBack() ?: false

    fun goForward(): Boolean = engine?.goForward() ?: false

    fun reload() {
        engine?.reload()
    }

    fun search(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        navigate("https://m.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"))
    }

    fun setAccessibilityMode(v: Boolean) {
        store.accessibilityMode = v
        _state.update { it.copy(accessibilityMode = v) }
    }

    fun setDesktopMode(v: Boolean) {
        store.desktopMode = v
        engine?.setDesktopMode(v)
        _state.update { it.copy(desktopMode = v) }
    }

    fun setToolbarVisible(v: Boolean) {
        store.toolbarVisible = v
        _state.update { it.copy(toolbarVisible = v) }
    }

    fun setPrivateMode(v: Boolean) {
        store.privateBrowsing = v
        _state.update { it.copy(privateMode = v) }
    }

    fun setContentFilter(v: Boolean) {
        store.contentFilter = v
        engine?.setContentFilter(v)
        _state.update { it.copy(contentFilter = v) }
    }

    fun setThemeMode(v: String) {
        store.themeMode = v
        _state.update { it.copy(themeMode = v) }
    }

    fun showSettings(v: Boolean) {
        _state.update { it.copy(showSettings = v) }
    }

    fun showSleepTimer(v: Boolean) {
        _state.update { it.copy(showSleepTimer = v) }
    }

    fun showSearchDialog(v: Boolean) {
        _state.update { it.copy(showSearchDialog = v) }
    }

    fun showBookmarks(v: Boolean) {
        _state.update { it.copy(showBookmarks = v) }
    }

    fun showDiag(v: Boolean) {
        _state.update {
            if (v) it.copy(showDiag = true, diagText = Diagnostics.dump())
            else it.copy(showDiag = false)
        }
    }

    fun refreshDiag() {
        _state.update { it.copy(diagText = Diagnostics.dump()) }
    }

    fun exportDiag() {
        val text = Diagnostics.exportText()
        try {
            onShareText?.invoke(text)
        } catch (_: Exception) {
        }
        _state.update { it.copy(diagText = Diagnostics.dump(), snackbar = "Đã xuất nhật ký: Android/data/vn.viettube.browser/files/VietTube_Debug_Log.txt") }
    }

    fun clearDiag() {
        Diagnostics.clear()
        _state.update { it.copy(diagText = "", snackbar = "Đã xóa nhật ký lỗi") }
    }

    fun closeDialogs() {
        _state.update {
            it.copy(showSettings = false, showSleepTimer = false, showSearchDialog = false, showBookmarks = false, showDiag = false)
        }
    }

    fun setFullscreen(v: Boolean) {
        _state.update { it.copy(isFullscreen = v) }
    }

    fun setPipMode(v: Boolean) {
        _state.update { it.copy(pipMode = v) }
    }

    fun togglePlayPause() {
        engine?.evaluate(YouTubeJs.PLAY_PAUSE)
    }

    fun mediaNext() {
        engine?.evaluate(YouTubeJs.NEXT)
    }

    fun mediaPrev() {
        engine?.evaluate(YouTubeJs.PREV)
    }

    fun seekBy(seconds: Int) {
        engine?.evaluate(YouTubeJs.seekBy(seconds))
    }

    fun toggleFullscreenJs() {
        engine?.evaluate(YouTubeJs.FULLSCREEN)
    }

    fun requestPip() {
        onEnterPip?.invoke()
    }

    fun exitFullscreen() {
        onExitFullscreen?.invoke()
    }

    fun shareCurrent() {
        onShare?.invoke(_state.value.url)
    }

    fun addBookmark() {
        val s = _state.value
        val b = Bookmark(s.title.ifBlank { s.url }, s.url)
        val list = s.bookmarks.filterNot { it.url == b.url } + b
        store.saveBookmarks(list)
        _state.update { it.copy(bookmarks = list, snackbar = "Đã đánh dấu trang") }
    }

    fun removeBookmark(url: String) {
        val list = _state.value.bookmarks.filterNot { it.url == url }
        store.saveBookmarks(list)
        _state.update { it.copy(bookmarks = list) }
    }

    fun openBookmark(b: Bookmark) {
        closeDialogs()
        navigate(b.url)
    }

    fun clearHistory() {
        store.saveHistory(emptyList())
        _state.update { it.copy(history = emptyList(), snackbar = "Đã xóa lịch sử") }
    }

    fun clearCookies() {
        engine?.clearCookies()
        _state.update { it.copy(snackbar = "Đã xóa cookie") }
    }

    fun clearCache() {
        engine?.clearCache()
        _state.update { it.copy(snackbar = "Đã xóa bộ nhớ đệm") }
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        _state.update { it.copy(showSleepTimer = false, sleepRemainingMinutes = minutes) }
        sleepJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining -= 1
                _state.update { it.copy(sleepRemainingMinutes = if (remaining > 0) remaining else null) }
            }
            engine?.evaluate(YouTubeJs.PAUSE)
            _state.update { it.copy(mediaPlaying = false, snackbar = "Hẹn giờ: đã tạm dừng phát") }
            PlaybackService.update(false, _state.value.title)
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(sleepRemainingMinutes = null, showSleepTimer = false) }
    }
}
