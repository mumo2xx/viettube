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
