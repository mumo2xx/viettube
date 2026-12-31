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
- [x] Nhãn tiếng Việt, nút 56dp, panel 11 chức năng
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
