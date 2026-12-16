# Sửa logic cài đặt trang cá nhân — 10/11/2026

- Quyền riêng tư mở bộ chọn đối tượng, lưu trong `profilePrivacy` và áp dụng khi hiển thị trang người khác.
- Spinner danh sách bạn bè không tự ghi dữ liệu hoặc hiện thông báo khi mới mở trang.
- Email mặc định không hiển thị trên hồ sơ người khác.
- Số người theo dõi mở đúng danh sách người theo dõi.
- Đổi tên kiểm tra độ dài/tên rỗng, đồng bộ Firebase Auth và chờ kết quả ghi.
- Chỉnh hồ sơ ghi các trường trong một batch với nhật ký hoạt động; lỗi lưu không đóng màn hình.
- Dữ liệu đang nhập không bị snapshot mới ghi đè khi đổi ảnh; có xác nhận bỏ thay đổi.
- Ảnh được sao chép ngoài luồng UI, kiểm tra loại/kích thước, đóng response và dọn file tạm.
- Giao diện trang cá nhân được áp dụng thật, bộ chọn tự đóng và giữ callback qua việc tạo lại Fragment.
- Tài khoản Google được hướng dẫn quản lý mật khẩu Google; tài khoản mật khẩu cần xác thực lại và nhập xác nhận.
- Thêm trạng thái hoạt động; chặn callback presence cũ bật online trở lại sau khi app về nền hoặc đổi tài khoản.
- Đăng xuất cần xác nhận, gỡ token của thiết bị, xóa phiên Firebase và Google, xóa back stack.
- Xóa tài khoản cần xác thực lại gần đây và xác nhận rõ ràng. Worker xử lý dữ liệu theo UID trong ID token,
  dọn nội dung thuộc tài khoản, đăng ký thiết bị, quan hệ bạn bè/theo dõi rồi xóa tài khoản đăng nhập.
  Hội thoại/tin nhắn dùng chung không bị xóa khỏi người nhận. URL media đã chia sẻ hoặc bản sao bên ngoài app có thể còn tồn tại.
- Premium không tự cấp VIP khi chưa có thanh toán được xác minh. Nút thanh toán hiện báo chưa khả dụng.
- Nhật ký hoạt động hiển thị đúng hoạt động tài khoản thay vì màn hình thống kê tin nổi bật.
- Dọn listener của các trang hồ sơ/danh sách khi Activity bị hủy.

## Kiểm tra

- Android build và unit test thành công; thêm 3 kiểm thử kiểm tra tên, mật khẩu và đối tượng hiển thị.
- 9 kiểm thử Worker thành công; bao gồm xác thực gần đây khi xóa và dọn dữ liệu đúng UID.
- Worker và Firestore rules mới đã triển khai. Bản rules trước đó lưu trong `build/profile-settings-backup`.
- Kiểm tra Firebase thật bằng hai tài khoản tạm: chủ tài khoản cập nhật privacy thành công (200),
  tài khoản khác sửa thông tin chủ tài khoản bị từ chối (403).
- Xóa thử qua Worker thành công (200). Hồ sơ, bài viết thử và token thiết bị không còn (404),
  tài khoản liên quan được giữ lại và quan hệ bạn bè đã gỡ. Các fixture đã được dọn.
- Chưa kiểm tra thủ công toàn bộ thao tác UI Google/password trên điện thoại thật.

## Giới hạn quyền riêng tư

Các lựa chọn đối tượng hiện kiểm soát **hiển thị trong ứng dụng**. Schema hiện tại dùng chung document `users`
cho hồ sơ và quan hệ bạn bè, nên người dùng đã xác thực vẫn có thể đọc document đó qua Firestore API.
Rules mới chặn tài khoản khác sửa thông tin/cài đặt của chủ tài khoản, nhưng không thể che từng trường trong cùng document.
Để bảo vệ nội dung từng trường ở cấp truy cập dữ liệu cần tách hồ sơ công khai, thông tin riêng và quan hệ bạn bè,
đồng thời chuyển các luồng kết bạn/đọc hồ sơ sang schema đó.

APK: `app/build/outputs/apk/debug/app-debug.apk`.
