# DATABASE.md — VietTube Library (Room)

## Tổng quan

Từ v1.3, thư viện cá nhân được lưu bằng **Room Database** (`viettube_library.db`, v1.3 là
version 1; v1.4 nâng lên version 2 để thêm tài khoản ứng dụng) — độc lập với tài khoản
Google/YouTube và không tải xuống nội dung video, chỉ lưu thông tin tham chiếu (video ID,
tiêu đề, kênh, thumbnail URL, thời lượng, vị trí phát…). Tài khoản VietTube (v1.4) dùng chung
database này nhưng ở bảng riêng; xem `AUTH.md`.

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
| `AuthUserEntity` | `auth_users` | `id` (auto) | Tài khoản ứng dụng VietTube (v1.4): `google_sub` (unique), `email`, `email_verified`, `name`, `avatar_url`, `created_at`, `updated_at` |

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
- **Tài khoản** (`AuthDao`): `findBySubject`, `findByEmail`, `insert`, `update`. Danh tính luôn là
  `google_sub`; email chỉ dùng để kiểm tra trùng và không tự liên kết tài khoản.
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
- Index: `auth_users.google_sub` (UNIQUE), `auth_users.email` (không unique; trùng email do tầng
  nghiệp vụ chặn và không tự liên kết).
- Mọi thao tác ghi chạy trong `db.withTransaction { … }` bằng suspend DAO (Room tự chuyển sang
  luồng IO — không ghi DB trên Main Thread).
- Ghi tiến trình được tiết chế: tối đa mỗi 10 giây khi đang phát + khi pause/chuyển bài/tắt màn
  hình/chuyển nền/kết thúc; bỏ qua nếu vị trí thay đổi < 1.5 giây; không ghi khi đang phát quảng cáo.
- Danh sách (`observeHistory`, …) đều là `Flow` để Compose tự cập nhật; dữ liệu lớn vẫn
  chạy trong `LazyColumn` (chỉ compose item đang hiển thị).

## Migration

- Version 1 (v1.3) là schema thư viện đầu tiên. **Version 2 (v1.4)** thêm bảng `auth_users` bằng
  `AUTH_MIGRATION_1_2` (tạo bảng + index), không đụng bảng thư viện. Không dùng
  `fallbackToDestructiveMigration` để không mất dữ liệu khi nâng cấp.
- Khi thêm cột/bảng ở tương lai: tăng `version`, viết `Migration(n, n+1)` và thêm vào
  `Room.databaseBuilder(...).addMigrations(...)` — giữ nguyên dữ liệu người dùng.
- Nâng cấp từ v1.2 không mất dữ liệu: SharedPreferences cũ (`viettube_prefs`: theme, desktop,
  filter, bookmarks, history, lastUrl…) được giữ nguyên; lịch sử cũ được nhập bổ sung vào Room.

## Sao lưu / khôi phục (BackupManager)

- Định dạng JSON, `schema = 1`, gồm: `videos`, `history`, `progress`, `favorites`, `watchLater`,
  `playlists`, `playlistVideos`, `channels`, `bookmarks`, `settings`.
- **Không** đưa vào file: mật khẩu, cookie, token đăng nhập, khóa ký.
- **Không** đưa vào file: bảng `auth_users`, phiên VietTube. Phiên `viettube_auth` nằm trong
  `noBackupFilesDir` + HMAC Keystore nên không vào Auto Backup; hồ sơ `auth_users` có thể được
  Android Auto Backup (nếu người dùng bật) sao lưu cùng dữ liệu Room của thư viện, nhưng không thể
  khôi phục thành đăng nhập vì phiên không được sao lưu. ID token không bao giờ được lưu.
- Khôi phục: **hợp nhất** — video/progress/lịch sử giữ bản mới hơn theo timestamp; yêu thích/xem
  sau/kênh bỏ qua nếu đã có; dấu trang bỏ trùng theo `videoId|positionMs`; playlist ánh xạ theo
  tên (tạo nếu chưa có) rồi thêm video chưa trùng.
