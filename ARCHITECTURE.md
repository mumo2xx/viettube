# Kiến trúc VietTube

## Sơ đồ lớp

```
MainActivity (ComponentActivity, Compose host)
  ├─ BrowserViewModel (AndroidViewModel, StateFlow<BrowserState>)
  ├─ WebViewEngine : BrowserEngine  (engine/WebViewEngine.kt)
  │    ├─ WebViewClient  (chặn redirect, lọc request, lỗi, renderer crash)
  │    └─ WebChromeClient (fullscreen custom view, console VT_MEDIA, mic permission)
  ├─ PlaybackService (foreground service mediaPlayback)
  │    └─ MediaSession (android.media.session) + Notification.MediaStyle
  ├─ SettingsStore (SharedPreferences + JSON)
  └─ YouTubeJs (script tiêm vào trang YouTube)

ui/BrowserScreen.kt  → Compose UI: AndroidView(WebView) + BottomToolbar + AccessibilityPanel + Dialog
ui/theme/Theme.kt    → Material 3, OLED dark / light
```

## Luồng dữ liệu
1. WebView event → `WebViewEngine.Listener` → `BrowserViewModel` → `StateFlow<BrowserState>` → Compose.
2. Người dùng bấm UI → `BrowserViewModel` → `BrowserEngine` (loadUrl/goBack/evaluate…).
3. Trang YouTube chạy script `MAIN_SCRIPT` (YouTubeJs): ghi đè Page Visibility API, chặn sự kiện ẩn trang, tự phát lại khi tắt màn hình, gửi trạng thái qua `console.log('VT_MEDIA {...}')` → native đọc bằng `onConsoleMessage` (không dùng JS bridge).
4. `mediaPlaying` → `PlaybackService.start/update` → MediaSession + notification; nút trên notification → `PlaybackService.commandHandler` → evaluate JS.

## Đánh giá engine: GeckoView vs Android System WebView

| Tiêu chí | Android System WebView | GeckoView |
|---|---|---|
| Tương thích YouTube Web (DRM/EME, MediaSource, codec) | Cao (cùng Chromium, hỗ trợ Widevine trên đa số máy) | Trung bình, Widevine trên GeckoView bị giới hạn |
| Trợ năng TalkBack (map accessibility node) | Rất tốt, mã nguồn sẵn, đã ổn định | Yếu hơn, ít được kiểm chứng |
| Kích thước APK | Nhỏ (≤ vài MB) | Tăng ~70–130 MB |
| Hiệu năng máy yếu | Tốt (dùng chung tiến trình hệ thống) | Nặng hơn |
| Bảo trì | Cập nhật qua Play Store/WebView hệ thống | Bộ phận của app, phải tự cập nhật |
| Quyền truy cập cookie/session của trình duyệt khác | Không (nhưng đăng nhập Google trực tiếp được) | Không |

**Kết luận:** chọn Android System WebView. Interface `BrowserEngine` cho phép thêm `GeckoEngine` sau này.

## Phát nền (background media)
- Foreground service loại `mediaPlayback` + MediaSession + notification.
- WakeLock partial chỉ bật khi đang phát, tự nhả khi dừng.
- Script JS: ghi đè `document.hidden`/`visibilityState`, chặn `visibilitychange`, `pagehide`, `freeze`; phân biệt pause do hệ thống (trang bị ẩn) với pause do người dùng; `ACTION_SCREEN_OFF` → `__vtForcePlay()`.
- Không giả định service tự làm YouTube phát nền: nếu YouTube phát hiện và dừng, JS sẽ cố phát lại; nếu vẫn dừng → ghi FAIL/UNSUPPORTED, không xử lý tiếp bằng cách vượt bảo vệ của YouTube.

## Trợ năng
- Không dùng AccessibilityService, không chiếm cử chỉ TalkBack.
- Compose tự tạo node accessibility từ `Text`/`contentDescription`; WebView giữ nguyên semantic của trang.
- Bảng điều khiển chế độ khả dụng: 11 nút, mỗi nút 56dp, nhãn tiếng Việt.
- Thông báo bằng Toast (không TTS riêng để tránh trùng TalkBack).

## Bảo mật
- Không file access, không JS bridge, không bỏ qua SSL.
- Chỉ điều hướng trong danh sách host YouTube/Google (chặn redirect ra ngoài).
