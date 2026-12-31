# TESTING.md — Ma trận kiểm thử

Quy ước: PASS / FAIL / PARTIAL / UNTESTED / UNSUPPORTED.
Hiện tại agent **chưa có thiết bị thật** nên phần lớn là UNTESTED. Chỉ đánh PASS khi đã quan sát thực tế.

| # | Kịch bản | Trạng thái | Ghi chú |
|---|---|---|---|
| 1 | Build APK (CI) | PASS | Workflow 52897275653 thành công; APK 8,8 MB, đã ký, đa dex |
| 2 | Phát video YouTube | UNTESTED | |
| 3 | Phát nhạc (music.youtube.com) | UNTESTED | |
| 4 | Livestream | UNTESTED | |
| 5 | YouTube Shorts | UNTESTED | |
| 6 | Toàn màn hình | UNTESTED | WebChromeClient custom view |
| 7 | Xoay màn hình khi phát | UNTESTED | configChanges giữ nguyên trang |
| 8 | Nút Home → phát tiếp | UNTESTED | |
| 9 | Chuyển sang app khác → phát tiếp | UNTESTED | |
| 10 | Khóa màn hình 30 phút | UNTESTED | WakeLock + FGS |
| 11 | Tai nghe Bluetooth (play/pause/next) | UNTESTED | MediaSession |
| 12 | Tai nghe có dây | UNTESTED | |
| 13 | Cuộc gọi đến | UNTESTED | do hệ thống/Chromium xử lý audio focus |
| 14 | TalkBack bật | UNTESTED | |
| 15 | TalkBack tắt | UNTESTED | |
| 16 | RAM thấp / renderer crash | UNTESTED | onRenderProcessGone → recreate |
| 17 | Mất mạng rồi có mạng lại | UNTESTED | |
| 18 | Tạo lại Activity (process recreation) | UNTESTED | |
| 19 | Tìm kiếm giọng nói (micro) | UNTESTED | phụ thuộc Web Speech API trong WebView |
| 20 | PiP | UNTESTED | |
| 21 | Hẹn giờ tắt | UNTESTED | |
| 22 | Chặn quảng cáo YouTube hoàn toàn | UNSUPPORTED | không sửa player API, không vượt DRM/điều khoản |
| 23 | Phát nền chính thức của YouTube | UNSUPPORTED | chỉ hỗ trợ mức trình duyệt (JS + FGS) |
