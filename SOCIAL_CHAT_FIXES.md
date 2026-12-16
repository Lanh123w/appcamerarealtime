# Sửa camera, nhắn tin và quan hệ người dùng — 10/11/2026

## Hành vi đã thay đổi
- Người chưa kết bạn có thể mở cuộc trò chuyện và gọi thoại/video; chặn nhau vẫn ngăn gửi tin và tạo cuộc gọi.
- Các điểm mở chat/gọi dùng DirectChatService: tái sử dụng phòng cũ hoặc tạo một ID ổn định cho mỗi cặp UID, kể cả khi cả hai mở cùng lúc.
- Gửi, hủy, xóa và chấp nhận lời mời, theo dõi/bỏ theo dõi, hủy kết bạn cập nhật cả hai tài khoản trong cùng Firestore transaction. Lời mời nhận lấy từ friendRequestsSent của người gửi. Người theo dõi lấy từ following của các tài khoản khác, độc lập với lời mời.
- Hủy/xóa lời mời giữ quan hệ theo dõi; bỏ theo dõi là thao tác riêng. Chấp nhận tạo bạn bè và theo dõi hai chiều; hủy kết bạn dọn quan hệ hai chiều.
- Danh sách lời mời, tìm người và trang cá nhân dùng chung cách xác định trạng thái. Danh sách UID dài được tải theo từng nhóm, gán UID từ ID tài liệu.
- Gửi tin và cập nhật thông tin đoạn chat được ghi trong một batch. Lỗi gửi giữ nội dung đang nhập. Chỉ đánh dấu đã xem khi mở màn hình chat; tải tối đa 100 tin gần nhất rồi phân trang, thay cho đọc toàn bộ lịch sử sau mỗi snapshot.
- Trạng thái đang nhập tự tắt sau 4 giây; listener được giải phóng khi đóng màn hình.
- Tin nhắn thoại tải tệp âm thanh đúng loại, lưu URL/thời lượng và phát bằng MediaPlayer. Không gửi tin giả khi upload thất bại.
- Xóa đoạn chat chỉ ẩn và đặt mốc xóa lịch sử cho người thao tác, giữ phòng và lịch sử phía người kia. Tin mới làm hiện lại đoạn chat.
- Camera kiểm tra quyền trước khi bind, giải phóng khi rời màn hình, xử lý bất đồng bộ theo vòng đời view và hiện nút thử lại/cấp quyền. Xin quyền micro khi ghi hình; tránh mở nhiều hộp thoại quyền cùng lúc.
- Firestore rules đã triển khai: tin nhắn chỉ cho thành viên phòng truy cập, không giả mạo người gửi, chỉ người gửi được gỡ tin của mình; cấm gửi/tạo cuộc gọi khi đã chặn nhau. Client không xóa phòng dùng chung.

## Xác minh đã thực hiện
- assembleDebug, assembleDebugAndroidTest, testDebugUnitTest: thành công; 10 unit tests qua (gồm 6 kiểm tra quan hệ/ID phòng).
- 9 kiểm thử máy chủ thông báo/TURN/xóa tài khoản qua.
- SocialIntegrationTest trên emulator với 2 FirebaseApp phụ và 2 tài khoản tạm: tạo phòng đồng thời không trùng, nhắn tin khi chưa kết bạn, đã xem, chống giả người gửi, tạo/nhận/kết thúc cuộc gọi thoại và video, gửi/hủy/xóa/chấp nhận lời mời, hủy kết bạn, theo dõi/bỏ theo dõi, từ chối chấp nhận lời mời không tồn tại, chặn mở phòng/gửi tin: qua.
- Không đổi tài khoản đăng nhập chính. Đã xóa hai tài khoản tạm và phòng/tin/cuộc gọi kiểm thử.
- Thử giao diện emulator: từ chối camera vẫn chuyển sang chat; cấp quyền và thử lại thấy camera OPENED và preview STREAMING, không còn chuỗi lỗi mở camera thiếu quyền trong lần thử này.
- Sao lưu rules trước khi triển khai ở build/social-validation; bản đầu ở firestore-initial.rules và release-initial.json.

## Phần cần thử trên thiết bị thật
Kiểm thử trên xác minh dữ liệu/signaling, chưa thay thế cuộc gọi có âm thanh/hình ảnh giữa hai điện thoại. Cài cùng APK trên hai máy, thử Wi-Fi khác nhau và Wi-Fi ↔ 4G, gọi khi app ở nền/màn hình khóa, kiểm tra tiếng hai chiều, hình đối phương và các trạng thái kết thúc/từ chối. Chưa kết luận đã loại hết mọi nguyên nhân treo trên thiết bị thật.

APK: app/build/outputs/apk/debug/app-debug.apk