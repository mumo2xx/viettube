# PROGRESS.md

## Phiên hiện tại — 2026-12-30
- Đã tạo toàn bộ mã nguồn Phase 1–8 (xem TASKS.md).
- Đã cấu hình CI build APK (JDK 17 + Gradle 8.7 + AGP 8.5.2 + Kotlin 2.0.21 + Compose BOM 2024.10.01).
- Ký APK bằng khóa cố định (secret KEYSTORE_BASE64) để cài đè các bản sau.

## Kết quả kiểm chứng
- Biên dịch/build CI: **PASS** — workflow Build APK thành công (run 52897275653), APK 8,8 MB (đa dex, đã ký).
- Gradle Wrapper (gradlew, gradlew.bat, gradle-wrapper.jar, gradle-wrapper.properties) đã sinh trong CI và commit vào repo.
- Kiểm thử trên thiết bị: UNTESTED — agent không có thiết bị/emulator.

## Việc tiếp theo cho agent kế tiếp
1. Tải APK artifact `viettube-debug-apk`, cài trên máy Android 8+ và chạy bảng TESTING.md.
2. Ghi lại PASS/FAIL/PARTIAL vào TESTING.md, cập nhật PROGRESS.md.
3. Nếu phát nền thất bại trên ROM cụ thể: ghi rõ hãng máy + Android, cân nhắc thêm tuỳ chọn hướng dẫn người dùng tắt tối ưu pin (không tự ý thêm quyền).
4. Cân nhắc lưu vị trí phát (resume position) và danh sách phát.

## FINAL BUILD — 2026-12-31
- Workflow 52898723328: PASS — testDebugUnitTest, lintDebug, assembleDebug, assembleRelease.
- VietTube-Debug.apk 8.824.268 bytes; VietTube-Release.apk 6.559.629 bytes (đều có APK Sig Block, package vn.viettube.browser, versionName 1.0.0, versionCode 1, minSdk 26, targetSdk 34).
- APK đã xuất ra OUTPUT_APK/VietTube-Debug.apk và OUTPUT_APK/VietTube-Release.apk.
- Máy build không có adb / điện thoại → chưa cài và chưa chạy trên thiết bị thật (mọi kiểm thử runtime: UNTESTED).

## HOTFIX v1.1 — 2026-12-31
- Đã sửa BUG 01/02/03 theo mục 2–5 của đề bài; thêm Diagnostics + xuất nhật ký TXT; khôi phục phiên (lastUrl).
- Trạng thái: chờ CI build; mọi kiểm thử trên thiết bị thật (Home 10 lần, khóa màn hình 10 lần, chuyển app 10 lần, 20 lần chuyển video, livestream, nhạc, Bluetooth, TalkBack, mất mạng) = UNTESTED (agent không có thiết bị/adb).

- CI run 52900963920: SUCCESS (testDebugUnitTest, lintDebug, assembleDebug, assembleRelease).
- APK v1.1: OUTPUT_APK/VietTube-v1.1.apk (8.840.715 bytes, debug) và OUTPUT_APK/VietTube-v1.1-release.apk (6.559.633 bytes, release); badging: vn.viettube.browser versionCode 2 versionName 1.1 minSdk 26 targetSdk 34; đã ký (APK Sig Block).
- Không có adb/thiết bị → chưa cài đặt/kiểm thử runtime (UNTESTED).

## v1.2 — 2026-12-31
- Đã sửa BUG 01 (chặn path API player của bộ lọc), thêm recovery backoff, diagnostics công tắc + VietTube_Debug_Log.txt, SCREEN_OFF restart service.
- Kiểm thử thiết bị: UNTESTED (không có adb/điện thoại kết nối).

## v1.3 — 2026-12-31 (Thư viện cá nhân & ghi nhớ tiến trình)
- Sao lưu an toàn trước khi sửa: tag `v1.2-stable`, branch `stable-v1.2`; làm việc trên branch `upgrade/v1.3`.
- Thêm Room (2.6.1 + KSP 2.0.21-1.0.28), DataStore Preferences 1.1.1, Coil 2.6.0; unit test JVM (UtilTest).
- Đã triển khai: LibraryEntities/Dao/Database/Repository, BackupManager, LibraryPrefs, TimeFormat, YtUrl, LibraryViewModel, LibraryScreen (10 mục), hộp thoại ResumeDialog/TimestampDialog/PlaylistPickerDialog, menu v1.3 (Thư viện, yêu thích, xem sau, DS phát, đánh dấu đoạn, yêu thích kênh, chia sẻ kèm thời điểm), JS VT_STATE/VT_AUTH, WebViewEngine/MainActivity cập nhật.
- Kiểm thử trên thiết bị thật: UNTESTED (không có adb/điện thoại kết nối). Chỉ xác nhận qua CI (build + unit test + lint) sau khi push.
- Kết quả build v1.3: CI run 52909195206 — SUCCESS cho commit 8c8e575. APK đã xuất vào OUTPUT_APK: VietTube-v1.3.apk (10.634.176 bytes) và VietTube-v1.3-Release.apk (7.910.664 bytes); cả hai đều đã ký.

## v1.4 — 2026-12-31 (Tài khoản VietTube & Google Sign-In)
- Branch `feature/google-signin`; thêm `AUTH.md`, Credential Manager + Google ID, xác minh ID token
  bằng `GoogleIdTokenVerifier`, Room schema v2 + migration `AUTH_MIGRATION_1_2`, phiên DataStore
  HMAC Android Keystore, AuthRepository/AuthViewModel/AppAccountScreen, menu Thư viện + panel khả
  dụng, build config `GOOGLE_WEB_CLIENT_ID`, unit tests (verifier/repository/HMAC).
- Chưa xác nhận build v1.4 qua CI tại thời điểm ghi mục này; chưa kiểm thử thiết bị thật (không có
  adb/điện thoại). Các kịch bản v1.4 trong TESTING.md: UNTESTED.
