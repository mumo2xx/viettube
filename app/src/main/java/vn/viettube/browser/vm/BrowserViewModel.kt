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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.viettube.browser.VietTubeApp
import vn.viettube.browser.data.Bookmark
import vn.viettube.browser.data.HistoryEntry
import vn.viettube.browser.data.LibrarySettings
import vn.viettube.browser.data.library.FavoriteChannelEntity
import vn.viettube.browser.data.library.LibraryVideo
import vn.viettube.browser.data.library.toEntity
import vn.viettube.browser.diag.Diagnostics
import vn.viettube.browser.engine.BrowserEngine
import vn.viettube.browser.engine.PlaybackInfo
import vn.viettube.browser.engine.YouTubeJs
import vn.viettube.browser.media.PlaybackService
import vn.viettube.browser.util.TimeFormat
import vn.viettube.browser.util.YtUrl
import java.net.URLEncoder
import kotlin.math.abs

/** Video đang được phát trên trang YouTube (nhận diện từ JS, không phải nội dung tải về). */
data class CurrentVideo(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelKey: String,
    val channelUrl: String,
    val url: String,
    val durationMs: Long,
    val positionMs: Long,
    val playing: Boolean,
    val ended: Boolean,
    val isLive: Boolean,
    val isShort: Boolean
)

/** Hộp thoại hỏi có tiếp tục xem video đang xem dở không. */
data class ResumePrompt(
    val videoId: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val percent: Int
)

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
    val snackbar: String? = null,
    // ---- v1.3 ----
    val showLibrary: Boolean = false,
    val currentVideo: CurrentVideo? = null,
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val resumePrompt: ResumePrompt? = null,
    val signedIn: Boolean? = null,
    val showTimestampDialog: Boolean = false,
    val timestampPositionMs: Long = 0L,
    val showPlaylistPicker: Boolean = false,
    val announcement: String? = null
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VietTubeApp
    private val store = app.prefs
    private val repo = app.libraryRepo
    private val libPrefs = app.libraryPrefs
    private var engine: BrowserEngine? = null
    private var sleepJob: Job? = null
    private var recoveryJob: Job? = null
    private var recoveryAttempts = 0

    @Volatile
    private var libSettings = LibrarySettings()

    // Trạng thái ghi nhớ tiến trình (chỉ trong bộ nhớ)
    private var lastSavedAt = 0L
    private var lastSavedPos = 0L
    private var lastSavedId = ""
    private var resumeCheckedFor = ""
    private var resumePromptedFor = ""
    private var resumeProtectId = ""
    private var resumeProtectPosition = 0L

    // Hàng đợi danh sách phát (phát tuần tự/ngẫu nhiên/lặp)
    private var queue: List<LibraryVideo> = emptyList()
    private var queueIndex = 0
    private var queueLoop = false
    private var queueName = ""
    private var endedHandledFor = ""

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
    var onOpenExternal: ((String) -> Unit)? = null

    init {
        viewModelScope.launch {
            libPrefs.settings.collect { s -> libSettings = s }
        }
        viewModelScope.launch {
            try {
                val days = libPrefs.settings.first().historyRetentionDays
                if (days > 0) repo.trimHistory(days)
            } catch (_: Exception) {
            }
        }
    }

    fun attachEngine(e: BrowserEngine) {
        Diagnostics.log("VM", "attachEngine url-host=" + hostOf(_state.value.url))
        engine = e
        e.setDesktopMode(_state.value.desktopMode)
        e.setContentFilter(_state.value.contentFilter)
        PlaybackService.commandHandler = { cmd -> handleMediaCommand(cmd) }
        viewModelScope.launch {
            var target = _state.value.url
            try {
                val autoLast = libPrefs.settings.first().autoOpenLast
                if (autoLast) {
                    val last = repo.latestProgressUrl() ?: repo.latestHistoryUrl()
                    if (!last.isNullOrBlank()) {
                        target = last
                        Diagnostics.log("LIB", "auto-open-last")
                        _state.update { it.copy(url = target) }
                    }
                }
            } catch (_: Exception) {
            }
            e.loadUrl(target)
        }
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
            "next" -> mediaNext()
            "prev" -> mediaPrev()
        }
    }

    // ------------------------------------------------------------------
    // Thông báo trợ năng / snackbar
    // ------------------------------------------------------------------

    fun notify(msg: String) {
        if (libSettings.announce) _state.update { it.copy(announcement = msg) }
        else _state.update { it.copy(snackbar = msg) }
    }

    fun announce(msg: String) {
        _state.update { it.copy(announcement = msg) }
    }

    fun clearAnnouncement() {
        _state.update { it.copy(announcement = null) }
    }

    // ------------------------------------------------------------------
    // Trang web
    // ------------------------------------------------------------------

    fun onPageStarted(url: String) {
        _state.value.currentVideo?.let { saveProgressNow(it) }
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

    /** Trạng thái media chung (cập nhật thông báo phát + service). */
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

    /**
     * Nhận trạng thái phát từ JS mỗi giây: nhận diện video, ghi lịch sử / tiến trình,
     * hỏi hoặc tự động tiếp tục xem dở.
     */
    fun onPlaybackInfo(info: PlaybackInfo) {
        val playing = info.playing
        onMediaState(playing, info.title.ifBlank { _state.value.title })

        // Đang phát quảng cáo: bỏ qua mọi thao tác ghi tiến trình (không nhầm thời gian quảng cáo với video chính).
        if (info.adShowing) return

        val now = System.currentTimeMillis()
        val cur = _state.value.currentVideo

        if (info.videoId.isBlank()) {
            // Không còn ở trang video
            if (cur != null) {
                saveProgressNow(cur)
                Diagnostics.log("PLAY", "leave video page")
                if (resumeProtectId == cur.videoId) resumeProtectId = ""
                _state.update { it.copy(currentVideo = null, isFavorite = false, isWatchLater = false) }
            }
            return
        }

        if (cur != null && cur.videoId != info.videoId) {
            // Chuyển video: lưu tiến trình của video cũ trước khi đổi trạng thái hiện tại.
            saveProgressNow(cur)
            if (resumeProtectId == cur.videoId) resumeProtectId = ""
        }

        val isNew = cur == null || cur.videoId != info.videoId
        val cv = CurrentVideo(
            videoId = info.videoId,
            title = info.title.ifBlank { if (!isNew) cur?.title ?: "" else "" },
            channelName = info.channelName.ifBlank { if (!isNew) cur?.channelName ?: "" else "" },
            channelKey = info.channelKey.ifBlank { if (!isNew) cur?.channelKey ?: "" else "" },
            channelUrl = info.channelUrl.ifBlank { if (!isNew) cur?.channelUrl ?: "" else "" },
            url = if (info.isShort) "https://m.youtube.com/shorts/" + info.videoId else "https://m.youtube.com/watch?v=" + info.videoId,
            durationMs = info.durationMs,
            positionMs = info.positionMs,
            playing = info.playing,
            ended = info.ended,
            isLive = info.isLive,
            isShort = info.isShort
        )
        _state.update { it.copy(currentVideo = cv) }

        if (isNew) onNewVideo(cv)

        // (A) Khi người dùng đã tua tới gần vị trí cũ thì gỡ bảo vệ tiến trình.
        if (resumeProtectId == cv.videoId && cv.positionMs >= resumeProtectPosition - 5000) {
            resumeProtectId = ""
        }

        // (B) Tự động lưu mỗi 10 giây khi đang phát.
        if (cv.playing && !cv.ended && cv.positionMs > 0 && now - lastSavedAt >= 10_000) {
            saveProgressNow(cv)
        }

        // (C) Lưu khi vừa tạm dừng (pause/khóa màn hình/chuyển app...).
        if (cur != null && cur.videoId == cv.videoId && cur.playing && !cv.playing && !cv.ended) {
            saveProgressNow(cv)
        }

        // (D) Hết video → đánh dấu hoàn thành; tự chuyển bài nếu đang phát danh sách phát.
        if (cv.ended) {
            if (!cv.isLive) saveProgressNow(cv, forceComplete = true)
            if (queue.isNotEmpty() && endedHandledFor != cv.videoId) {
                endedHandledFor = cv.videoId
                advanceQueueAfterEnd(cv.videoId)
            }
        } else if (endedHandledFor == cv.videoId) {
            endedHandledFor = ""
        }

        // (E) Kiểm tra video đang xem dở (chỉ chạy khi trình phát đã tải xong).
        maybeResume(cv)
    }

    private fun onNewVideo(cv: CurrentVideo) {
        Diagnostics.log("PLAY", "new video durSec=" + (cv.durationMs / 1000) + " live=" + cv.isLive + " short=" + cv.isShort)
        resumeCheckedFor = ""
        resumePromptedFor = ""
        endedHandledFor = ""
        lastSavedId = ""
        lastSavedPos = 0L
        // Lịch sử xem
        if (!_state.value.privateMode && !libSettings.pauseHistory) {
            val entity = cv.toEntity()
            viewModelScope.launch {
                try {
                    repo.recordWatched(entity)
                } catch (_: Exception) {
                }
            }
        }
        // Trạng thái yêu thích / xem sau
        val id = cv.videoId
        viewModelScope.launch {
            try {
                val fav = repo.isFavorite(id)
                val wl = repo.isWatchLater(id)
                if (_state.value.currentVideo?.videoId == id) {
                    _state.update { it.copy(isFavorite = fav, isWatchLater = wl) }
                }
            } catch (_: Exception) {
            }
        }
    }

    /** Lưu tiến trình hiện tại (có chống ghi đè bằng giá trị 0 / giá trị cũ khi chưa tua xong). */
    private fun saveProgressNow(cv: CurrentVideo, forceComplete: Boolean = false) {
        if (_state.value.privateMode) return
        if (!libSettings.rememberProgress && !forceComplete) return
        if (cv.videoId.isBlank() || cv.isLive || cv.isShort) return
        if (!forceComplete) {
            if (cv.positionMs < 1000) return
            if (resumeProtectId == cv.videoId && cv.positionMs < resumeProtectPosition - 5000) {
                Diagnostics.log("PROG", "skip-save protected posSec=" + (cv.positionMs / 1000))
                return
            }
            if (lastSavedId == cv.videoId && abs(cv.positionMs - lastSavedPos) < 1500) return
        }
        lastSavedAt = System.currentTimeMillis()
        lastSavedId = cv.videoId
        lastSavedPos = cv.positionMs
        val entity = cv.toEntity()
        val pos = cv.positionMs
        val dur = cv.durationMs
        viewModelScope.launch {
            try {
                repo.saveProgress(entity, pos, dur, forceComplete)
            } catch (e: Exception) {
                Diagnostics.log("PROG", "save-error " + e.javaClass.simpleName)
            }
        }
    }

    private fun maybeResume(cv: CurrentVideo) {
        if (cv.videoId == resumeCheckedFor) return
        if (_state.value.privateMode || !libSettings.rememberProgress) return
        if (cv.isLive || cv.isShort) return
        if (cv.durationMs <= 0) return
        if (cv.ended) return
        if (cv.positionMs > 3000) return
        // Link có mốc thời gian cụ thể (t=...) → tôn trọng mốc đó, không tự tua.
        if (YtUrl.hasTimestampParam(_state.value.url)) {
            resumeCheckedFor = cv.videoId
            Diagnostics.log("RESUME", "skip explicit timestamp link")
            return
        }
        resumeCheckedFor = cv.videoId
        val id = cv.videoId
        val title = cv.title
        viewModelScope.launch {
            val p = try {
                repo.getProgress(id)
            } catch (_: Exception) {
                null
            } ?: return@launch
            if (p.completed || p.positionMs < 15_000 || p.percent >= 95) return@launch
            if (_state.value.currentVideo?.videoId != id) return@launch
            val mode = libSettings.resumeMode
            Diagnostics.log("RESUME", "found posSec=" + (p.positionMs / 1000) + " pct=" + p.percent + " mode=" + mode)
            if (mode == "auto") {
                resumeSeek(id, p.positionMs)
            } else if (mode != "never") {
                if (resumePromptedFor == id) return@launch
                resumePromptedFor = id
                resumeProtectId = id
                resumeProtectPosition = p.positionMs
                _state.update {
                    it.copy(resumePrompt = ResumePrompt(id, title, p.positionMs, p.durationMs, p.percent))
                }
            }
        }
    }

    private fun resumeSeek(videoId: String, positionMs: Long) {
        if (_state.value.currentVideo?.videoId != videoId) return
        val rewind = libSettings.rewindSeconds.coerceAtLeast(0) * 1000L
        val target = (positionMs - rewind).coerceAtLeast(0L)
        resumeProtectId = videoId
        resumeProtectPosition = positionMs
        engine?.evaluate(YouTubeJs.seekTo(target / 1000.0))
        Diagnostics.log("RESUME", "seek targetSec=" + (target / 1000))
        notify("Tiếp tục xem từ " + TimeFormat.spoken(target))
    }

    fun resumeContinue() {
        val p = _state.value.resumePrompt ?: return
        _state.update { it.copy(resumePrompt = null) }
        resumeSeek(p.videoId, p.positionMs)
    }

    fun resumeRestart() {
        val p = _state.value.resumePrompt ?: return
        _state.update { it.copy(resumePrompt = null) }
        if (resumeProtectId == p.videoId) resumeProtectId = ""
        resumeCheckedFor = p.videoId
        viewModelScope.launch {
            try {
                repo.clearProgress(p.videoId)
            } catch (_: Exception) {
            }
        }
        if (_state.value.currentVideo?.videoId == p.videoId) {
            engine?.evaluate(YouTubeJs.seekTo(0.0))
        }
        notify("Xem lại từ đầu")
    }

    fun resumeDismiss() {
        val p = _state.value.resumePrompt ?: return
        _state.update { it.copy(resumePrompt = null) }
        if (resumeProtectId == p.videoId) resumeProtectId = ""
    }

    fun resumeAlwaysAuto() {
        val p = _state.value.resumePrompt ?: return
        _state.update { it.copy(resumePrompt = null) }
        viewModelScope.launch {
            try {
                libPrefs.setResumeMode("auto")
            } catch (_: Exception) {
            }
        }
        resumeSeek(p.videoId, p.positionMs)
    }

    fun onScreenOff() {
        _state.value.currentVideo?.let { saveProgressNow(it) }
    }

    fun onAppBackground() {
        _state.value.currentVideo?.let { saveProgressNow(it) }
    }

    // ------------------------------------------------------------------
    // Lỗi / khôi phục phát
    // ------------------------------------------------------------------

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

    // ------------------------------------------------------------------
    // Điều hướng
    // ------------------------------------------------------------------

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

    fun showLibrary(v: Boolean) {
        _state.update { it.copy(showLibrary = v) }
    }

    fun openFromLibrary(url: String) {
        _state.update { it.copy(showLibrary = false) }
        navigate(url)
    }

    fun openExternal(url: String) {
        onOpenExternal?.invoke(url)
    }

    // ------------------------------------------------------------------
    // Cài đặt
    // ------------------------------------------------------------------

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
        if (v) notify("Đã bật chế độ riêng tư: không lưu lịch sử, tiến trình xem mới")
        else notify("Đã tắt chế độ riêng tư")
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
            it.copy(
                showSettings = false, showSleepTimer = false, showSearchDialog = false,
                showBookmarks = false, showDiag = false, showTimestampDialog = false,
                showPlaylistPicker = false
            )
        }
    }

    fun setFullscreen(v: Boolean) {
        _state.update { it.copy(isFullscreen = v) }
    }

    fun setPipMode(v: Boolean) {
        _state.update { it.copy(pipMode = v) }
    }

    // ------------------------------------------------------------------
    // Điều khiển media
    // ------------------------------------------------------------------

    fun togglePlayPause() {
        engine?.evaluate(YouTubeJs.PLAY_PAUSE)
    }

    fun mediaNext() {
        if (queue.isNotEmpty()) queueStep(1) else engine?.evaluate(YouTubeJs.NEXT)
    }

    fun mediaPrev() {
        if (queue.isNotEmpty()) queueStep(-1) else engine?.evaluate(YouTubeJs.PREV)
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

    fun share(url: String) {
        onShare?.invoke(url)
    }

    fun shareWithTimestamp() {
        val cv = _state.value.currentVideo
        if (cv == null) {
            shareCurrent()
            return
        }
        val sec = (cv.positionMs / 1000).coerceAtLeast(0)
        onShare?.invoke(YtUrl.shareUrlWithTime(cv.videoId, sec))
    }

    // ------------------------------------------------------------------
    // Thư viện: yêu thích, xem sau, kênh, dấu trang, danh sách phát
    // ------------------------------------------------------------------

    fun toggleFavorite() {
        val cv = _state.value.currentVideo
        if (cv == null) {
            notify("Chưa nhận diện được video đang phát")
            return
        }
        val newVal = !_state.value.isFavorite
        viewModelScope.launch {
            try {
                repo.setFavorite(cv.toEntity(), newVal)
                _state.update { it.copy(isFavorite = newVal) }
                notify(if (newVal) "Đã thêm vào yêu thích" else "Đã xóa khỏi yêu thích")
            } catch (_: Exception) {
                notify("Không lưu được vào bộ nhớ")
            }
        }
    }

    fun toggleWatchLater() {
        val cv = _state.value.currentVideo
        if (cv == null) {
            notify("Chưa nhận diện được video đang phát")
            return
        }
        val newVal = !_state.value.isWatchLater
        viewModelScope.launch {
            try {
                repo.setWatchLater(cv.toEntity(), newVal)
                _state.update { it.copy(isWatchLater = newVal) }
                notify(if (newVal) "Đã lưu vào danh sách xem sau" else "Đã xóa khỏi xem sau")
            } catch (_: Exception) {
                notify("Không lưu được vào bộ nhớ")
            }
        }
    }

    fun favoriteCurrentChannel() {
        val cv = _state.value.currentVideo
        if (cv == null || cv.channelKey.isBlank()) {
            notify("Chưa nhận diện được kênh của video này")
            return
        }
        val url = cv.channelUrl.ifBlank {
            if (cv.channelKey.startsWith("UC")) "https://m.youtube.com/channel/" + cv.channelKey
            else "https://m.youtube.com/" + cv.channelKey
        }
        val ch = FavoriteChannelEntity(
            channelId = cv.channelKey,
            name = cv.channelName.ifBlank { cv.channelKey },
            url = url,
            addedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            try {
                repo.addChannel(ch)
                notify("Đã thêm kênh vào yêu thích")
            } catch (_: Exception) {
                notify("Không lưu được kênh")
            }
        }
    }

    fun openTimestampDialog() {
        val cv = _state.value.currentVideo
        if (cv == null || cv.positionMs <= 0) {
            notify("Chưa có video đang phát để đánh dấu")
            return
        }
        _state.update { it.copy(showTimestampDialog = true, timestampPositionMs = cv.positionMs) }
    }

    fun closeTimestampDialog() {
        _state.update { it.copy(showTimestampDialog = false) }
    }

    fun openPlaylistPicker() {
        if (_state.value.currentVideo == null) {
            notify("Chưa nhận diện được video đang phát")
            return
        }
        _state.update { it.copy(showPlaylistPicker = true) }
    }

    fun closePlaylistPicker() {
        _state.update { it.copy(showPlaylistPicker = false) }
    }

    // ---- Hàng đợi danh sách phát ----

    fun playPlaylist(items: List<LibraryVideo>, name: String, shuffle: Boolean, loop: Boolean) {
        if (items.isEmpty()) {
            notify("Danh sách phát trống")
            return
        }
        queue = if (shuffle) items.shuffled() else items
        queueIndex = 0
        queueLoop = loop
        queueName = name
        openFromLibrary(queue[0].url)
        notify("Đang phát danh sách " + name + " (1/" + queue.size + "): " + queue[0].title)
    }

    private fun queueStep(delta: Int) {
        if (queue.isEmpty()) return
        var i = queueIndex + delta
        if (i < 0) i = 0
        if (i >= queue.size) {
            if (queueLoop) {
                i = 0
            } else {
                notify("Đã hết danh sách phát " + queueName)
                return
            }
        }
        queueIndex = i
        val item = queue[i]
        _state.update { it.copy(showLibrary = false) }
        navigate(item.url)
        notify("Đang phát (" + (i + 1) + "/" + queue.size + "): " + item.title)
    }

    private fun advanceQueueAfterEnd(endedId: String) {
        if (queue.isEmpty()) return
        viewModelScope.launch {
            delay(1500)
            if (_state.value.currentVideo?.videoId == endedId) queueStep(1)
        }
    }

    // ------------------------------------------------------------------
    // Tài khoản Google / YouTube (dùng trang chính thức, không lưu mật khẩu)
    // ------------------------------------------------------------------

    fun accountLogin() = openFromLibrary(YouTubeJs.LOGIN_URL)
    fun accountRegister() = openFromLibrary(YouTubeJs.SIGNUP_URL)
    fun accountSwitch() = openFromLibrary(YouTubeJs.ACCOUNT_CHOOSER_URL)
    fun accountManage() = openFromLibrary(YouTubeJs.ACCOUNT_URL)
    fun accountLogout() = openFromLibrary(YouTubeJs.LOGOUT_URL)

    fun checkSignIn() {
        engine?.evaluate(YouTubeJs.CHECK_AUTH)
        notify("Đang kiểm tra trạng thái đăng nhập...")
    }

    fun onAuthState(signedIn: Boolean) {
        Diagnostics.log("AUTH", if (signedIn) "signed-in" else "guest")
        _state.update { it.copy(signedIn = signedIn) }
    }

    // ------------------------------------------------------------------
    // Đánh dấu trang (bookmark trang web cũ) + lịch sử (giữ tương thích v1.2)
    // ------------------------------------------------------------------

    fun addBookmark() {
        val s = _state.value
        val b = Bookmark(s.title.ifBlank { s.url }, s.url)
        val list = s.bookmarks.filterNot { it.url == b.url } + b
        store.saveBookmarks(list)
        _state.update { it.copy(bookmarks = list) }
        notify("Đã đánh dấu trang")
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
        _state.update { it.copy(history = emptyList()) }
        notify("Đã xóa lịch sử")
    }

    fun clearCookies() {
        engine?.clearCookies()
        _state.update { it.copy(signedIn = null) }
        notify("Đã xóa cookie")
    }

    fun clearCache() {
        engine?.clearCache()
        notify("Đã xóa bộ nhớ đệm")
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }

    // ------------------------------------------------------------------
    // Hẹn giờ tắt
    // ------------------------------------------------------------------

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
            _state.update { it.copy(mediaPlaying = false) }
            PlaybackService.update(false, _state.value.title)
            notify("Hẹn giờ: đã tạm dừng phát")
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(sleepRemainingMinutes = null, showSleepTimer = false) }
    }
}
