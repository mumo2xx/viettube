# TASKS.md

## PHASE 1 — Khung project + engine
- [x] Gradle KTS, Kotlin, Compose, Material 3, MVVM
- [x] Interface BrowserEngine + WebViewEngine
- [x] Manifest, theme, icon

## PHASE 2 — YouTube Web + phát video
- [x] Trang chủ m.youtube.com, intent VIEW cho link YouTube
- [x] JS, DOM storage, cookie, mediaPlaybackRequiresUserGesture=false
- [x] Toàn màn hình WebChromeClient, xoay ngang
- [x] Quyền micro cho tìm kiếm giọng nói
- [x] Chế độ máy tính (UA desktop)

## PHASE 3 — Phát nền + lọc nội dung
- [x] PlaybackService (MediaSession + notification + WakeLock)
- [x] Script giữ trang visible + tự phát lại + ACTION_SCREEN_OFF
- [x] Bộ lọc quảng cáo tùy chọn (domain/path), mặc định tắt
- [ ] Kiểm thử thiết bị thật (30 phút khóa màn hình, tai nghe BT, cuộc gọi đến)

## PHASE 4 — Toàn màn hình + PiP
- [x] Custom view fullscreen, immersive, ẩn thanh hệ thống
- [x] PiP qua menu (16:9), ẩn toolbar khi ở PiP
- [x] Back: thoát fullscreen → đóng hộp thoại → lùi trang → thoát app

## PHASE 5 — TalkBack
- [x] Nhãn tiếng Việt, nút 56dp, panel khả dụng (v1.4: 13 chức năng)
- [x] Chủ đề tối OLED, không animation thừa
- [ ] Kiểm thử với TalkBack thật

## PHASE 6 — Cài đặt, đánh dấu, hẹn giờ
- [x] SettingsStore (SharedPreferences)
- [x] Hẹn giờ tắt 8 mốc + tùy chỉnh
- [x] Đánh dấu, lịch sử, chia sẻ, xóa dữ liệu

## PHASE 7 — Tối ưu, sửa lỗi
- [x] Không gọi webView.onPause() (giữ phát nền)
- [x] Xử lý renderer crash (recreate), lỗi mạng (onReceivedError)
- [ ] Đo RAM/pin trên thiết bị yếu

## PHASE 8 — Build & kiểm chứng APK
- [x] Workflow GitHub Actions
- [x] Tạo Gradle Wrapper trong CI
- [ ] Tải APK, cài trên thiết bị, chạy bộ kiểm thử TESTING.md

## PHASE 9 — Tài khoản VietTube + Google Sign-In (v1.4)
- [x] Tài khoản ứng dụng tách biệt với YouTube WebView; không dùng cookie/token YouTube
- [x] Credential Manager + GetGoogleIdOption + nonce (không dùng GoogleSignIn API cũ)
- [x] Xác minh ID token bằng GoogleIdTokenVerifier (chữ ký, issuer, audience, hạn, nonce, email_verified)
- [x] Bảng Room `auth_users` + migration v1 → v2 (không mất dữ liệu thư viện)
- [x] Phiên DataStore noBackup + HMAC-SHA256 khóa Android Keystore; hết hạn 30 ngày; không lưu ID token
- [x] Trang Tài khoản được bảo vệ, chuyển hướng đăng nhập và quay lại đích ban đầu
- [x] Màn hình đăng nhập + trang tài khoản tiếng Việt, nút ≥ 48dp, lỗi liveRegion, đăng xuất
- [x] Giới hạn thử cục bộ, chống email trùng không tự liên kết; không thu hồi token Google
- [x] Cấu hình `GOOGLE_WEB_CLIENT_ID` qua env/-P/local.properties/.env/GitHub variable
- [x] Unit test token verifier thật (transport giả), repository, HMAC
- [ ] Kiểm thử thiết bị thật: đăng nhập/xuất/chuyển tài khoản, SHA-1, offline, TalkBack, migration v1.3→v1.4
