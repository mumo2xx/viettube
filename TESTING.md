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

## v1.4 — Tài khoản VietTube & Google Sign-In (chưa có thiết bị thật)

| # | Kịch bản | Trạng thái | Ghi chú |
|---|---|---|---|
| 60 | CI: build debug/release + testDebugUnitTest + lintDebug | UNTESTED | chờ CI cho v1.4 |
| 61 | Unit test: xác minh ID token thật (aud/iss/hạn/chữ ký/nonce/email) | UNTESTED | chạy trong CI, transport giả |
| 62 | Unit test: AuthRepository (tạo/cập nhật/email trùng/giới hạn/phiên/logout) | UNTESTED | chạy trong CI |
| 63 | Unit test: HMAC phiên (đúng, sai khóa, sửa dữ liệu) | UNTESTED | chạy trong CI |
| 64 | Cài đặt có `GOOGLE_WEB_CLIENT_ID` rỗng: app chạy, nút Google bị vô hiệu hoá, báo chưa cấu hình | UNTESTED | |
| 65 | Menu ⋮ / Thư viện → Tài khoản khi chưa đăng nhập: mở màn hình đăng nhập | UNTESTED | |
| 66 | Bấm "Đăng nhập bằng Google": mở UI chọn tài khoản Google (không phải WebView), chọn tài khoản | UNTESTED | cần Google account thật + Play Services |
| 67 | Đăng nhập thành công: quay lại trang Tài khoản; hiển thị đúng tên/email/ảnh/mốc thời gian | UNTESTED | không dùng displayName của thẻ tài khoản |
| 68 | Huỷ chọn tài khoản: báo "Bạn đã huỷ", không tạo tài khoản/phiên | UNTESTED | |
| 69 | Máy không có tài khoản Google: báo lỗi NO_CREDENTIAL phù hợp | UNTESTED | |
| 70 | Sai SHA-1/package/Web client ID: báo lỗi, app không crash | UNTESTED | lỗi Google thường là ApiException 10 |
| 71 | Thiếu/cũ Google Play Services: báo PROVIDER_UNAVAILABLE | UNTESTED | |
| 72 | Đăng nhập khi offline (không tải được chứng chỉ): báo NETWORK_ERROR | UNTESTED | |
| 73 | Đóng/mở lại app: phiên vẫn còn, không phải đăng nhập lại; chỉ có một bản ghi tài khoản | UNTESTED | |
| 74 | Đăng nhập lại cùng `sub`: cập nhật tên/ảnh, giữ `createdAt`, không tạo bản ghi trùng | UNTESTED | |
| 75 | Sửa file DataStore phiên (sub/issuedAt/signature): app coi như chưa đăng nhập | UNTESTED | HMAC Keystore |
| 76 | Phiên quá 30 ngày: bị xoá, báo đăng nhập lại | UNTESTED | cần chỉnh đồng hồ/seed |
| 77 | Đăng xuất (có xác nhận): về màn hình đăng nhập, mở lại Tài khoản vẫn yêu cầu đăng nhập | UNTESTED | |
| 78 | Đăng xuất VietTube: đăng nhập YouTube trong WebView vẫn còn | UNTESTED | tách biệt cookie |
| 79 | Đăng nhập/xuất YouTube trong WebView: tài khoản VietTube không đổi | UNTESTED | |
| 80 | Panel khả dụng/TalkBack: mở Tài khoản, đọc nút/tiêu đề/thông báo lỗi; nút ≥ 48dp | UNTESTED | |
| 81 | Xoay màn hình/process death: đăng nhập thất bại không crash; phiên được khôi phục đúng | UNTESTED | |
| 82 | Cài đè v1.3 → v1.4: dữ liệu thư viện còn nguyên, bảng `auth_users` được tạo (migration 1→2) | UNTESTED | |
| 83 | Backup JSON không chứa tài khoản/phiên; xoá dữ liệu app xoá cả phiên và tài khoản | UNTESTED | kiểm tra bằng mắt |
| 84 | Đổi tài khoản Google khác khi đã đăng xuất (chọn tài khoản khác trong UI Google) | UNTESTED | |
| 85 | Giới hạn thử: 5 lần lỗi liên tiếp → tạm khoá; sau ~30 giây thử lại được | UNTESTED | giới hạn cục bộ trong bộ nhớ |
