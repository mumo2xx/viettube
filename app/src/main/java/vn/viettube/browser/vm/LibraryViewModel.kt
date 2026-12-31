package vn.viettube.browser.vm

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.viettube.browser.VietTubeApp
import vn.viettube.browser.data.BackupData
import vn.viettube.browser.data.BackupManager
import vn.viettube.browser.data.BackupPreview
import vn.viettube.browser.data.LibrarySettings
import vn.viettube.browser.data.library.BookmarkView
import vn.viettube.browser.data.library.FavoriteChannelEntity
import vn.viettube.browser.data.library.LibraryVideo
import vn.viettube.browser.data.library.PlaylistEntity
import vn.viettube.browser.data.library.VideoEntity
import vn.viettube.browser.diag.Diagnostics
import vn.viettube.browser.util.TimeFormat

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VietTubeApp
    private val repo = app.libraryRepo
    private val prefs = app.libraryPrefs

    val settings: StateFlow<LibrarySettings> =
        prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, LibrarySettings())

    val history: StateFlow<List<LibraryVideo>> =
        repo.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val continueWatching: StateFlow<List<LibraryVideo>> =
        repo.continueWatching.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites: StateFlow<List<LibraryVideo>> =
        repo.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val watchLater: StateFlow<List<LibraryVideo>> =
        repo.watchLater.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val completed: StateFlow<List<LibraryVideo>> =
        repo.completed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlists: StateFlow<List<PlaylistEntity>> =
        repo.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteChannels: StateFlow<List<FavoriteChannelEntity>> =
        repo.favoriteChannels.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bookmarks: StateFlow<List<BookmarkView>> =
        repo.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Danh sách phát đang chọn ----
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    val playlistVideos: StateFlow<List<LibraryVideo>> = _selectedPlaylistId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.playlistVideos(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Tìm kiếm / lọc / sắp xếp lịch sử ----
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    private val _filter = MutableStateFlow("all")
    val filter: StateFlow<String> = _filter.asStateFlow()
    private val _sortNewest = MutableStateFlow(true)
    val sortNewest: StateFlow<Boolean> = _sortNewest.asStateFlow()

    val historyView: StateFlow<List<LibraryVideo>> =
        combine(history, _query, _filter, _sortNewest) { list, q, f, newest ->
            applyHistoryView(list, q, f, newest)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Tìm kiếm / sắp xếp yêu thích ----
    private val _favQuery = MutableStateFlow("")
    val favQuery: StateFlow<String> = _favQuery.asStateFlow()
    private val _favSortName = MutableStateFlow(false)
    val favSortName: StateFlow<Boolean> = _favSortName.asStateFlow()

    val favoritesView: StateFlow<List<LibraryVideo>> =
        combine(favorites, _favQuery, _favSortName) { list, q, byName ->
            val query = q.trim().lowercase()
            var out = if (query.isEmpty()) list else list.filter {
                it.title.lowercase().contains(query) || it.channelName.lowercase().contains(query)
            }
            out = if (byName) out.sortedBy { it.title.lowercase() } else out.sortedByDescending { it.addedAt }
            out
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _importPreview = MutableStateFlow<BackupPreview?>(null)
    val importPreview: StateFlow<BackupPreview?> = _importPreview.asStateFlow()
    private var pendingImport: BackupData? = null

    fun clearMessage() {
        _message.value = null
    }

    fun say(msg: String) {
        _message.value = msg
    }

    private fun applyHistoryView(list: List<LibraryVideo>, q: String, f: String, newest: Boolean): List<LibraryVideo> {
        val query = q.trim().lowercase()
        var out = list
        if (query.isNotEmpty()) {
            out = out.filter {
                it.title.lowercase().contains(query) || it.channelName.lowercase().contains(query)
            }
        }
        out = when (f) {
            "inprogress" -> out.filter { it.positionMs >= 15000 && it.completed == 0 && it.percent < 95 }
            "completed" -> out.filter { it.completed != 0 }
            "long" -> out.filter { it.durationMs >= 20 * 60 * 1000L }
            "shorts" -> out.filter { it.contentType == "short" }
            else -> out
        }
        return if (newest) out.sortedByDescending { it.watchedAt } else out.sortedBy { it.watchedAt }
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun setFilter(f: String) {
        _filter.value = f
    }

    fun setSortNewest(v: Boolean) {
        _sortNewest.value = v
    }

    fun setFavQuery(q: String) {
        _favQuery.value = q
    }

    fun setFavSortName(v: Boolean) {
        _favSortName.value = v
    }

    // ---- Thao tác dữ liệu ----

    fun clearProgress(videoId: String) {
        viewModelScope.launch {
            try {
                repo.clearProgress(videoId)
            } catch (_: Exception) {
            }
        }
    }

    fun removeHistory(videoId: String) {
        viewModelScope.launch {
            try {
                repo.removeHistory(videoId)
            } catch (_: Exception) {
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                repo.clearHistory()
                _message.value = "Đã xóa toàn bộ lịch sử xem"
            } catch (_: Exception) {
                _message.value = "Không xóa được lịch sử"
            }
        }
    }

    fun clearHistoryBucket(bucket: Int) {
        val range = TimeFormat.bucketRange(bucket, System.currentTimeMillis())
        viewModelScope.launch {
            try {
                repo.clearHistoryRange(range[0], range[1])
                _message.value = "Đã xóa lịch sử: " + TimeFormat.bucketLabel(bucket)
            } catch (_: Exception) {
            }
        }
    }

    fun removeFavorite(videoId: String) {
        viewModelScope.launch {
            try {
                repo.removeFavorite(videoId)
                _message.value = "Đã xóa khỏi yêu thích"
            } catch (_: Exception) {
            }
        }
    }

    fun removeWatchLater(videoId: String) {
        viewModelScope.launch {
            try {
                repo.removeWatchLater(videoId)
                _message.value = "Đã xóa khỏi xem sau"
            } catch (_: Exception) {
            }
        }
    }

    // ---- Danh sách phát ----

    fun selectPlaylist(id: Long?) {
        _selectedPlaylistId.value = id
    }

    fun createPlaylist(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch {
            try {
                val id = repo.createPlaylist(n)
                _selectedPlaylistId.value = id
                _message.value = "Đã tạo danh sách phát " + n
            } catch (_: Exception) {
                _message.value = "Không tạo được danh sách phát"
            }
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch {
            try {
                repo.renamePlaylist(id, n)
                _message.value = "Đã đổi tên danh sách phát"
            } catch (_: Exception) {
            }
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            try {
                repo.deletePlaylist(id)
                if (_selectedPlaylistId.value == id) _selectedPlaylistId.value = null
                _message.value = "Đã xóa danh sách phát"
            } catch (_: Exception) {
            }
        }
    }

    fun addToPlaylist(video: VideoEntity, playlistId: Long) {
        viewModelScope.launch {
            try {
                val added = repo.addToPlaylist(playlistId, video)
                _message.value = if (added) "Đã thêm vào danh sách phát" else "Video đã có trong danh sách phát"
            } catch (_: Exception) {
                _message.value = "Không thêm được vào danh sách phát"
            }
        }
    }

    fun createPlaylistAndAdd(name: String, video: VideoEntity) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch {
            try {
                val id = repo.createPlaylist(n)
                repo.addToPlaylist(id, video)
                _message.value = "Đã tạo danh sách phát " + n + " và thêm video"
            } catch (_: Exception) {
                _message.value = "Không tạo được danh sách phát"
            }
        }
    }

    fun removeFromPlaylist(playlistId: Long, videoId: String) {
        viewModelScope.launch {
            try {
                repo.removeFromPlaylist(playlistId, videoId)
                _message.value = "Đã xóa video khỏi danh sách phát"
            } catch (_: Exception) {
            }
        }
    }

    fun moveInPlaylist(playlistId: Long, videoId: String, delta: Int) {
        viewModelScope.launch {
            try {
                repo.moveInPlaylist(playlistId, videoId, delta)
            } catch (_: Exception) {
            }
        }
    }

    // ---- Kênh yêu thích ----

    fun removeChannel(channelId: String) {
        viewModelScope.launch {
            try {
                repo.removeChannel(channelId)
                _message.value = "Đã bỏ kênh khỏi yêu thích"
            } catch (_: Exception) {
            }
        }
    }

    // ---- Dấu trang thời điểm ----

    fun addBookmark(video: VideoEntity, label: String, note: String, positionMs: Long) {
        viewModelScope.launch {
            try {
                repo.addBookmark(video, label.ifBlank { "Đoạn " + TimeFormat.clock(positionMs) }, note, positionMs)
            } catch (_: Exception) {
                _message.value = "Không lưu được dấu trang"
            }
        }
    }

    fun renameBookmark(id: Long, label: String) {
        val n = label.trim()
        if (n.isEmpty()) return
        viewModelScope.launch {
            try {
                repo.renameBookmark(id, n)
                _message.value = "Đã đổi tên dấu trang"
            } catch (_: Exception) {
            }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            try {
                repo.deleteBookmark(id)
                _message.value = "Đã xóa dấu trang"
            } catch (_: Exception) {
            }
        }
    }

    // ---- Cài đặt thư viện (DataStore) ----

    fun setResumeMode(v: String) {
        viewModelScope.launch { prefs.setResumeMode(v) }
    }

    fun setRewindSeconds(v: Int) {
        viewModelScope.launch { prefs.setRewindSeconds(v) }
    }

    fun setAutoOpenLast(v: Boolean) {
        viewModelScope.launch { prefs.setAutoOpenLast(v) }
    }

    fun setRememberProgress(v: Boolean) {
        viewModelScope.launch { prefs.setRememberProgress(v) }
    }

    fun setHistoryRetentionDays(v: Int) {
        viewModelScope.launch {
            prefs.setHistoryRetentionDays(v)
            try {
                repo.trimHistory(v)
            } catch (_: Exception) {
            }
        }
    }

    fun setPauseHistory(v: Boolean) {
        viewModelScope.launch { prefs.setPauseHistory(v) }
    }

    fun setAnnounce(v: Boolean) {
        viewModelScope.launch { prefs.setAnnounce(v) }
    }

    // ---- Sao lưu & khôi phục ----

    private fun backupSettingsMap(): Map<String, String> {
        val s = settings.value
        val p = app.prefs
        return mapOf(
            "resumeMode" to s.resumeMode,
            "rewindSeconds" to s.rewindSeconds.toString(),
            "autoOpenLast" to s.autoOpenLast.toString(),
            "rememberProgress" to s.rememberProgress.toString(),
            "historyRetentionDays" to s.historyRetentionDays.toString(),
            "pauseHistory" to s.pauseHistory.toString(),
            "announce" to s.announce.toString(),
            "theme" to p.themeMode,
            "accessibility" to p.accessibilityMode.toString(),
            "desktop" to p.desktopMode.toString(),
            "filter" to p.contentFilter.toString(),
            "toolbar" to p.toolbarVisible.toString()
        )
    }

    fun writeBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val data = repo.snapshot(backupSettingsMap())
                val json = BackupManager.toJson(data)
                val ctx = getApplication<Application>()
                ctx.contentResolver.openOutputStream(uri, "w")?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                Diagnostics.log("BACKUP", "export ok bytes=" + json.toByteArray(Charsets.UTF_8).size)
                _message.value = "Đã xuất bản sao lưu (" + data.videos.size + " video, " + data.history.size + " lịch sử)"
            } catch (e: Exception) {
                Diagnostics.log("BACKUP", "export error " + e.javaClass.simpleName)
                _message.value = "Lỗi xuất bản sao lưu: " + (e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun prepareImport(uri: Uri) {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val data = BackupManager.fromJson(text)
                if (data == null) {
                    _message.value = "File không hợp lệ hoặc không phải bản sao lưu VietTube."
                    return@launch
                }
                pendingImport = data
                _importPreview.value = BackupManager.preview(data)
            } catch (e: Exception) {
                _message.value = "Không đọc được file: " + (e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun cancelImport() {
        pendingImport = null
        _importPreview.value = null
    }

    fun confirmImport() {
        val data = pendingImport ?: return
        pendingImport = null
        _importPreview.value = null
        viewModelScope.launch {
            try {
                repo.restore(data)
                applyBackupSettings(data.settings)
                Diagnostics.log("BACKUP", "import merged videos=" + data.videos.size + " history=" + data.history.size)
                _message.value = "Đã nhập bản sao lưu và hợp nhất dữ liệu."
            } catch (e: Exception) {
                Diagnostics.log("BACKUP", "import error " + e.javaClass.simpleName)
                _message.value = "Lỗi nhập dữ liệu: " + (e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun applyBackupSettings(map: Map<String, String>) {
        if (map.isEmpty()) return
        viewModelScope.launch {
            try {
                prefs.restore(map)
            } catch (_: Exception) {
            }
        }
        val p = app.prefs
        map["theme"]?.let { if (it == "dark" || it == "light") p.themeMode = it }
        map["accessibility"]?.toBooleanStrictOrNull()?.let { p.accessibilityMode = it }
        map["desktop"]?.toBooleanStrictOrNull()?.let { p.desktopMode = it }
        map["filter"]?.toBooleanStrictOrNull()?.let { p.contentFilter = it }
        map["toolbar"]?.toBooleanStrictOrNull()?.let { p.toolbarVisible = it }
    }
}
