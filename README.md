# VietTube

Trình duyệt Android chuyên cho YouTube Web (lấy cảm hứng từ trải nghiệm xem YouTube trên Cốc Cốc), ưu tiên trợ năng TalkBack cho người khiếm thị.

- Package: `vn.viettube.browser`
- Kotlin + Jetpack Compose + Material 3 + MVVM (StateFlow)
- Min SDK 26, Target/Compile SDK 34
- Engine: Android System WebView (bọc sau interface `BrowserEngine` để có thể thay bằng GeckoView sau này)

## Tính năng

- Mở https://m.youtube.com làm trang chủ; hỗ trợ www.youtube.com, music.youtube.com, youtu.be (kể cả mở link chia sẻ qua intent VIEW).
- Giữ nguyên giao diện YouTube Web (không thay bằng danh mục nhạc riêng).
- Toàn màn hình video (WebChromeClient), xoay ngang tự động, ẩn thanh hệ thống.
- Picture-in-Picture (menu → Thu nhỏ cửa sổ).
- MediaSession + foreground service + thông báo điều khiển (phát/tạm dừng, video tiếp, video trước).
- Giữ phát khi tắt màn hình: foreground service (mediaPlayback) + WakeLock tạm + script giữ trang "visible" và tự phát lại.
- Chế độ khả dụng (TalkBack): bảng điều khiển 13 nút tiếng Việt, nút tối thiểu 56dp, giao diện tối OLED.
- Thanh công cụ dưới: Trang chủ, Quay lại, Tiến lên, Tải lại, Trình đơn (có thể ẩn).
- Cài đặt: giao diện tối/sáng, chế độ khả dụng, chế độ máy tính, duyệt ẩn danh, bộ lọc quảng cáo thử nghiệm, xóa lịch sử/cookie/cache.
- Hẹn giờ tắt: 5, 10, 15, 30, 45, 60, 90, 120 phút và tùy chỉnh.
- Đánh dấu yêu thích (có trường thư mục), lịch sử duyệt web cục bộ, chia sẻ liên kết.
- Xin quyền micro cho tìm kiếm bằng giọng nói (WebView onPermissionRequest).
- **Tài khoản VietTube (v1.4)**: đăng nhập bằng Google qua Credential Manager, xác minh ID token
  bằng thư viện chính thức của Google, trang Tài khoản được bảo vệ, đăng xuất cục bộ. Tài khoản
  này tách biệt hoàn toàn với đăng nhập YouTube trong WebView. Xem [AUTH.md](AUTH.md).

## Build

### Bằng Android Studio
1. Cài Android Studio (Ladybug trở lên), JDK 17.
2. Mở thư mục dự án, chờ Gradle sync.
3. Chạy `./gradlew :app:assembleDebug` hoặc bấm Run.
4. APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Bằng GitHub Actions (đã cấu hình sẵn)
Push lên nhánh `main` → tab **Actions** → workflow **Build APK** → tải artifact `viettube-debug-apk`.

Workflow cần secret `KEYSTORE_BASE64` (keystore PKCS12 đã base64) để ký APK bằng khóa cố định; file `viettube.p12` được giải mã trong CI, không lưu trong repo.

### Cấu hình đăng nhập Google (v1.4)

1. Trong Google Cloud Console, tạo OAuth consent screen, **Web application** client ID (dùng làm
   `GOOGLE_WEB_CLIENT_ID`/`serverClientId`) và **Android** client ID cho package
   `vn.viettube.browser` + SHA-1 của khóa ký. Không cần client secret.
2. Đặt Web client ID theo một trong các cách: `.env`, `local.properties`, biến môi trường
   `GOOGLE_WEB_CLIENT_ID`, `-PGOOGLE_WEB_CLIENT_ID=...`, hoặc Repository variable
   `GOOGLE_WEB_CLIENT_ID` cho GitHub Actions. Xem `.env.example`,
   `local.properties.example`.
3. Build lại. Nếu client ID trống, app vẫn chạy nhưng màn hình đăng nhập báo "chưa cấu hình".

Hướng dẫn đầy đủ (SHA-1, lỗi thường gặp, thiết kế bảo mật, giới hạn): [AUTH.md](AUTH.md).

## Giới hạn kỹ thuật (trung thực)

- Đây là trình duyệt WebView, không phải ứng dụng YouTube chính thức. Một số tính năng của YouTube (phát nền chính thức, PiP gốc) là đặc quyền của app YouTube; ở đây được xử lý ở mức trình duyệt và có thể không hoạt động ổn định trên mọi thiết bị/phiên bản YouTube.
- Bộ lọc quảng cáo chỉ chặn theo danh sách domain/đường dẫn (mặc định TẮT). Không sửa YouTube player API, không vượt DRM/xác thực/đăng ký trả phí. Chặn quảng cáo có thể làm một số video không phát được và có thể vi phạm Điều khoản dịch vụ YouTube — người dùng tự quyết định bật.
- Cookie/đăng nhập YouTube là cookie thật của trình duyệt WebView; app không đọc/ghi mật khẩu.
- Tài khoản VietTube là tài khoản **cục bộ** trên thiết bị: chưa có backend, chưa đồng bộ giữa
  các máy, chưa có chức năng xoá tài khoản/chuyển tài khoản trong app. Đăng nhập Google chỉ phục
  vụ danh tính ứng dụng, không xin quyền Gmail/Drive/YouTube.
- Không có backend, không analytics, không quảng cáo trong app.

## Quyền (cập nhật v1.4)

Các quyền được khai báo: `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `RECORD_AUDIO` (tìm kiếm giọng nói), `MODIFY_AUDIO_SETTINGS`, `WAKE_LOCK`.
Sao lưu/khôi phục dùng Storage Access Framework (không yêu cầu quyền truy cập toàn bộ bộ nhớ).
Không có quyền ROOT, không có SDK phân tích/quảng cáo.
Tính năng tài khoản v1.4 không thêm quyền runtime nào: Credential Manager/Google Identity dùng
Google Play Services và ID token, không cần `GET_ACCOUNTS` hay quyền danh bạ.

## Cài đặt & phiên bản

- v1.3 (versionCode 4): thêm Thư viện cá nhân (Room), ghi nhớ tiến trình + tiếp tục xem, lịch sử thông minh, yêu thích/xem sau/kênh/playlist/dấu trang, tài khoản, sao lưu JSON. Xem `CHANGELOG.md` và `DATABASE.md`.
- v1.4 (versionCode 5): thêm Tài khoản VietTube + đăng nhập Google (Credential Manager, xác minh ID
  token, phiên HMAC trong Android Keystore), migration Room v1 → v2. Xem `AUTH.md`.
