package vn.viettube.browser.data.library

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import vn.viettube.browser.vm.CurrentVideo

/** Thông tin tham chiếu một video YouTube (không lưu nội dung video). */
@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val durationMs: Long,
    val contentType: String,
    val url: String,
    val updatedAt: Long
)

/** Lịch sử xem — mỗi video một dòng, thời điểm xem gần nhất. */
@Entity(tableName = "watch_history", indices = [Index("watchedAt")])
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val watchedAt: Long
)

/** Tiến trình phát của một video (ghi đè theo videoId, không trùng lặp). */
@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val videoId: String,
    val positionMs: Long,
    val durationMs: Long,
    val percent: Int,
    val updatedAt: Long,
    val completed: Boolean
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val videoId: String,
    val addedAt: Long
)

@Entity(tableName = "watch_later")
data class WatchLaterEntity(
    @PrimaryKey val videoId: String,
    val addedAt: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "playlist_video",
    primaryKeys = ["playlistId", "videoId"],
    indices = [Index("playlistId")]
)
data class PlaylistVideoCrossRef(
    val playlistId: Long,
    val videoId: String,
    val position: Int,
    val addedAt: Long
)

@Entity(tableName = "favorite_channels")
data class FavoriteChannelEntity(
    @PrimaryKey val channelId: String,
    val name: String,
    val url: String,
    val addedAt: Long
)

@Entity(tableName = "timestamp_bookmarks", indices = [Index("videoId")])
data class TimestampBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: String,
    val label: String,
    val note: String,
    val positionMs: Long,
    val createdAt: Long
)

/** POJO hiển thị video trong Thư viện (kết hợp video + tiến trình + lịch sử). */
data class LibraryVideo(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val durationMs: Long,
    val contentType: String,
    val url: String,
    val watchedAt: Long,
    val positionMs: Long,
    val percent: Int,
    val completed: Int,
    val addedAt: Long,
    val updatedAt: Long,
    val position: Int
)

/** POJO hiển thị dấu trang đoạn video kèm tiêu đề video. */
data class BookmarkView(
    val id: Long,
    val videoId: String,
    val label: String,
    val note: String,
    val positionMs: Long,
    val createdAt: Long,
    val videoTitle: String,
    val videoUrl: String,
    val channelName: String
)

fun VideoEntity.toLibraryVideo(): LibraryVideo = LibraryVideo(
    videoId = videoId, title = title, channelName = channelName, channelId = channelId,
    thumbnailUrl = thumbnailUrl, durationMs = durationMs, contentType = contentType, url = url,
    watchedAt = 0L, positionMs = 0L, percent = 0, completed = 0, addedAt = 0L, updatedAt = updatedAt, position = 0
)

fun LibraryVideo.toEntity(now: Long = System.currentTimeMillis()): VideoEntity = VideoEntity(
    videoId = videoId,
    title = title.ifBlank { "Video YouTube" },
    channelName = channelName,
    channelId = channelId,
    thumbnailUrl = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
    durationMs = durationMs,
    contentType = contentType,
    url = url,
    updatedAt = now
)

fun CurrentVideo.toEntity(now: Long = System.currentTimeMillis()): VideoEntity = VideoEntity(
    videoId = videoId,
    title = title.ifBlank { "Video YouTube" },
    channelName = channelName,
    channelId = channelKey,
    thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
    durationMs = durationMs,
    contentType = when {
        isLive -> "live"
        isShort -> "short"
        else -> "video"
    },
    url = url,
    updatedAt = now
)
