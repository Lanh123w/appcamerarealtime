# Máy chủ cuộc gọi trên Vercel

Máy chủ dùng chung logic với Cloudflare Worker. Android vẫn dùng Firebase Auth,
Firestore và FCM; TURN được cung cấp bởi dịch vụ bên ngoài như Metered.

## Cấu hình project

1. Import repo GitHub vào Vercel và chọn **Root Directory** là `call-server`.
2. Đặt các biến môi trường sau trong Vercel trước khi deploy:

| Biến | Giá trị |
| --- | --- |
| `FIREBASE_PROJECT_ID` | ID project Firebase, ví dụ `cmrrealtime`. |
| `FIREBASE_WEB_API_KEY` | Web API key của project Firebase, dùng cho xóa tài khoản. |
| `GOOGLE_SERVICE_ACCOUNT` | Toàn bộ nội dung JSON của Firebase service account có quyền Firestore và FCM. Đây là bí mật. |
| `TURN_CREDENTIALS_URL` | URL HTTPS lấy credential TURN từ Metered, bao gồm API key. Đây là bí mật. |

Có thể dùng `TURN_ICE_SERVERS` thay cho `TURN_CREDENTIALS_URL`: giá trị là JSON
mảng các ICE server có ít nhất một TURN server và credential hợp lệ. Chỉ cấu hình
một trong hai biến TURN. Không commit các bí mật vào Git; secret đã lưu ở Cloudflare
không được giả định có thể đọc lại từ đó.

Chọn môi trường Production và, nếu cần dùng preview thật, cả Preview. Các thay đổi
biến môi trường cần một lần deploy mới. API gồm `GET /health`, `POST /ice`,
`POST /calls/notify` và `POST /account/delete`. Trừ `/health`, các endpoint yêu cầu
Firebase ID token và kiểm tra quyền. `/health` không kiểm tra FCM hoặc TURN.

## Kết nối app

Sau khi đã deploy và kiểm tra các endpoint với tài khoản hợp lệ, cập nhật
`CALL_SERVER_URL=https://<ten-project>.vercel.app` trong `local.properties`, build
APK và cài lên cả hai máy. Giữ URL Cloudflare cũ cho đến khi kiểm tra xong. Thử gọi
thoại/video hai chiều và thông báo khi app ở nền; dùng `CALL_FORCE_RELAY=true` như
trong [CALL_SETUP.md](CALL_SETUP.md) để kiểm tra riêng TURN.

Kiểm thử mã server: trong `call-server`, chạy `npm test`. Cấu hình Vercel ở đây
không thay thế thao tác kiểm tra cuộc gọi thực trên thiết bị.
