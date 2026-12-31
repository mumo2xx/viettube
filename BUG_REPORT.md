# BUG_REPORT.md — VietTube v1.2

## BUG 01 (P0) — Video phát vài phút rồi loading, báo "Đã xảy ra lỗi. Hãy làm mới thử lại sau."

**Nguyên nhân gốc (lỗi source code của v1.1):**
- v1.1 bật bộ lọc quảng cáo mặc định và chặn theo **đường dẫn** các API nội bộ của player YouTube:
  `/youtubei/v1/player/ad_break`, `/youtubei/v1/ads`, `/get_midroll_info`, `/api/stats/ads`, `/api/stats/adbreak`, `/api/stats/atr`, `/ptracking`.
  `shouldInterceptRequest()` trả về response 204 rỗng, không có header CORS.
- Sau vài phút phát, YouTube gọi API midroll/ad_break → bị chặn → JS của player nhận lỗi fetch (CORS/204) → player chuyển sang trạng thái lỗi và hiện "Đã xảy ra lỗi. Hãy làm mới thử lại sau.".
- Đây là lỗi ứng dụng (request interception), không phải lỗi mạng hay DRM.

**Cách sửa:**
- Bỏ hoàn toàn việc chặn theo đường dẫn (không chặn bất kỳ request nào của player).
- Chỉ chặn theo domain quảng cáo riêng (doubleclick.net, googlesyndication.com, googleadservices.com, adservice.google.com, 2mdn.net, googletagservices.com, ads.youtube.com, ad.youtube.com); bỏ google-analytics/googletagmanager.
- Không bao giờ chặn request main-frame; response chặn có `Access-Control-Allow-Origin: *`.
- Thêm cơ chế khôi phục thông minh: JS phát hiện buffering > 12s (`VT_RECOVER stall`) hoặc overlay lỗi (`VT_RECOVER error`) → native thử lại theo backoff 2s → 5s → 10s, tối đa 3 lần; lần 1 bấm nút thử lại của YouTube/play lại; lần 2 thử lại rồi reload nếu vẫn lỗi; lần 3 reload; lưu vị trí phát vào localStorage để sau reload tiếp tục đúng chỗ; nếu vẫn lỗi hiện banner tiếng Việt có nút "Thử lại" / "Đóng" (liveRegion cho TalkBack). Không retry khi paused do người dùng.
- Thêm bắt `onReceivedHttpError` để ghi mã lỗi HTTP của youtube.com/googlevideo.

## BUG 02 (P1) — Tắt màn hình đôi lúc dừng nhạc, báo không khả dụng

**Nguyên nhân:** WebView bị Chromium ngưng timer khi trang ẩn; JS chỉ phát lại trong sự kiện `pause` (có thể không tới); service chưa được khởi động lại tại thời điểm SCREEN_OFF; vòng play lại có thể bị dội (từng giây) gây lỗi.

**Cách sửa:** keepalive 5s (`resumeTimers` + `__vtEnsure`), SCREEN_OFF → `PlaybackService.start` (nếu đang phát) + `__vtForcePlay()`, giới hạn tần suất play() 1.5s/lần, chỉ resume khi `isNativeHidden()` (tắt màn hình), WakeLock 6h tự gia hạn khi playing, `onTaskRemoved` giữ phiên, notification cập nhật không lặp.

## BUG 03 (P1) — Home/chuyển app mất phiên phát

**Nguyên nhân:** v1.0/1.1 gọi `PlaybackService.stop()` không điều kiện trong `onDestroy`; không có network callback; không lưu URL phiên.

**Cách sửa (v1.1 + v1.2):** chỉ stop service khi `isFinishing`; Activity không gọi `webView.onPause()`; keepalive 5s; `NetworkCallback.onAvailable` → `engine.onResume()`; lưu `lastUrl` khôi phục phiên; banner/hạn chế lỗi không lặp.

## BUG 04 (P2) — Vẫn còn quảng cáo

**Nguyên nhân:** JS chỉ ẩn CSS + tua quảng cáo video; không can thiệp được quảng cáo server-side-stitched (SSAI) trong livestream, quảng cáo trong luồng HLS/DASH ghép sẵn, hay "sponsored card" render phía server.

**Cách sửa v1.2:** giữ script ẩn khung quảng cáo + auto-skip quảng cáo video (mute + seek duration + bấm nút Skip, khôi phục muted sau khi hết), chỉ lọc domain quảng cáo (không path) để không ảnh hưởng player. Ghi nhận trung thực: SSAI/DRM-stitched ads vẫn có thể lọt — UNSUPPORTED trong khuôn khổ WebView không vi phạm điều khoản.

## Chẩn đoán (v1.2)
- Cài đặt → "Bật nhật ký chẩn đoán" (mặc định TẮT) → "Chẩn đoán lỗi" → "Xuất nhật ký lỗi" (file `Android/data/vn.viettube.browser/files/VietTube_Debug_Log.txt`) / "Xóa nhật ký lỗi".
- Header gồm: app version, Android SDK, phiên bản WebView, RAM. Dòng log: ACT/POWER/SVC/MEDIA/WEB/HTTP/NET/FILTER/RECOVER/JS/JSERR/DIAG. Tự bỏ query string; không ghi cookie/mật khẩu/token.
