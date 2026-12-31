# AGENTS.md — Hướng dẫn cho AI coding agent

## Mục tiêu dự án
VietTube: trình duyệt Android chuyên YouTube Web, ưu tiên TalkBack, package `vn.viettube.browser`.

## Trạng thái hiện tại (đọc PROGRESS.md trước khi sửa)
- Phase 1–9 đã có mã nguồn (v1.4: Tài khoản VietTube + Google Sign-In, xem AUTH.md); build APK qua
  GitHub Actions.
- Mọi hành vi trên thiết bị thật đang là UNTESTED (xem TESTING.md).

## Quy tắc khi làm việc
- Giữ `BrowserEngine` (interface) tách khỏi `WebViewEngine`; không xóa abstraction này.
- Không thêm SDK analytics, quảng cáo, backend, API trả phí.
- Không bật `setAllowFileAccess(true)`, không thêm `addJavascriptInterface` mới khi chưa có đánh giá bảo mật.
- Không bỏ qua lỗi SSL (không override `onReceivedSslError` để proceed).
- Chuỗi hiển thị cho người dùng và contentDescription phải bằng tiếng Việt.
- Mọi nút phải ≥ 48dp và có chức năng thật (không tạo nút trang trí).
- Sau khi sửa code: cập nhật PROGRESS.md, CHANGELOG.md, TASKS.md nếu trạng thái đổi.
- Khi thêm tính năng chưa kiểm chứng trên máy: ghi UNTESTED, không ghi PASS.

## Build
- CI: `.github/workflows/build-apk.yml` (JDK 17, Gradle 8.7, AGP 8.5.2, Kotlin 2.0.21).
- Cần secret `KEYSTORE_BASE64`.
- Cần Repository variable `GOOGLE_WEB_CLIENT_ID` để APK đăng nhập được (trống vẫn build).
