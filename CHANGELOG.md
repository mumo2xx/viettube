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
