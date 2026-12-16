# Ghi chú, đăng tin và bố cục — 10/11/2026

- Bấm bong bóng ghi chú của mình: đọc trạng thái ghi chú thực tế. Chưa có hoặc đã hết hạn thì mở hộp nhập sẵn có; còn hạn thì mở NoteActivityLogActivity.
- Màn xem ghi chú có thay nội dung và xóa có xác nhận. Chỉ đóng hộp nhập sau khi Firebase lưu thành công; lỗi giữ nguyên nội dung. Ghi chú mới đặt lại lượt xem/phản ứng; thay/xóa đồng bộ ngay trên hàng tin.
- Dấu cộng có vùng xử lý riêng, luôn mở CreateStoryActivity. Màn đăng tin dùng bộ chọn hệ thống cho cả ảnh/video; sao chép tệp ngoài luồng giao diện, xem trước đúng loại, tải lên đúng loại và lưu mediaType. Không thêm Activity hoặc màn hình mới.
- Video phát trong các màn xem tin hiện có và tạm dừng khi app ra nền. Lưu tin hỗ trợ cả ảnh/video. Tin cũ không có mediaType vẫn hiển thị như ảnh.
- Hàng tin lấy tin còn hạn mới nhất của từng người, bỏ hai lần đọc hồ sơ rời rạc mỗi lượt bind và dùng listener theo UID.
- Khung bong bóng/tên/hàng tin tự tăng chiều cao thay cho giới hạn cố định 26/32/100dp. Nội dung xem trước dài có dấu rút gọn; nội dung đầy đủ nằm trong màn xem.
- Đầu trang chat có thể cuộn thu gọn; danh sách tin nhắn chừa chỗ cho dock phía dưới. Sửa ảnh đại diện mặc định của đầu trang.
- Rà nút chữ ở đăng nhập, hồ sơ, kết bạn, quản lý lời mời, đăng tin và các bố cục liên quan: đổi chiều cao cứng thành wrap_content và minHeight; không giảm cỡ chữ hệ thống để ép vừa.
- Màn ghi chú/hộp nhập có thể cuộn khi màn hình thấp hoặc bàn phím mở. Các gốc activity chưa xử lý có fitsSystemWindows để tránh thanh hệ thống che nội dung.

Build: assembleDebug, assembleDebugAndroidTest và unit tests thành công.
ResponsiveLayoutTest kiểm tra đo bố cục 11 layout ở 320×568, 360×640, 600×960, 568×320 dp và font 100%, 160%, 200%; PASS trên emulator (132 lượt đo bố cục, một bài kiểm thử tổng hợp; không phát hiện cắt chiều cao nội dung ở các text control được kiểm tra).

APK: app/build/outputs/apk/debug/app-debug.apk
Giới hạn xác minh: kiểm thử bố cục đo các view ở cấu hình mô phỏng; chưa phải xác nhận trên tất cả thiết bị vật lý. Máy ảo mở được màn đăng nhập; chưa đăng nhập tài khoản thật để xuất bản ảnh/video hoặc tạo/xóa ghi chú thật. Không đăng nội dung lên tài khoản của người dùng trong quá trình kiểm thử.
