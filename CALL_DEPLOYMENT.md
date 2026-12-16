# Trạng thái triển khai cuộc gọi — 10/11/2026

- Firebase project: `cmrrealtime`, tiếp tục dùng Spark.
- Cloudflare Worker: https://cmrrealtime-calls.lanhlanhmai.workers.dev
- Secret Firebase và Metered đã lưu trên Worker; không đưa vào APK.
- Firestore rules đã biên dịch và publish thành công.
- Bản rules trước khi thay nằm trong `build/call-setup-backup/firestore-deployed.rules`.
- `local.properties` đã được cấu hình `CALL_SERVER_URL`.
- APK mới: `app/build/outputs/apk/debug/app-debug.apk`.

## Kiểm tra đã thực hiện

- Firebase service account OAuth: HTTP 200.
- Truy cập Firestore bằng service account: HTTP 200.
- Metered trả về 5 cấu hình ICE.
- Worker `/health`: HTTP 200.
- Worker `/ice` với Firebase ID token và chat hợp lệ: HTTP 200, 5 cấu hình ICE.
- Tạo call qua security rules bằng tài khoản kiểm thử: HTTP 200.
- Worker `/calls/notify`: HTTP 200; thử nghiệm không có thiết bị nhận nên `sent: 0, devices: 0`.
- FCM HTTP v1 validation-only: API nhận request và trả lỗi registration token không hợp lệ như dự kiến
  với token giả, không phải lỗi API bị tắt hoặc thiếu quyền. Không gửi thông báo thật trong phép thử này.
- Tài khoản và tài liệu kiểm thử tạm đã được xóa.
- Build Android debug thành công.

## Cần thử trên thiết bị thật

Cài APK mới trên cả hai điện thoại, đăng nhập và mở app để đăng ký FCM token.
Cho phép thông báo, camera và micro. Một máy dùng Wi-Fi, một máy dùng mạng di động.
Thử hình/tiếng hai chiều, nhận cuộc gọi khi khóa màn hình, từ chối và hủy cuộc gọi.

Các phép kiểm tra phía máy chủ ở trên chưa chứng minh được media truyền qua TURN hoặc
thông báo đã đến một thiết bị thật. Có thể dùng `CALL_FORCE_RELAY=true` theo `CALL_SETUP.md`
để xác minh đường truyền TURN, sau đó build lại mặc định để tiết kiệm quota.
