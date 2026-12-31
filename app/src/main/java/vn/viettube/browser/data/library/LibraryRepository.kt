package vn.viettube.browser.data.library

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import vn.viettube.browser.data.BackupData

/**
 * Repository cho thư viện cá nhân (Room). Mọi thao tác ghi đều chạy trong transaction
 * và trên Dispatchers.IO (do Room suspend DAO tự chuyển luồng).
 */
class LibraryRepository(private val db: LibraryDatabase) {

    private val dao = db.libraryDao()

    val history: Flow<List<LibraryVideo>> = dao.observeHistory()
    val continueWatching: Flow<List<LibraryVideo>> = dao.observeContinue()
    val favorites: Flow<List<LibraryVideo>> = dao.observeFavorites()
    val watchLater: Flow<List<LibraryVideo>> = dao.observeWatchLater()
    val completed: Flow<List<LibraryVideo>> = dao.observeCompleted()
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val favoriteChannels: Flow<List<FavoriteChannelEntity>> = dao.observeChannels()
    val bookmarks: Flow<List<BookmarkView>> = dao.observeBookmarks()

    fun playlistVideos(playlistId: Long): Flow<List<LibraryVideo>> = dao.observePlaylistVideos(playlistId)

    // ---------- Ghi nhận lịch sử / tiến trình ----------

    suspend fun recordWatched(video: VideoEntity, watchedAt: Long = System.currentTimeMillis()) {
        if (video.videoId.isBlank()) return
        db.withTransaction {
            dao.upsertVideo(video)
            dao.upsertHistory(WatchHistoryEntity(video.videoId, watchedAt))
        }
    }

    /**
     * Lưu tiến trình phát. Không ghi đè tiến trình hợp lệ bằng 0 khi video chưa tải xong
     * (bỏ qua nếu position < 1s và không phải đánh dấu hoàn thành).
     */
    suspend fun saveProgress(
        video: VideoEntity,
        positionMs: Long,
        durationMs: Long,
        forceComplete: Boolean = false
    ) {
        if (video.videoId.isBlank()) return
        if (positionMs < 1000 && !forceComplete) return
        val existing = dao.getProgress(video.videoId)
        val dur = if (durationMs > 0) durationMs else (existing?.durationMs ?: 0L)
        if (dur <= 0 && !forceComplete) {
            // Chưa biết thời lượng (video chưa tải xong) → chỉ cập nhật thông tin video, không ghi tiến trình.
            dao.upsertVideo(video)
            return
        }
        val clampedPos = if (dur > 0) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        val pct = if (dur > 0) ((clampedPos * 100) / dur).toInt().coerceIn(0, 100) else 0
        val completed = forceComplete || pct >= 95
        val finalPos = if (completed && dur > 0) dur else clampedPos
        val finalPct = if (completed) 100 else pct
        db.withTransaction {
            dao.upsertVideo(video)
            dao.upsertProgress(
                PlaybackProgressEntity(
                    videoId = video.videoId,
                    positionMs = finalPos,
                    durationMs = dur,
                    percent = finalPct,
                    updatedAt = System.currentTimeMillis(),
                    completed = completed
                )
            )
        }
    }

    suspend fun getProgress(videoId: String): PlaybackProgressEntity? = dao.getProgress(videoId)

    suspend fun clearProgress(videoId: String) = dao.deleteProgress(videoId)

    suspend fun latestProgressUrl(): String? = dao.latestProgressUrl()

    suspend fun latestHistoryUrl(): String? = dao.latestHistoryUrl()

    // ---------- Yêu thích / Xem sau ----------

    suspend fun setFavorite(video: VideoEntity, on: Boolean) {
        db.withTransaction {
            if (on) {
                dao.upsertVideo(video)
                dao.upsertFavorite(FavoriteEntity(video.videoId, System.currentTimeMillis()))
            } else {
                dao.deleteFavorite(video.videoId)
            }
        }
    }

    suspend fun isFavorite(videoId: String): Boolean = dao.favoriteCount(videoId) > 0

    suspend fun removeFavorite(videoId: String) = dao.deleteFavorite(videoId)

    suspend fun setWatchLater(video: VideoEntity, on: Boolean) {
        db.withTransaction {
            if (on) {
                dao.upsertVideo(video)
                dao.upsertWatchLater(WatchLaterEntity(video.videoId, System.currentTimeMillis()))
            } else {
                dao.deleteWatchLater(video.videoId)
            }
        }
    }

    suspend fun isWatchLater(videoId: String): Boolean = dao.watchLaterCount(videoId) > 0

    suspend fun removeWatchLater(videoId: String) = dao.deleteWatchLater(videoId)

    // ---------- Lịch sử ----------

    suspend fun removeHistory(videoId: String) = dao.deleteHistory(videoId)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun clearHistoryRange(from: Long, to: Long) = dao.deleteHistoryRange(from, to)

    suspend fun trimHistory(retentionDays: Int) {
        if (retentionDays > 0) {
            dao.deleteHistoryBefore(System.currentTimeMillis() - retentionDays * 86_400_000L)
        }
    }

    // ---------- Kênh yêu thích ----------

    suspend fun addChannel(c: FavoriteChannelEntity) = dao.upsertChannel(c)

    suspend fun removeChannel(channelId: String) = dao.deleteChannel(channelId)

    suspend fun isChannelFavorite(channelId: String): Boolean = dao.channelCount(channelId) > 0

    // ---------- Danh sách phát ----------

    suspend fun createPlaylist(name: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = now, updatedAt = now))
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        val p = dao.getPlaylist(id) ?: return
        dao.updatePlaylist(p.copy(name = name.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun deletePlaylist(id: Long) {
        db.withTransaction {
            dao.deletePlaylistRefs(id)
            dao.deletePlaylist(id)
        }
    }

    /** Trả về false nếu video đã có trong danh sách phát. */
    suspend fun addToPlaylist(playlistId: Long, video: VideoEntity): Boolean {
        if (video.videoId.isBlank()) return false
        return db.withTransaction {
            if (dao.getPlaylistRef(playlistId, video.videoId) != null) {
                false
            } else {
                dao.upsertVideo(video)
                val pos = dao.maxPlaylistPosition(playlistId) + 1
                dao.upsertPlaylistRef(
                    PlaylistVideoCrossRef(playlistId, video.videoId, pos, System.currentTimeMillis())
                )
                dao.getPlaylist(playlistId)?.let { dao.updatePlaylist(it.copy(updatedAt = System.currentTimeMillis())) }
                true
            }
        }
    }

    suspend fun removeFromPlaylist(playlistId: Long, videoId: String) {
        db.withTransaction {
            dao.deletePlaylistRef(playlistId, videoId)
            val refs = dao.getPlaylistRefs(playlistId)
            refs.forEachIndexed { index, ref ->
                if (ref.position != index) dao.upsertPlaylistRef(ref.copy(position = index))
            }
        }
    }

    suspend fun moveInPlaylist(playlistId: Long, videoId: String, delta: Int) {
        db.withTransaction {
            val refs = dao.getPlaylistRefs(playlistId).toMutableList()
            val i = refs.indexOfFirst { it.videoId == videoId }
            val j = i + delta
            if (i < 0 || j < 0 || j >= refs.size) return@withTransaction
            val tmp = refs[i]
            refs[i] = refs[j]
            refs[j] = tmp
            refs.forEachIndexed { index, ref ->
                if (ref.position != index) dao.upsertPlaylistRef(ref.copy(position = index))
            }
        }
    }

    // ---------- Dấu trang thời điểm ----------

    suspend fun addBookmark(video: VideoEntity, label: String, note: String, positionMs: Long): Long {
        return db.withTransaction {
            dao.upsertVideo(video)
            dao.insertBookmark(
                TimestampBookmarkEntity(
                    videoId = video.videoId,
                    label = label,
                    note = note,
                    positionMs = positionMs,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun renameBookmark(id: Long, label: String, note: String? = null) {
        val b = dao.getBookmark(id) ?: return
        dao.updateBookmark(b.copy(label = label, note = note ?: b.note))
    }

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmark(id)

    suspend fun bookmarksForVideo(videoId: String): List<TimestampBookmarkEntity> = dao.bookmarksForVideo(videoId)

    // ---------- Sao lưu / khôi phục ----------

    suspend fun snapshot(settings: Map<String, String>): BackupData {
        return BackupData(
            videos = dao.allVideos(),
            history = dao.allHistory(),
            progress = dao.allProgress(),
            favorites = dao.allFavorites(),
            watchLater = dao.allWatchLater(),
            playlists = dao.allPlaylists(),
            playlistVideos = dao.allPlaylistRefs(),
            channels = dao.allChannels(),
            bookmarks = dao.allBookmarks(),
            settings = settings
        )
    }

    /**
     * Hợp nhất dữ liệu từ bản sao lưu vào DB hiện tại, không xóa dữ liệu cũ,
     * loại bỏ trùng lặp, giữ bản ghi mới hơn khi trùng khóa.
     */
    suspend fun restore(data: BackupData) {
        db.withTransaction {
            for (v in data.videos) {
                val cur = dao.getVideo(v.videoId)
                if (cur == null || v.updatedAt >= cur.updatedAt) dao.upsertVideo(v)
            }
            for (h in data.history) {
                val cur = dao.getHistory(h.videoId)
                if (cur == null || h.watchedAt > cur.watchedAt) dao.upsertHistory(h)
            }
            for (p in data.progress) {
                val cur = dao.getProgress(p.videoId)
                if (cur == null || p.updatedAt > cur.updatedAt) dao.upsertProgress(p)
            }
            for (f in data.favorites) {
                if (dao.favoriteCount(f.videoId) == 0) dao.upsertFavorite(f)
            }
            for (w in data.watchLater) {
                if (dao.watchLaterCount(w.videoId) == 0) dao.upsertWatchLater(w)
            }
            for (c in data.channels) {
                if (dao.channelCount(c.channelId) == 0) dao.upsertChannel(c)
            }
            val existingBookmarks = dao.allBookmarks().map { it.videoId + "|" + it.positionMs }.toMutableSet()
            for (b in data.bookmarks) {
                val key = b.videoId + "|" + b.positionMs
                if (existingBookmarks.add(key)) {
                    dao.insertBookmark(b.copy(id = 0))
                }
            }
            // Danh sách phát: ánh xạ id cũ sang id cục bộ theo tên (tránh trùng id khác nghĩa).
            val idMap = HashMap<Long, Long>()
            for (p in data.playlists) {
                val existing = dao.getPlaylistByName(p.name)
                if (existing != null) {
                    idMap[p.id] = existing.id
                } else {
                    val newId = dao.insertPlaylist(p.copy(id = 0))
                    idMap[p.id] = newId
                }
            }
            for (ref in data.playlistVideos.sortedBy { it.position }) {
                val pid = idMap[ref.playlistId] ?: continue
                if (dao.getPlaylistRef(pid, ref.videoId) == null) {
                    val pos = dao.maxPlaylistPosition(pid) + 1
                    dao.upsertPlaylistRef(ref.copy(playlistId = pid, position = pos))
                }
            }
        }
    }

    // ---------- Migration dữ liệu cũ từ SharedPreferences ----------

    /**
     * Nhập lịch sử cũ (SharedPreferences v1.2) vào DB nếu DB chưa có gì.
     * Trả về số mục đã nhập.
     */
    suspend fun importLegacyHistory(entries: List<Pair<String, String>>, videoIdOf: (String) -> String?): Int {
        if (dao.historyCount() > 0) return 0
        var count = 0
        db.withTransaction {
            for ((title, url) in entries) {
                val id = videoIdOf(url) ?: continue
                val now = System.currentTimeMillis()
                dao.upsertVideo(
                    VideoEntity(
                        videoId = id,
                        title = title.ifBlank { "Video YouTube" },
                        channelName = "",
                        channelId = "",
                        thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                        durationMs = 0L,
                        contentType = if (url.contains("/shorts/")) "short" else "video",
                        url = "https://m.youtube.com/watch?v=$id",
                        updatedAt = now
                    )
                )
                dao.upsertHistory(WatchHistoryEntity(id, now))
                count++
            }
        }
        return count
    }
}
