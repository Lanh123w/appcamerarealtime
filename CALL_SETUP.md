# Thiết lập gọi thoại/video với Firebase Spark

Mã đã tích hợp; dịch vụ chưa hoạt động trên Internet cho đến khi hoàn tất các bước dưới.
Không cần VPS, tên miền riêng hoặc nâng Firebase lên Blaze.

## 1. Tạo Cloudflare Free

1. Mở https://dash.cloudflare.com/sign-up, tạo tài khoản và xác minh email.
2. Chọn **Workers & Pages** trong tài khoản. Nếu được hỏi gói, chọn **Workers Free**.
3. Bỏ qua bước mua/thêm tên miền: Worker dùng tên miền có sẵn `workers.dev`.
4. Script bên dưới sẽ mở trình duyệt đăng nhập và triển khai Worker `cmrrealtime-calls`.

Workers Free có giới hạn sử dụng, hiện 100.000 request/ngày. Không chọn Workers Paid.
Nguồn: https://developers.cloudflare.com/workers/platform/limits/

## 2. Tạo TURN credential miễn phí trên Metered

1. Mở https://dashboard.metered.ca/ và đăng ký tài khoản.
2. Vào **TURN Server & SFU**, chọn **Free** nếu có nhiều gói.
3. Mở **Credentials → Create Credential**.
4. Trên credential vừa tạo, chọn **Get credential → Show API Key**.
5. Trong **Developers**, lấy domain ứng dụng, dạng `ten-app.metered.live`.
6. Ghép Get Credential URL:

   `https://ten-app.metered.live/api/v1/turn/credentials?apiKey=API_KEY_CUA_CREDENTIAL`

Đây là **credential API key**, không phải account Secret Key. Script sẽ hỏi URL này bằng ô nhập ẩn.
Không bỏ các URL UDP/TCP/TLS mà Metered trả về. Gói Free dùng endpoint
`standard.relay.metered.ca`; không đổi thành endpoint global của gói trả phí.
Chờ khoảng 2 phút sau khi tạo credential trước khi thử gọi.

Gói Free có quota băng thông; xem quota thực tế trong dashboard. Hết quota thì chuyển tiếp video có thể ngừng.
Không có phương án TURN miễn phí vô hạn được bảo đảm.

Nguồn:
- https://www.metered.ca/docs/turn-server-service/quickstart/
- https://www.metered.ca/docs/turnserver-guides/turnserver-regions/

## 3. Lấy Firebase service account cho máy chủ gửi FCM

1. Mở https://console.firebase.google.com/project/cmrrealtime/settings/serviceaccounts/adminsdk
2. Chọn **Generate new private key** để tải file JSON về máy.
3. Giữ file ngoài thư mục `app`. Chỉ đưa **đường dẫn file** cho script, không dán private key vào chat/APK.
4. Trong **Project settings → Cloud Messaging**, kiểm tra **Firebase Cloud Messaging API (V1)** đã bật.
5. Nếu Worker báo lỗi quyền, vào Google Cloud **IAM & Admin → IAM**, kiểm tra email service account có:
   - **Firebase Cloud Messaging API Admin** (`roles/firebasecloudmessaging.admin`).
   - **Cloud Datastore User** (`roles/datastore.user`), để Worker đọc thiết bị và ghi trạng thái gửi.

File JSON phải có `project_id: cmrrealtime`. Worker dùng OAuth2 và FCM HTTP v1, không dùng legacy server key.
FCM dùng được với Firebase Spark; không triển khai Cloud Functions.

Nguồn:
- https://firebase.google.com/docs/cloud-messaging/send/v1-api
- https://firebase.google.com/docs/projects/iam/roles-predefined-product

## 4. Triển khai và cấu hình app

Mở PowerShell tại thư mục dự án:

```powershell
& .\scripts\Configure-Calls.ps1 -ServiceAccountPath "C:\duong-dan\service-account.json"
```

Script sẽ cài dependency, chạy kiểm thử, mở đăng nhập Cloudflare, deploy Worker,
lưu hai secret trên Cloudflare, hỏi URL `https://...workers.dev`, ghi `CALL_SERVER_URL`
vào `local.properties` và build APK. Không cần giữ máy tính này chạy sau khi deploy.

Nếu PowerShell chặn chạy script, có thể chạy riêng lệnh này:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Configure-Calls.ps1 -ServiceAccountPath "C:\duong-dan\service-account.json"
```

Không đưa file service account hoặc TURN API key vào `BuildConfig`. APK chỉ chứa URL công khai của Worker.
Worker yêu cầu Firebase ID token hợp lệ và kiểm tra người gọi thuộc cuộc trò chuyện.

## 5. Publish Firestore rules

Mở **Firebase Console → Firestore Database → Rules**. Dán toàn bộ nội dung
file `firestore.rules` trong dự án, rồi **Publish**. Giữ bản sao rules đang dùng trước khi thay.

Rules mới cho phép app đăng ký token riêng tại `users/{uid}/callDevices/{installationId}`.
Worker đọc token bằng service account. Token không được đọc/ghi bởi bạn bè.
Các trường chống gửi trùng trong call chỉ Worker được phép ghi.

Nếu đã dùng Firebase CLI:

```powershell
npx --yes --package=firebase-tools firebase login
npx --yes --package=firebase-tools firebase deploy --only firestore:rules --project cmrrealtime
```

## 6. Cài và thử trên hai máy

1. Cài `app/build/outputs/apk/debug/app-debug.apk` mới trên **cả hai máy**.
2. Mở app, đăng nhập hai tài khoản khác nhau; cho phép camera, micro và thông báo.
3. Kiểm tra Firestore có `users/{uid}/callDevices/...` trên cả hai tài khoản.
4. Một máy dùng Wi-Fi, máy kia dùng 4G/5G; thử gọi video và âm thanh hai chiều.
5. Đưa app người nhận về nền hoặc khóa màn hình rồi gọi lại. Kiểm tra thông báo, nhận/từ chối/hủy.
6. Gọi rồi hủy ngay; không được còn thông báo cũ. Cuộc gọi quá 30 giây không được báo lại.

Để xác minh chắc chắn đang dùng TURN, build bản kiểm thử bắt buộc relay:

```powershell
.\gradlew.bat :app:assembleDebug -PCALL_FORCE_RELAY=true
```

Cài bản này trên hai máy và gọi thử. Có hình/tiếng khi bắt buộc relay chứng minh TURN hoạt động.
Sau đó build lại bình thường để ưu tiên kết nối trực tiếp, tiết kiệm quota TURN:

```powershell
.\gradlew.bat :app:assembleDebug
```

Nếu Android không hiện toàn màn hình khi khóa máy, kiểm tra quyền **Full screen notifications / Full screen intents**
cho app trong Settings. FCM không đánh thức app bị **Force stop / Buộc dừng** trong Android Settings;
phải mở app lại. Một số hãng có thêm giới hạn pin/tự khởi động.

## Chẩn đoán

- `/health` trả `{"ok":true}` chỉ xác minh Worker đã deploy, chưa chứng minh TURN hoặc FCM chạy được.
- Android log: `CallBackend`, `CallDevice`, `CallSetup`, `VideoCall`, `CallSDP`.
- Worker log: Cloudflare dashboard → Worker → Observability / Logs hoặc `npm exec wrangler tail` trong `call-server`.
- HTTP 401: đăng nhập lại app / kiểm tra project Firebase.
- HTTP 403: tài khoản không thuộc chat, hoặc chưa publish rules / service account thiếu quyền.
- HTTP 503 trên `/ice`: chưa có TURN secret hoặc nhà cung cấp không truy cập được.
- Worker báo `devices: 0`: máy nhận chưa mở bản app mới hoặc chưa ghi được token do rules.
- Chỉ gọi được cùng Wi-Fi: dùng bản `CALL_FORCE_RELAY=true`, kiểm tra credential và quota Metered.
- Thông báo có nhưng gọi không kết nối: đối chiếu log `ICE state`, SDP và kiểm tra TURN.

## Kiểm thử mã nguồn

```powershell
cd call-server
npm ci
npm test
npm run check
```

Các kiểm thử dùng mô phỏng Google/Firestore/FCM để kiểm tra quyền, hết hạn,
định tuyến đúng thiết bị, chống gửi trùng và hủy thông báo. Cần bước thử hai máy sau triển khai để xác nhận thực tế.
