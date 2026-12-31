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

## v1.3 — Kiểm thử tính năng mới (chưa có thiết bị thật)

| # | Kịch bản | Trạng thái |
|---|---|---|
| 40 | Lưu video đang xem dở (10 giây/lần, khi pause, tắt màn hình, chuyển bài) | UNTESTED |
| 41 | Hộp thoại "Bạn đã xem video này đến …" (Tiếp tục xem / Xem lại từ đầu / Hủy / Luôn tự động tiếp tục) | UNTESTED |
| 42 | Tự động tiếp tục (lùi 0/3/5/10 giây), bỏ qua link có t=mốc thời gian | UNTESTED |
| 43 | Lịch sử: nhóm ngày, tìm văn bản, tìm giọng nói, lọc, sắp xếp, xóa từng video / theo nhóm / toàn bộ | UNTESTED |
| 44 | Yêu thích / Xem sau / Kênh yêu thích (thêm, xóa, mở lại) | UNTESTED |
| 45 | Danh sách phát: tạo, đổi tên, xóa, thêm, xóa, đổi thứ tự, phát tất cả/ngẫu nhiên/lặp | UNTESTED |
| 46 | Dấu trang thời điểm: đặt, đổi tên, mở đúng đoạn, chia sẻ link kèm thời điểm | UNTESTED |
| 47 | Sao lưu JSON (SAF) & khôi phục/hợp nhất (SAF), xem trước, loại trùng lặp | UNTESTED |
| 48 | Chế độ riêng tư thư viện: không lưu lịch sử/tiến trình mới | UNTESTED |
| 49 | Đăng nhập YouTube trong WebView (thành công / bị Google từ chối → dùng trình duyệt hệ thống) | UNTESTED |
| 50 | Đăng xuất YouTube, chuyển đổi tài khoản, xóa cookie | UNTESTED |
| 51 | TalkBack đọc mô tả video trong thư viện, thông báo khi lưu yêu thích/playlist | UNTESTED |
| 52 | Nâng cấp cài đè v1.2 → v1.3 giữ dữ liệu cũ (SharedPreferences + lịch sử nhập sang Room) | UNTESTED |
| 53 | Hồi quy: phát vài phút không lỗi, Home/tắt màn hình vẫn phát, bộ lọc không gây lỗi | UNTESTED |
| 54 | Giới hạn: Google có thể từ chối đăng nhập trong WebView (không thể vượt qua) | UNSUPPORTED |
| 55 | Giới hạn: đồng bộ thư viện cục bộ hai chiều với tài khoản YouTube | UNSUPPORTED |