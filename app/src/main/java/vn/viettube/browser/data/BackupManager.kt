package vn.viettube.browser.data

import org.json.JSONArray
import org.json.JSONObject
import vn.viettube.browser.data.library.FavoriteChannelEntity
import vn.viettube.browser.data.library.FavoriteEntity
import vn.viettube.browser.data.library.PlaybackProgressEntity
import vn.viettube.browser.data.library.PlaylistEntity
import vn.viettube.browser.data.library.PlaylistVideoCrossRef
import vn.viettube.browser.data.library.TimestampBookmarkEntity
import vn.viettube.browser.data.library.VideoEntity
import vn.viettube.browser.data.library.WatchHistoryEntity
import vn.viettube.browser.data.library.WatchLaterEntity

/** Toàn bộ dữ liệu thư viện cục bộ có thể sao lưu (KHÔNG chứa cookie/token/mật khẩu). */
data class BackupData(
    val videos: List<VideoEntity> = emptyList(),
    val history: List<WatchHistoryEntity> = emptyList(),
    val progress: List<PlaybackProgressEntity> = emptyList(),
    val favorites: List<FavoriteEntity> = emptyList(),
    val watchLater: List<WatchLaterEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistVideos: List<PlaylistVideoCrossRef> = emptyList(),
    val channels: List<FavoriteChannelEntity> = emptyList(),
    val bookmarks: List<TimestampBookmarkEntity> = emptyList(),
    val settings: Map<String, String> = emptyMap()
)

data class BackupPreview(
    val videos: Int,
    val history: Int,
    val progress: Int,
    val favorites: Int,
    val watchLater: Int,
    val playlists: Int,
    val playlistVideos: Int,
    val channels: Int,
    val bookmarks: Int,
    val settings: Int
)

object BackupManager {
    const val SCHEMA = 1
    const val APP = "VietTube"

    fun toJson(data: BackupData, exportedAt: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("app", APP)
        root.put("version", "1.3")
        root.put("exportedAt", exportedAt)

        val videos = JSONArray()
        for (v in data.videos) {
            videos.put(JSONObject().apply {
                put("videoId", v.videoId)
                put("title", v.title)
                put("channelName", v.channelName)
                put("channelId", v.channelId)
                put("thumbnailUrl", v.thumbnailUrl)
                put("durationMs", v.durationMs)
                put("contentType", v.contentType)
                put("url", v.url)
                put("updatedAt", v.updatedAt)
            })
        }
        root.put("videos", videos)

        val history = JSONArray()
        for (h in data.history) {
            history.put(JSONObject().apply {
                put("videoId", h.videoId)
                put("watchedAt", h.watchedAt)
            })
        }
        root.put("history", history)

        val progress = JSONArray()
        for (p in data.progress) {
            progress.put(JSONObject().apply {
                put("videoId", p.videoId)
                put("positionMs", p.positionMs)
                put("durationMs", p.durationMs)
                put("percent", p.percent)
                put("updatedAt", p.updatedAt)
                put("completed", p.completed)
            })
        }
        root.put("progress", progress)

        val favorites = JSONArray()
        for (f in data.favorites) {
            favorites.put(JSONObject().apply {
                put("videoId", f.videoId)
                put("addedAt", f.addedAt)
            })
        }
        root.put("favorites", favorites)

        val watchLater = JSONArray()
        for (w in data.watchLater) {
            watchLater.put(JSONObject().apply {
                put("videoId", w.videoId)
                put("addedAt", w.addedAt)
            })
        }
        root.put("watchLater", watchLater)

        val playlists = JSONArray()
        for (p in data.playlists) {
            playlists.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
            })
        }
        root.put("playlists", playlists)

        val playlistVideos = JSONArray()
        for (r in data.playlistVideos) {
            playlistVideos.put(JSONObject().apply {
                put("playlistId", r.playlistId)
                put("videoId", r.videoId)
                put("position", r.position)
                put("addedAt", r.addedAt)
            })
        }
        root.put("playlistVideos", playlistVideos)

        val channels = JSONArray()
        for (c in data.channels) {
            channels.put(JSONObject().apply {
                put("channelId", c.channelId)
                put("name", c.name)
                put("url", c.url)
                put("addedAt", c.addedAt)
            })
        }
        root.put("channels", channels)

        val bookmarks = JSONArray()
        for (b in data.bookmarks) {
            bookmarks.put(JSONObject().apply {
                put("videoId", b.videoId)
                put("label", b.label)
                put("note", b.note)
                put("positionMs", b.positionMs)
                put("createdAt", b.createdAt)
            })
        }
        root.put("bookmarks", bookmarks)

        val settings = JSONObject()
        for ((k, v) in data.settings) settings.put(k, v)
        root.put("settings", settings)

        return root.toString(2)
    }

    /** Trả về null nếu file không hợp lệ / không phải bản sao lưu VietTube. */
    fun fromJson(text: String): BackupData? {
        return try {
            val root = JSONObject(text)
            val schema = root.optInt("schema", -1)
            if (schema < 1 || schema > SCHEMA) return null

            val videos = ArrayList<VideoEntity>()
            root.optJSONArray("videos")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("videoId", "")
                    if (id.isBlank()) continue
                    videos.add(
                        VideoEntity(
                            videoId = id,
                            title = o.optString("title", ""),
                            channelName = o.optString("channelName", ""),
                            channelId = o.optString("channelId", ""),
                            thumbnailUrl = o.optString("thumbnailUrl", ""),
                            durationMs = o.optLong("durationMs", 0L),
                            contentType = o.optString("contentType", "video"),
                            url = o.optString("url", "https://m.youtube.com/watch?v=$id"),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }

            val history = ArrayList<WatchHistoryEntity>()
            root.optJSONArray("history")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("videoId", "")
                    if (id.isNotBlank()) history.add(WatchHistoryEntity(id, o.optLong("watchedAt", 0L)))
                }
            }

            val progress = ArrayList<PlaybackProgressEntity>()
            root.optJSONArray("progress")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("videoId", "")
                    if (id.isNotBlank()) progress.add(
                        PlaybackProgressEntity(
                            videoId = id,
                            positionMs = o.optLong("positionMs", 0L),
                            durationMs = o.optLong("durationMs", 0L),
                            percent = o.optInt("percent", 0),
                            updatedAt = o.optLong("updatedAt", 0L),
                            completed = o.optBoolean("completed", false)
                        )
                    )
                }
            }

            val favorites = ArrayList<FavoriteEntity>()
            root.optJSONArray("favorites")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("videoId", "")
                    if (id.isNotBlank()) favorites.add(FavoriteEntity(id, o.optLong("addedAt", 0L)))
                }
            }

            val watchLater = ArrayList<WatchLaterEntity>()
            root.optJSONArray("watchLater")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("videoId", "")
                    if (id.isNotBlank()) watchLater.add(WatchLaterEntity(id, o.optLong("addedAt", 0L)))
                }
            }

            val playlists = ArrayList<PlaylistEntity>()
            root.optJSONArray("playlists")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isNotBlank()) playlists.add(
                        PlaylistEntity(
                            id = o.optLong("id", 0L),
                            name = name,
                            createdAt = o.optLong("createdAt", 0L),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }

            val playlistVideos = ArrayList<PlaylistVideoCrossRef>()
            root.optJSONArray("playlistVideos")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val vid = o.optString("videoId", "")
                    if (vid.isNotBlank()) playlistVideos.add(
                        PlaylistVideoCrossRef(
                            playlistId = o.optLong("playlistId", 0L),
                            videoId = vid,
                            position = o.optInt("position", i),
                            addedAt = o.optLong("addedAt", 0L)
                        )
                    )
                }
            }

            val channels = ArrayList<FavoriteChannelEntity>()
            root.optJSONArray("channels")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("channelId", "")
                    if (id.isNotBlank()) channels.add(
                        FavoriteChannelEntity(
                            channelId = id,
                            name = o.optString("name", id),
                            url = o.optString("url", ""),
                            addedAt = o.optLong("addedAt", 0L)
                        )
                    )
                }
            }

            val bookmarks = ArrayList<TimestampBookmarkEntity>()
            root.optJSONArray("bookmarks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val vid = o.optString("videoId", "")
                    if (vid.isNotBlank()) bookmarks.add(
                        TimestampBookmarkEntity(
                            id = 0L,
                            videoId = vid,
                            label = o.optString("label", "Đoạn đã đánh dấu"),
                            note = o.optString("note", ""),
                            positionMs = o.optLong("positionMs", 0L),
                            createdAt = o.optLong("createdAt", 0L)
                        )
                    )
                }
            }

            val settings = HashMap<String, String>()
            root.optJSONObject("settings")?.let { o ->
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    settings[k] = o.optString(k, "")
                }
            }

            BackupData(
                videos = videos, history = history, progress = progress, favorites = favorites,
                watchLater = watchLater, playlists = playlists, playlistVideos = playlistVideos,
                channels = channels, bookmarks = bookmarks, settings = settings
            )
        } catch (_: Exception) {
            null
        }
    }

    fun preview(d: BackupData): BackupPreview = BackupPreview(
        videos = d.videos.size,
        history = d.history.size,
        progress = d.progress.size,
        favorites = d.favorites.size,
        watchLater = d.watchLater.size,
        playlists = d.playlists.size,
        playlistVideos = d.playlistVideos.size,
        channels = d.channels.size,
        bookmarks = d.bookmarks.size,
        settings = d.settings.size
    )
}
