# AUTH.md — Tài khoản VietTube & đăng nhập bằng Google (v1.4)

## 1. Phạm vi

- **Tài khoản cấp ứng dụng VietTube**, tách biệt hoàn toàn với tài khoản YouTube trong WebView:
  - Đăng nhập/đăng xuất VietTube **không** thay đổi cookie hay phiên đăng nhập YouTube.
  - Không đọc/ghi cookie YouTube, không lấy token YouTube, không gọi YouTube API.
- Đăng nhập bằng **Credential Manager** (`androidx.credentials:1.3.0`) + Google Identity
  (`com.google.android.libraries.identity.googleid:googleid:1.1.1`); **không** dùng API
  `GoogleSignIn` cũ.
- **Không có backend.** Ứng dụng tự xác minh ID token do Google ký bằng thư viện chính thức
  `GoogleIdTokenVerifier` (`com.google.api-client:google-api-client:2.9.4`): chữ ký RS256 bằng
  chứng chỉ công khai của Google, `iss`, `aud`, thời hạn; sau đó kiểm tra thêm `nonce`,
  `email_verified`, `sub`/`email`.
- Không thu thập mật khẩu. Không có client secret. Không có refresh token. Không lưu ID token.
- Không xin thêm scope nào ngoài thông tin hồ sơ cơ bản mà Google trả trong ID token
  (`sub`, `email`, `email_verified`, `name`, `picture`). Không có Gmail/Drive/YouTube API.

## 2. Cấu hình Google Cloud (một lần)

1. Tạo/chọn project trong Google Cloud Console.
2. **OAuth consent screen**: chọn External (hoặc Internal nếu dùng Google Workspace), điền tên
   ứng dụng, email hỗ trợ, email liên hệ. Nếu trạng thái là **Testing**, thêm các tài khoản Google
   thử nghiệm vào danh sách test users (nếu không, Google từ chối đăng nhập).
3. **Credentials → Create credentials → OAuth client ID**, tạo **hai** client trong cùng project:
   - **Web application**: đây là client ID dùng làm `serverClientId`. Sao chép giá trị
     `...apps.googleusercontent.com`. **Không cần** client secret; không đưa secret vào app.
   - **Android**: điền package `vn.viettube.browser` và **SHA-1** của từng khóa ký sẽ dùng
     (local/debug và khóa phát hành trong CI). Thiếu hoặc sai SHA-1 là nguyên nhân phổ biến của
     lỗi `ApiException: 10 / DEVELOPER_ERROR`.
4. Lấy SHA-1:
   - `./gradlew signingReport` (xem mục `SHA1` của variant debug/release), hoặc
   - `keytool -list -v -keystore viettube.p12 -alias ductube`, hoặc
   - `keytool -printcert -jarfile app/build/outputs/apk/debug/app-debug.apk`.
   Build v1.4 ký cả debug và release bằng `viettube.p12` (xem `app/build.gradle.kts`). CI giải mã
   khóa này từ secret `KEYSTORE_BASE64`. SHA-1 của khóa đó phải được đăng ký trong Android client.

> Không commit `viettube.p12`, `.env` hay `local.properties`. Các file này đã nằm trong
> `.gitignore`.

## 3. Cấu hình client ID khi build

Chỉ cần **Web client ID** (không phải bí mật). Thứ tự ưu tiên trong `app/build.gradle.kts`:

1. biến môi trường `GOOGLE_WEB_CLIENT_ID`
2. thuộc tính Gradle `-PGOOGLE_WEB_CLIENT_ID=...`
3. `GOOGLE_WEB_CLIENT_ID` trong `local.properties`
4. `GOOGLE_WEB_CLIENT_ID` trong `.env` (xem `.env.example`)

```properties
# local.properties (hoặc .env)
GOOGLE_WEB_CLIENT_ID=1234567890-abc123.apps.googleusercontent.com
```

Giá trị được ghi vào `BuildConfig.GOOGLE_WEB_CLIENT_ID`. Nếu trống, app **vẫn build**; màn hình
đăng nhập hiển thị hướng dẫn và nút Google bị vô hiệu hoá.

Trên GitHub Actions: đặt **Repository variable** `GOOGLE_WEB_CLIENT_ID` (Settings → Secrets and
variables → Actions → Variables). Workflow truyền biến này vào bước build. Nếu chưa đặt, APK
được tạo nhưng chưa đăng nhập được.

## 4. Luồng đăng nhập

1. Người dùng mở **Tài khoản VietTube** (menu ⋮ → Tài khoản VietTube, panel khả dụng, hoặc nút
   trong Thư viện → Tài khoản). Đây là **trang được bảo vệ**:
   - đã đăng nhập → mở trang tài khoản;
   - chưa đăng nhập → chuyển sang màn hình đăng nhập và ghi nhớ đích quay lại
     (`pendingDestination = ACCOUNT`).
2. `AuthRepository.signIn` (tuần tự hoá bằng `Mutex`):
   - kiểm tra bộ giới hạn cục bộ;
   - sinh **nonce** 256 bit mới (`AuthNonce`);
   - gọi Credential Manager: `GetGoogleIdOption(serverClientId = webClientId,
     filterByAuthorizedAccounts = false, autoSelectEnabled = false, nonce = nonce)`;
   - nhận `GoogleIdTokenCredential.idToken` (JWT).
3. Xác minh token:
   - `GoogleIdTokenVerifier` kiểm tra chữ ký RS256 (chứng chỉ TLS từ
     `https://www.googleapis.com/oauth2/v1/certs`), `iss ∈ {accounts.google.com,
     https://accounts.google.com}`, `aud = GOOGLE_WEB_CLIENT_ID`, `exp`/`iat`;
   - lớp ứng dụng kiểm tra `nonce` khớp nonce vừa sinh, `email_verified == true`,
     `sub`/`email` không rỗng;
   - **chỉ** dùng claim đã xác minh từ token, không dùng `displayName`/`email` hiển thị trên thẻ
     tài khoản của Credential Manager.
4. Tìm tài khoản theo `sub`:
   - đã có → cập nhật email/tên/ảnh/thời gian;
   - chưa có → tạo mới;
   - nếu email đã thuộc một `sub` khác → từ chối (`EMAIL_CONFLICT`), **không tự liên kết**.
5. Lưu hồ sơ vào Room (`auth_users`) và phiên cục bộ đã ký HMAC; UI chuyển sang trang Tài khoản.

ID token chỉ tồn tại trong bộ nhớ trong lúc xác minh và **không** được lưu vào
SharedPreferences, DataStore, Room, file log hay backup.

## 5. Phiên cục bộ và bảo vệ dữ liệu

- **Room** (`viettube_library.db`, version 2) có bảng `auth_users`: `id`, `google_sub` (unique),
  `email`, `email_verified`, `name`, `avatar_url`, `created_at`, `updated_at`.
  Xem `DATABASE.md`.
- **DataStore** (`viettube_auth.preferences_pb`) nằm trong `noBackupFilesDir` (không vào Auto
  Backup). Chỉ lưu `google_sub`, `issued_at`, `signature`.
- `signature = HMAC-SHA256("v1|" + sub + "|" + issuedAt, key)`. Khóa HMAC 256-bit nằm trong
  **Android Keystore** (alias `viettube_session_hmac_v1`, không xuất được, tạo lần đầu khi dùng).
  Khóa chỉ dùng cho ký/xác minh; không lưu khóa trong app.
- Khi đọc phiên: thiếu trường, `issuedAt` không hợp lệ, chữ ký sai hoặc không xác minh được →
  coi như **chưa đăng nhập**. Ứng dụng không tự tin dữ liệu DataStore.
- **Hết hạn**: phiên quá 30 ngày kể từ `issuedAt` sẽ bị xoá khi khôi phục (khởi động ứng dụng
  hoặc khi luồng phiên phát lại). Người dùng phải đăng nhập Google lại. Session không có cơ chế
  gia hạn/refresh tự động.
- Nếu bản ghi tài khoản ứng với phiên không còn tồn tại, phiên cũng bị xoá.
- Android Keystore/HMAC không bảo vệ được thiết bị đã root hoặc môi trường bị kiểm soát hoàn
  toàn; mục tiêu là chống sửa file phiên và chống sao chép phiên sang máy khác.

## 6. Đăng xuất

1. Xoá phiên cục bộ khỏi DataStore (nếu lỗi ghi → `STORAGE_ERROR`, không báo đăng xuất thành công).
2. Gọi `CredentialManager.clearCredentialState` để xoá trạng thái đăng nhập Google đã lưu cho app.
3. Không xoá cookie/phiên YouTube trong WebView; không xoá thư viện cục bộ; không đăng xuất tài
   khoản Google khỏi thiết bị.

`clearCredentialState` có thể thất bại trên thiết bị không có provider; khi đó phiên VietTube
trên thiết bị vẫn đã bị xoá. Đây không phải thu hồi OAuth grant phía Google.

## 7. Giới hạn thử và xử lý lỗi

- **Giới hạn cục bộ** (`AuthAttemptLimiter`): tối đa 5 lần thất bại trong 60 giây, sau đó tạm
  khoá 30 giây. Bộ đếm nằm trong bộ nhớ, mất khi tiến trình bị giết. Đây chỉ là biện pháp chống
  bấm lặp/lạm dụng UI, **không** thay thế giới hạn/risk challenge của Google.
- Không cố vượt qua thử thách, xác minh thiết bị hay giới hạn của Google.
- Thông báo lỗi tiếng Việt nằm trong `authFailureMessage()` (`ui/AppAccountScreen.kt`):

| Mã | Khi nào | Thông báo tóm tắt |
|---|---|---|
| `NOT_CONFIGURED` | `GOOGLE_WEB_CLIENT_ID` trống | Chưa cấu hình client ID |
| `CANCELLED` | Người dùng đóng UI chọn tài khoản | Bạn đã huỷ đăng nhập |
| `NO_CREDENTIAL` | Không có tài khoản Google phù hợp trên máy | Thêm tài khoản Google trong Cài đặt |
| `PROVIDER_UNAVAILABLE` | Thiếu/cũ Google Play Services | Cập nhật Play Services |
| `INTERRUPTED` | Tiến trình bị gián đoạn | Thử lại |
| `NETWORK_ERROR` | Không tải được chứng chỉ công khai của Google | Kiểm tra mạng |
| `TOKEN_INVALID` | Sai chữ ký/aud/iss/hết hạn/nonce/sai định dạng | Không xác minh được phản hồi |
| `EMAIL_UNVERIFIED` | `email_verified != true` | Email chưa xác minh |
| `EMAIL_CONFLICT` | Email thuộc `sub` khác | Không tự liên kết |
| `SESSION_EXPIRED` | Phiên > 30 ngày khi khôi phục | Đăng nhập lại |
| `TOO_MANY_ATTEMPTS` | Đang trong 30 giây cooldown | Đợi khoảng 30 giây |
| `STORAGE_ERROR` | Room/DataStore/Keystore lỗi | Kiểm tra dung lượng, thử lại |
| `UNKNOWN` | Lỗi khác | Thử lại |

## 8. Giới hạn đã biết

- Không có backend, không đồng bộ tài khoản/thư viện giữa các thiết bị; hồ sơ chỉ nằm trên máy.
- Không có chức năng xoá tài khoản hay chuyển tài khoản trong ứng dụng; muốn đổi tài khoản hãy
  đăng xuất rồi đăng nhập lại.
- Giao diện đăng nhập, xác minh rủi ro và chọn tài khoản do Google Play Services/Credential
  Manager kiểm soát; thiết bị không có Google Play Services (một số ROM/AOSP) có thể không đăng
  nhập được.
- Kiểm tra hạn phiên chỉ xảy ra khi khôi phục/phiên thay đổi, không có bộ đếm thời gian chạy nền.
- Nếu sau này thêm backend, backend **phải tự xác minh ID token** (Google khuyến nghị) thay vì
  tin kết quả phía client. Ứng dụng hiện chưa có backend.
- Migration Room v1 → v2 chưa có kiểm thử migration tự động trên thiết bị; cần thử cài đè bản v1.3
  khi phát hành.

## 9. Kiểm thử

Unit test JVM (không gọi mạng, không cần tài khoản Google thật):

- `GoogleTokenVerifierTest`: token RS256 hợp lệ; sai audience; sai issuer; hết hạn; sai khóa ký;
  `email_verified=false`; sai/thiếu nonce; thiếu `sub`/`email`; JWT sai định dạng; lỗi tải chứng
  chỉ → `NETWORK_ERROR`. Dùng `GoogleIdTokenVerifier` thật với transport giả và chứng chỉ tự ký
  (`app/src/test/resources/auth/`).
- `AuthRepositoryTest`: tạo tài khoản, cập nhật theo `sub`, email trùng khác `sub` bị từ chối
  (cả khi tạo mới và khi đổi email), `email_verified=false`, claim rỗng, huỷ đăng nhập, giới hạn
  thử, khôi phục phiên (hợp lệ/hết hạn/tài khoản mất), đăng xuất.
- `SessionMacTest`: HMAC đúng, sai khóa, sửa `sub`/`issuedAt`/chữ ký.

Các kịch bản thiết bị thật (đăng nhập thật, chọn tài khoản, sai SHA-1, offline, logout, xoay
màn hình, TalkBack, migration cài đè) nằm trong `TESTING.md` và đang **UNTESTED** cho tới khi có
thiết bị.
