package vn.viettube.browser.data.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    // ---------- Videos ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Query("SELECT * FROM videos WHERE videoId = :videoId LIMIT 1")
    suspend fun getVideo(videoId: String): VideoEntity?

    @Query("SELECT * FROM videos ORDER BY updatedAt DESC")
    suspend fun allVideos(): List<VideoEntity>

    // ---------- Watch history ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(h: WatchHistoryEntity)

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getHistory(videoId: String): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history")
    suspend fun allHistory(): List<WatchHistoryEntity>

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistory(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()

    @Query("DELETE FROM watch_history WHERE watchedAt >= :from AND watchedAt < :to")
    suspend fun deleteHistoryRange(from: Long, to: Long)

    @Query("DELETE FROM watch_history WHERE watchedAt < :cutoff")
    suspend fun deleteHistoryBefore(cutoff: Long)

    @Query("SELECT v.url AS url FROM watch_history h INNER JOIN videos v ON v.videoId = h.videoId ORDER BY h.watchedAt DESC LIMIT 1")
    suspend fun latestHistoryUrl(): String?

    @Query("SELECT COUNT(*) FROM watch_history")
    suspend fun historyCount(): Int

    // ---------- Playback progress ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(p: PlaybackProgressEntity)

    @Query("SELECT * FROM playback_progress WHERE videoId = :videoId LIMIT 1")
    suspend fun getProgress(videoId: String): PlaybackProgressEntity?

    @Query("DELETE FROM playback_progress WHERE videoId = :videoId")
    suspend fun deleteProgress(videoId: String)

    @Query("SELECT * FROM playback_progress")
    suspend fun allProgress(): List<PlaybackProgressEntity>

    @Query("SELECT v.url AS url FROM playback_progress p INNER JOIN videos v ON v.videoId = p.videoId ORDER BY p.updatedAt DESC LIMIT 1")
    suspend fun latestProgressUrl(): String?

    // ---------- Favorites ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(f: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE videoId = :videoId")
    suspend fun deleteFavorite(videoId: String)

    @Query("SELECT COUNT(*) FROM favorites WHERE videoId = :videoId")
    suspend fun favoriteCount(videoId: String): Int

    @Query("SELECT * FROM favorites")
    suspend fun allFavorites(): List<FavoriteEntity>

    // ---------- Watch later ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchLater(w: WatchLaterEntity)

    @Query("DELETE FROM watch_later WHERE videoId = :videoId")
    suspend fun deleteWatchLater(videoId: String)

    @Query("SELECT COUNT(*) FROM watch_later WHERE videoId = :videoId")
    suspend fun watchLaterCount(videoId: String): Int

    @Query("SELECT * FROM watch_later")
    suspend fun allWatchLater(): List<WatchLaterEntity>

    // ---------- Playlists ----------

    @Insert
    suspend fun insertPlaylist(p: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(p: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylist(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE name = :name LIMIT 1")
    suspend fun getPlaylistByName(name: String): PlaylistEntity?

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    suspend fun allPlaylists(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistRef(ref: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_video WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun deletePlaylistRef(playlistId: Long, videoId: String)

    @Query("DELETE FROM playlist_video WHERE playlistId = :playlistId")
    suspend fun deletePlaylistRefs(playlistId: Long)

    @Query("SELECT * FROM playlist_video WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistRefs(playlistId: Long): List<PlaylistVideoCrossRef>

    @Query("SELECT * FROM playlist_video WHERE playlistId = :playlistId AND videoId = :videoId LIMIT 1")
    suspend fun getPlaylistRef(playlistId: Long, videoId: String): PlaylistVideoCrossRef?

    @Query("SELECT IFNULL(MAX(position), -1) FROM playlist_video WHERE playlistId = :playlistId")
    suspend fun maxPlaylistPosition(playlistId: Long): Int

    @Query("SELECT * FROM playlist_video")
    suspend fun allPlaylistRefs(): List<PlaylistVideoCrossRef>

    @Query("SELECT COUNT(*) FROM playlist_video WHERE playlistId = :playlistId")
    suspend fun playlistRefCount(playlistId: Long): Int

    // ---------- Favorite channels ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(c: FavoriteChannelEntity)

    @Query("DELETE FROM favorite_channels WHERE channelId = :channelId")
    suspend fun deleteChannel(channelId: String)

    @Query("SELECT COUNT(*) FROM favorite_channels WHERE channelId = :channelId")
    suspend fun channelCount(channelId: String): Int

    @Query("SELECT * FROM favorite_channels ORDER BY addedAt DESC")
    fun observeChannels(): Flow<List<FavoriteChannelEntity>>

    @Query("SELECT * FROM favorite_channels ORDER BY addedAt DESC")
    suspend fun allChannels(): List<FavoriteChannelEntity>

    // ---------- Timestamp bookmarks ----------

    @Insert
    suspend fun insertBookmark(b: TimestampBookmarkEntity): Long

    @Update
    suspend fun updateBookmark(b: TimestampBookmarkEntity)

    @Query("DELETE FROM timestamp_bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("SELECT * FROM timestamp_bookmarks WHERE id = :id LIMIT 1")
    suspend fun getBookmark(id: Long): TimestampBookmarkEntity?

    @Query("SELECT * FROM timestamp_bookmarks ORDER BY createdAt DESC")
    suspend fun allBookmarks(): List<TimestampBookmarkEntity>

    @Query("SELECT * FROM timestamp_bookmarks WHERE videoId = :videoId ORDER BY positionMs ASC")
    suspend fun bookmarksForVideo(videoId: String): List<TimestampBookmarkEntity>

    // ---------- Queries hiển thị thư viện ----------

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN IFNULL(p.durationMs, 0) > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, h.watchedAt AS watchedAt, " +
            "IFNULL(p.positionMs, 0) AS positionMs, IFNULL(p.percent, 0) AS percent, " +
            "CASE WHEN IFNULL(p.completed, 0) THEN 1 ELSE 0 END AS completed, " +
            "h.watchedAt AS addedAt, IFNULL(p.updatedAt, 0) AS updatedAt, 0 AS position " +
            "FROM watch_history h INNER JOIN videos v ON v.videoId = h.videoId " +
            "LEFT JOIN playback_progress p ON p.videoId = h.videoId " +
            "ORDER BY h.watchedAt DESC"
    )
    fun observeHistory(): Flow<List<LibraryVideo>>

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN p.durationMs > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, p.updatedAt AS watchedAt, " +
            "p.positionMs AS positionMs, p.percent AS percent, " +
            "CASE WHEN p.completed THEN 1 ELSE 0 END AS completed, " +
            "p.updatedAt AS addedAt, p.updatedAt AS updatedAt, 0 AS position " +
            "FROM playback_progress p INNER JOIN videos v ON v.videoId = p.videoId " +
            "WHERE p.completed = 0 AND p.positionMs >= 15000 AND p.percent < 95 " +
            "ORDER BY p.updatedAt DESC"
    )
    fun observeContinue(): Flow<List<LibraryVideo>>

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN IFNULL(p.durationMs, 0) > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, f.addedAt AS watchedAt, " +
            "IFNULL(p.positionMs, 0) AS positionMs, IFNULL(p.percent, 0) AS percent, " +
            "CASE WHEN IFNULL(p.completed, 0) THEN 1 ELSE 0 END AS completed, " +
            "f.addedAt AS addedAt, IFNULL(p.updatedAt, 0) AS updatedAt, 0 AS position " +
            "FROM favorites f INNER JOIN videos v ON v.videoId = f.videoId " +
            "LEFT JOIN playback_progress p ON p.videoId = f.videoId " +
            "ORDER BY f.addedAt DESC"
    )
    fun observeFavorites(): Flow<List<LibraryVideo>>

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN IFNULL(p.durationMs, 0) > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, w.addedAt AS watchedAt, " +
            "IFNULL(p.positionMs, 0) AS positionMs, IFNULL(p.percent, 0) AS percent, " +
            "CASE WHEN IFNULL(p.completed, 0) THEN 1 ELSE 0 END AS completed, " +
            "w.addedAt AS addedAt, IFNULL(p.updatedAt, 0) AS updatedAt, 0 AS position " +
            "FROM watch_later w INNER JOIN videos v ON v.videoId = w.videoId " +
            "LEFT JOIN playback_progress p ON p.videoId = w.videoId " +
            "ORDER BY w.addedAt DESC"
    )
    fun observeWatchLater(): Flow<List<LibraryVideo>>

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN p.durationMs > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, p.updatedAt AS watchedAt, " +
            "p.positionMs AS positionMs, p.percent AS percent, " +
            "CASE WHEN p.completed THEN 1 ELSE 0 END AS completed, " +
            "p.updatedAt AS addedAt, p.updatedAt AS updatedAt, 0 AS position " +
            "FROM playback_progress p INNER JOIN videos v ON v.videoId = p.videoId " +
            "WHERE p.completed = 1 ORDER BY p.updatedAt DESC"
    )
    fun observeCompleted(): Flow<List<LibraryVideo>>

    @Query(
        "SELECT v.videoId AS videoId, v.title AS title, v.channelName AS channelName, v.channelId AS channelId, " +
            "v.thumbnailUrl AS thumbnailUrl, " +
            "CASE WHEN IFNULL(p.durationMs, 0) > 0 THEN p.durationMs ELSE v.durationMs END AS durationMs, " +
            "v.contentType AS contentType, v.url AS url, pv.addedAt AS watchedAt, " +
            "IFNULL(p.positionMs, 0) AS positionMs, IFNULL(p.percent, 0) AS percent, " +
            "CASE WHEN IFNULL(p.completed, 0) THEN 1 ELSE 0 END AS completed, " +
            "pv.addedAt AS addedAt, IFNULL(p.updatedAt, 0) AS updatedAt, pv.position AS position " +
            "FROM playlist_video pv INNER JOIN videos v ON v.videoId = pv.videoId " +
            "LEFT JOIN playback_progress p ON p.videoId = pv.videoId " +
            "WHERE pv.playlistId = :playlistId ORDER BY pv.position ASC"
    )
    fun observePlaylistVideos(playlistId: Long): Flow<List<LibraryVideo>>

    @Query(
        "SELECT b.id AS id, b.videoId AS videoId, b.label AS label, b.note AS note, b.positionMs AS positionMs, " +
            "b.createdAt AS createdAt, IFNULL(v.title, '') AS videoTitle, IFNULL(v.url, '') AS videoUrl, " +
            "IFNULL(v.channelName, '') AS channelName " +
            "FROM timestamp_bookmarks b LEFT JOIN videos v ON v.videoId = b.videoId " +
            "ORDER BY b.createdAt DESC"
    )
    fun observeBookmarks(): Flow<List<BookmarkView>>
}
