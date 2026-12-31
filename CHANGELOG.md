# CHANGELOG

## 1.0.0 — 2026-12-30
- Tạo dự án VietTube (Kotlin, Compose, Material 3, MVVM).
- WebViewEngine + BrowserEngine, YouTube Web, toàn màn hình, PiP.
- PlaybackService: MediaSession, notification, WakeLock, background playback JS.
- AccessibilityPanel 11 chức năng tiếng Việt.
- Cài đặt, hẹn giờ tắt, đánh dấu, lịch sử, ẩn danh, lọc quảng cáo tùy chọn.
- CI GitHub Actions build APK thành công (8,8 MB).
- Đưa Gradle Wrapper (gradlew, gradlew.bat, gradle/wrapper/*) vào repo.
- Sửa lỗi biên dịch: import ActivityInfo, chữ ký onRequestPermissionsResult, lời gọi SearchDialog.

## Final build — 2026-12-31
- CI build cả debug + release, chạy testDebugUnitTest và lintDebug (đều PASS).
- Xuất APK: OUTPUT_APK/VietTube-Debug.apk (8,8 MB), OUTPUT_APK/VietTube-Release.apk (6,6 MB).

## 1.1 — HOTFIX — 2026-12-31
- BUG 01/02 (tắt màn hình / Home mất phát): thêm keepalive 5s (resumeTimers + __vtEnsure), service không dừng khi Activity bị hủy không phải do thoát app (chỉ stop khi isFinishing), WakeLock gia hạn 6h và ghi log, onTaskRemoved giữ phiên, MediaSession/notification cập nhật không lặp, chống vòng lặp play (giới hạn 1.5s), thêm ACTION_USER_PRESENT, NetworkCallback khôi phục khi có mạng lại.
- BUG 03 (quảng cáo): bật bộ lọc mặc định, thêm domain/đường dẫn quảng cáo (ads.youtube.com, /youtubei/v1/ads, /youtubei/v1/player/ad_break, /api/stats/adbreak…), thêm script tự động tua/nhảy quảng cáo video + ẩn khung quảng cáo CSS.
- Diagnostics: log cục bộ (ACT/POWER/SVC/MEDIA/WEB/NET/FILTER/JS), Cài đặt → "Chẩn đoán lỗi" → Xuất nhật ký lỗi (TXT + chia sẻ) / Xóa nhật ký lỗi; tự lọc bỏ query string, không ghi cookie/token.
- Khôi phục phiên: lưu lastUrl và mở lại khi khởi động.
- versionCode 2, versionName 1.1.

## 1.2 — 2026-12-31
- FIX P0 BUG 01: bỏ chặn request theo đường dẫn API player (nguyên nhân video lỗi sau vài phút); chỉ chặn domain quảng cáo; response chặn có CORS; không chặn main-frame.
- Thêm Smart Playback Recovery: phát hiện stall >12s / overlay lỗi, backoff 2s→5s→10s tối đa 3 lần, lưu/khôi phục vị trí phát (localStorage), banner lỗi tiếng Việt có nút "Thử lại" (liveRegion TalkBack).
- Bắt onReceivedHttpError (mã HTTP youtube/googlevideo), console.error (đã lọc query).
- Chẩn đoán: công tắc "Bật nhật ký chẩn đoán" (mặc định tắt), file xuất VietTube_Debug_Log.txt có header phiên bản app/Android/WebView/RAM.
- SCREEN_OFF: đảm bảo PlaybackService đang chạy khi đang phát.
- versionCode 3, versionName 1.2.

## 1.3 — 2026-12-31 — Thư viện cá nhân, ghi nhớ tiến trình, tiếp tục xem
- THƯ VIỆN (menu → Thư viện): 10 mục — Tiếp tục xem, Lịch sử, Yêu thích, Xem sau, Danh sách phát, Kênh yêu thích, Đoạn đã đánh dấu, Tài khoản, Sao lưu & khôi phục, Cài đặt thư viện.
- Room Database (viettube_library.db, schema 1): VideoEntity, WatchHistoryEntity, PlaybackProgressEntity, FavoriteEntity, WatchLaterEntity, PlaylistEntity, PlaylistVideoCrossRef, FavoriteChannelEntity, TimestampBookmarkEntity + DAO + Repository + transaction (xem DATABASE.md).
- DataStore Preferences: chế độ tiếp tục xem (hỏi / tự động / không), thời gian lùi lại 0/3/5/10 giây, tự động mở video gần nhất, ghi nhớ tiến trình, thời hạn lưu lịch sử (7/30/90/365/không giới hạn), tạm dừng lưu lịch sử, thông báo TalkBack.
- Ghi nhớ tiến trình (JS báo VT_STATE mỗi giây): lưu mỗi 10 giây khi phát + khi pause/chuyển bài/tắt màn hình/chuyển nền/kết thúc/lỗi; không ghi khi quảng cáo; không ghi đè tiến trình hợp lệ bằng 0; ≥95% = hoàn thành; không áp dụng cho livestream/Shorts.
- Tiếp tục xem thông minh: hộp thoại "Bạn đã xem video này đến …" (Tiếp tục xem / Xem lại từ đầu / Hủy / Luôn tự động tiếp tục), lùi 5 giây, chỉ đề xuất khi >15 giây, bỏ qua link có mốc thời gian (t=…), không lặp seek.
- Lịch sử xem: nhóm Hôm nay / Hôm qua / 7 ngày / 30 ngày / Cũ hơn, xóa theo nhóm, tìm theo tên video/kênh, tìm bằng giọng nói (RecognizerIntent), lọc đang xem dở / hoàn thành / video dài / Shorts, sắp xếp mới–cũ, xóa toàn bộ (có xác nhận).
- Yêu thích, Xem sau, Kênh yêu thích, Danh sách phát cá nhân (tạo/đổi tên/xóa, thêm/xóa/đổi thứ tự, phát tất cả/ngẫu nhiên/lặp lại + hàng đợi chuyển bài), dấu trang thời điểm (đặt tên, ghi chú, mở đúng đoạn, chia sẻ link kèm thời điểm).
- Tài khoản: đăng nhập/đăng ký/chuyển đổi/quản lý/đăng xuất bằng trang chính thức Google; nút mở bằng trình duyệt hệ thống; kiểm tra trạng thái đăng nhập; không thu thập mật khẩu, không sao chép cookie/token.
- Sao lưu / khôi phục JSON qua SAF (VietTube_Backup_YYYY-MM-DD.json): xem trước số lượng, hợp nhất, loại trùng lặp; không gồm cookie/token/mật khẩu.
- TalkBack: mô tả đầy đủ cho từng video (tiêu đề, kênh, thời lượng, đã xem, còn lại, %), nút 48dp, thông báo qua announceForAccessibility, tùy chọn thông báo giọng nói.
- versionCode 4, versionName 1.3; giữ nguyên package, khóa ký, dữ liệu cũ (tự nhập lịch sử SharedPreferences v1.2 vào Room khi DB trống).

## 1.4 — 2026-12-31 — Tài khoản VietTube & đăng nhập Google
- **Tài khoản ứng dụng**: menu ⋮ → Tài khoản VietTube (cũng có trong Thư viện → Tài khoản và panel
  khả dụng). Trang Tài khoản được bảo vệ; chưa đăng nhập sẽ chuyển sang màn hình đăng nhập và quay
  lại trang Tài khoản sau khi thành công.
- **Google Sign-In chính thức**: Credential Manager + Google ID (`GetGoogleIdOption`,
  `GoogleIdTokenCredential`), không dùng `GoogleSignIn` API cũ; nonce 256-bit mỗi lần; không có
  client secret và không yêu cầu mật khẩu Google.
- **Xác minh ID token phía client** bằng `GoogleIdTokenVerifier`: chữ ký RS256 (chứng chỉ công
  khai Google), issuer, audience, thời hạn; kiểm tra thêm nonce, `email_verified`, `sub`/`email`.
  Không dùng trường hiển thị của thẻ tài khoản, không lưu ID token/refresh token.
- **Danh tính & hồ sơ**: tạo/cập nhật tài khoản theo `google_sub`; email trùng với `sub` khác bị
  từ chối, không tự liên kết. Lưu tên/email/xác minh/ảnh (URL https)/mốc thời gian trong Room.
- **Phiên cục bộ**: DataStore trong `noBackupFilesDir` chỉ lưu `sub` + `issuedAt`, ký HMAC-SHA256
  bằng khóa không xuất được trong Android Keystore; sửa/xoá dấu hiệu bị coi là chưa đăng nhập;
  hết hạn sau 30 ngày.
- **Đăng xuất**: xoá phiên cục bộ + `CredentialManager.clearCredentialState`; không đăng xuất
  YouTube/WebView, không xoá thư viện hay cookie YouTube.
- **Bảo mật/ổn định**: Mutex tuần tự hoá đăng nhập; giới hạn 5 lần lỗi/60 giây → tạm khoá 30 giây;
  ánh xạ lỗi tiếng Việt (chưa cấu hình, huỷ, không có tài khoản, thiếu Play Services, mạng, token
  không hợp lệ, email chưa xác minh, trùng email, phiên hết hạn, lưu trữ); log không chứa token.
- **Room v2**: thêm bảng `auth_users` + migration 1→2, giữ nguyên dữ liệu thư viện; backup JSON
  không gồm tài khoản/phiên.
- **Cấu hình**: `GOOGLE_WEB_CLIENT_ID` (ưu tiên env → `-P` → local.properties → .env; GitHub
  Actions Repository variable). Thiếu client ID vẫn build được, UI báo chưa cấu hình.
- **Kiểm thử**: JVM tests cho token verifier (RS256 + transport/chứng chỉ giả, audience/issuer/exp/
  chữ ký/nonce/email/claim/network), AuthRepository (tạo/cập nhật/xung đột email/giới hạn/phiên/
  đăng xuất) và HMAC. Kiểm thử thiết bị thật: UNTESTED.
- versionCode 5, versionName 1.4; giữ nguyên package, khóa ký; chi tiết ở `AUTH.md`.
