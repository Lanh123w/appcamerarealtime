# App Camera Realtime

Ứng dụng Android nằm trong `app/`, máy chủ hỗ trợ cuộc gọi nằm trong `call-server/`.
Máy chủ hiện dùng Cloudflare Workers; xem [CALL_SETUP.md](CALL_SETUP.md) để cấu hình.
Cũng có thể triển khai máy chủ lên Vercel theo [VERCEL_SETUP.md](VERCEL_SETUP.md).

## Cấu hình máy phát triển

- Cài Android SDK và thiết lập `sdk.dir` trong `local.properties`.
- Thiết lập `CALL_SERVER_URL` trong `local.properties` để ứng dụng gọi máy chủ.
- Tính năng xóa ảnh Cloudinary hiện dùng `CLOUDINARY_API_SECRET` từ `local.properties`
  hoặc thuộc tính Gradle cùng tên. Nếu không cấu hình, thao tác xóa trên Cloudinary
  sẽ không hoạt động. Không đưa giá trị này vào Git.

Lưu ý: cơ chế xóa hiện tại vẫn đóng gói khóa Cloudinary vào APK. Cần đổi khóa đã lộ
và chuyển việc ký/xóa sang máy chủ trước khi phát hành ứng dụng.
