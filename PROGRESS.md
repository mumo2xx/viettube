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
