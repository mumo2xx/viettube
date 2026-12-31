# DATABASE.md — VietTube Library (Room)

## Tổng quan

Từ v1.3, thư viện cá nhân được lưu bằng **Room Database** (`viettube_library.db`, version 1) —
hoàn toàn độc lập với tài khoản Google/YouTube và không tải xuống nội dung video, chỉ lưu
thông tin tham chiếu (video ID, tiêu đề, kênh, thumbnail URL, thời lượng, vị trí phát…).

Cài đặt thư viện (hỏi/tự động tiếp tục, thời gian lùi lại, thời gian lưu lịch sử, …) dùng
**DataStore Preferences** (`viettube_library`).

## Các bảng (Entity)

| Entity | Bảng | Khóa chính | Mục đích |
|---|---|---|---|
| `VideoEntity` | `videos` | `videoId` | Thông tin tham chiếu video (title, channel, thumbnail, durationMs, contentType: video/short/live, url, updatedAt) |
| `WatchHistoryEntity` | `watch_history` | `videoId` | Lịch sử xem — mỗi video một dòng, `watchedAt` (index) |
| `PlaybackProgressEntity` | `playback_progress` | `videoId` | Tiến trình phát: `positionMs`, `durationMs`, `percent`, `updatedAt`, `completed` |
| `FavoriteEntity` | `favorites` | `videoId` | Video yêu thích + `addedAt` |
| `WatchLaterEntity` | `watch_later` | `videoId` | Xem sau + `addedAt` |
| `PlaylistEntity` | `playlists` | `id` (auto) | Danh sách phát cá nhân: `name`, `createdAt`, `updatedAt` |
| `PlaylistVideoCrossRef` | `playlist_video` | `(playlistId, videoId)` | Thứ tự video trong danh sách (`position`, index `playlistId`) |
| `FavoriteChannelEntity` | `favorite_channels` | `channelId` | Kênh yêu thích: `name`, `url`, `addedAt` |
| `TimestampBookmarkEntity` | `timestamp_bookmarks` | `id` (auto) | Dấu trang thời điểm: `videoId` (index), `label`, `note`, `positionMs`, `createdAt` |

POJO hiển thị: `LibraryVideo` (join video + tiến trình + lịch sử/playlist) và `BookmarkView`
(join bookmark + video).

## DAO (`LibraryDao`) — các nhóm truy vấn chính

- **Video**: `upsertVideo`, `getVideo`, `allVideos`.
- **Lịch sử**: `upsertHistory`, `deleteHistory(videoId)`, `clearHistory`, `deleteHistoryRange(from, to)`
  (xóa theo ngày/nhóm), `deleteHistoryBefore(cutoff)` (thời hạn lưu), `latestHistoryUrl`.
- **Tiến trình**: `upsertProgress`, `getProgress`, `deleteProgress`, `latestProgressUrl`.
- **Yêu thích / Xem sau**: `upsertFavorite`/`deleteFavorite`/`favoriteCount`, `watchLaterCount`…
- **Playlist**: `insertPlaylist`, `updatePlaylist`, `deletePlaylist`, `getPlaylistByName`,
  `upsertPlaylistRef`/`deletePlaylistRef`/`getPlaylistRefs`/`maxPlaylistPosition`…
- **Kênh**: `upsertChannel`, `deleteChannel`, `channelCount`, `observeChannels`.
- **Dấu trang**: `insertBookmark`, `updateBookmark`, `deleteBookmark`, `bookmarksForVideo`.
- **Flow hiển thị**: `observeHistory`, `observeContinue` (progress ≥ 15s, < 95%, chưa hoàn thành),
  `observeFavorites`, `observeWatchLater`, `observeCompleted`, `observePlaylistVideos(playlistId)`,
  `observeBookmarks`, `observePlaylists`, `observeChannels`.

## Repository (`LibraryRepository`)

- `recordWatched(video)` — upsert video + lịch sử trong transaction.
- `saveProgress(video, pos, dur, forceComplete)` — bỏ qua nếu `pos < 1s` (chống ghi đè 0 khi video
  chưa tải xong) hoặc chưa biết `durationMs`; `percent >= 95` → `completed = true`.
- `setFavorite` / `setWatchLater` (transaction), `clearProgress`, `removeHistory`,
  `clearHistoryRange`, `trimHistory(retentionDays)`.
- Playlist: `createPlaylist`, `renamePlaylist`, `deletePlaylist` (xóa refs + playlist trong
  transaction), `addToPlaylist` (chống trùng theo `(playlistId, videoId)`), `removeFromPlaylist`
  (dồn lại `position`), `moveInPlaylist` (đổi chỗ + chuẩn hóa `position`).
- `snapshot(settings)` / `restore(data)` — sao lưu/khôi phục (xem dưới).
- `importLegacyHistory(...)` — nhập lịch sử SharedPreferences v1.2 vào Room một lần khi DB trống.

## Chỉ mục & hiệu năng

- Index: `watch_history.watchedAt`, `playlist_video.playlistId`, `timestamp_bookmarks.videoId`.
- Mọi thao tác ghi chạy trong `db.withTransaction { … }` bằng suspend DAO (Room tự chuyển sang
  luồng IO — không ghi DB trên Main Thread).
- Ghi tiến trình được tiết chế: tối đa mỗi 10 giây khi đang phát + khi pause/chuyển bài/tắt màn
  hình/chuyển nền/kết thúc; bỏ qua nếu vị trí thay đổi < 1.5 giây; không ghi khi đang phát quảng cáo.
- Danh sách (`observeHistory`, …) đều là `Flow` để Compose tự cập nhật; dữ liệu lớn vẫn
  chạy trong `LazyColumn` (chỉ compose item đang hiển thị).

## Migration

- Database mới ở version 1 (chưa có schema cũ để migration). Không dùng
  `fallbackToDestructiveMigration`.
- Khi thêm cột/bảng ở tương lai: tăng `version`, viết `Migration(n, n+1)` và thêm vào
  `Room.databaseBuilder(...).addMigrations(...)` — giữ nguyên dữ liệu người dùng.
- Nâng cấp từ v1.2 không mất dữ liệu: SharedPreferences cũ (`viettube_prefs`: theme, desktop,
  filter, bookmarks, history, lastUrl…) được giữ nguyên; lịch sử cũ được nhập bổ sung vào Room.

## Sao lưu / khôi phục (BackupManager)

- Định dạng JSON, `schema = 1`, gồm: `videos`, `history`, `progress`, `favorites`, `watchLater`,
  `playlists`, `playlistVideos`, `channels`, `bookmarks`, `settings`.
- **Không** đưa vào file: mật khẩu, cookie, token đăng nhập, khóa ký.
- Khôi phục: **hợp nhất** — video/progress/lịch sử giữ bản mới hơn theo timestamp; yêu thích/xem
  sau/kênh bỏ qua nếu đã có; dấu trang bỏ trùng theo `videoId|positionMs`; playlist ánh xạ theo
  tên (tạo nếu chưa có) rồi thêm video chưa trùng.
