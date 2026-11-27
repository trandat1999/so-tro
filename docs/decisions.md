# Quyết định thiết kế

Ghi lại các quyết định nghiệp vụ và kỹ thuật, theo quy ước trong CLAUDE.md mục 12.

## Giai đoạn 1: Khởi tạo dự án

### Spring Boot 4.2.0 thay vì 3.x
- **Ngày:** 2026-11-26
- **Quyết định:** dùng Spring Boot 4.2.0 (Java 21, Maven).
- **Lý do:** CLAUDE.md ghi 3.x, nhưng 3.5 là nhánh cũ và Spring Initializr hiện chỉ cung cấp 4.x. Đã cập nhật CLAUDE.md cho khớp.
- **Hệ quả:** starter được tách module (ví dụ `spring-boot-starter-webmvc`, `spring-boot-starter-flyway`, `flyway-database-postgresql`).

### Test runner frontend: Vitest (mặc định của Angular)
- **Quyết định:** dùng Vitest do Angular CLI mới sinh sẵn, không dùng Jasmine/Karma.
- **Lý do:** CLAUDE.md liệt kê Jasmine/Karma hoặc Jest. Vitest là lựa chọn mặc định hiện tại của Angular, API gần với Jest, và không cần cài trình duyệt để test.

### Thư viện UI: ng-zorro-antd (Ant Design cho Angular)
- **Quyết định:** dùng `ng-zorro-antd` 22.2.1 (peer deps khớp Angular 22). Không dùng Angular Material / PrimeNG.
- **Lý do:** theo yêu cầu của chủ dự án. Ant Design có sẵn table, form, modal, input-number... phù hợp các màn hình nhập liệu của chủ trọ.
- **Phụ thuộc trực tiếp thêm:** `date-fns` ^4.4.0 (ng-zorro dùng cho ngày tháng), `@ant-design/icons-angular` ^22.1.1 (icon). `@angular/cdk` chỉ còn là phụ thuộc gián tiếp của ng-zorro.
- **Cấu hình:** locale tiếng Việt qua `provideNzI18n(vi_VN)` + `NZ_DATE_LOCALE` (date-fns `vi`) + `LOCALE_ID 'vi'` trong `app.config.ts`. Icon chỉ đăng ký những icon đang dùng trong `core/ui/app-icons.ts`. CSS nạp bản đầy đủ `ng-zorro-antd.min.css` trong `angular.json`.
- **Budget bundle:** CSS đầy đủ nặng ~557 kB thô (~51 kB gzip), nên nâng ngưỡng cảnh báo `initial` lên 1,2 MB (lỗi 1,5 MB). Khi tối ưu ở giai đoạn 9 có thể chuyển sang nạp style theo component.

### PostgreSQL 17
- **Quyết định:** dùng `postgres:17-alpine` cho cả Docker Compose và Testcontainers.

### Cấu hình dev mặc định trong `application.yml`
- **Quyết định:** giá trị mặc định kết nối DB khớp với `docker-compose.yml` để chạy local nhanh.
- **Hệ quả:** giai đoạn 10 (deploy) phải bắt buộc đặt biến môi trường `DB_PASSWORD` thật, không dùng mặc định.

### Múi giờ
- **Quyết định:** Hibernate và Jackson dùng UTC. Frontend chịu trách nhiệm hiển thị theo Asia/Ho_Chi_Minh.

### Icon PWA: placeholder
- **Trạng thái:** icon trong `frontend/public/icons` là icon mặc định của Angular. Cần thay bằng icon Sổ Trọ trước khi phát hành (giai đoạn 9).

## Giai đoạn 2: Auth + multi-tenant

### JWT dùng thư viện có sẵn của Spring Security
- **Quyết định:** dùng `spring-boot-starter-security-oauth2-resource-server` (Nimbus JOSE bên trong) để phát hành và xác thực JWT HS256, không thêm thư viện JWT riêng (jjwt).
- **Lý do:** quy tắc "không thêm thư viện nếu không cần". Spring Security đã có sẵn encoder và decoder.
- **Cấu hình:** `app.jwt.secret` (tối thiểu 32 byte, ứng dụng không khởi động nếu ngắn hơn), đặt qua biến môi trường `JWT_SECRET`. Giá trị mặc định trong `application.yml` chỉ dùng cho dev, giai đoạn 10 bắt buộc đặt giá trị thật.
- **Claim:** chỉ có `sub` (owner id), `iss`, `iat`, `exp`. Không đưa số điện thoại hay thông tin cá nhân vào token.

### Thời hạn token
- **Access token:** 15 phút. **Refresh token:** 30 ngày. Cả hai cấu hình được trong `application.yml`.

### Refresh token lưu trong database (bảng `refresh_token`)
- **Quyết định:** refresh token là chuỗi ngẫu nhiên 256 bit, chỉ lưu SHA-256 trong database, xoay vòng sau mỗi lần dùng (token cũ bị thu hồi ngay).
- **Lý do:** có thể thu hồi phiên, và lộ database không làm lộ token dùng được.
- **Lưu ý:** bảng này không có trong mô hình dữ liệu ban đầu, đã bổ sung vào CLAUDE.md.

### Đăng ký tự đăng nhập luôn
- **Quyết định:** `POST /auth/register` trả về cặp token, người dùng không phải đăng nhập lại ngay sau khi đăng ký (ít bước hơn cho chủ trọ lớn tuổi).

### Số điện thoại
- **Quyết định:** chuẩn hóa về dạng `0xxxxxxxxx` (10 số): bỏ khoảng trắng, dấu chấm, gạch ngang, đổi `+84` thành `0`. Một người chỉ có một tài khoản dù nhập kiểu nào.
- **Phạm vi:** chấp nhận mọi số 10 chữ số bắt đầu bằng 0 (cả số bàn), chưa kiểm tra đầu số nhà mạng.

### Mật khẩu
- **Quyết định:** 8 đến 72 ký tự (BCrypt chỉ xử lý 72 byte đầu). Chưa bắt buộc chữ hoa, số hay ký tự đặc biệt để chủ trọ dễ nhớ.

### Thông báo lỗi đăng nhập
- **Quyết định:** sai mật khẩu và số điện thoại không tồn tại trả cùng một thông báo, và luôn so sánh BCrypt với hash giả khi không tìm thấy tài khoản, để không lộ số điện thoại nào đã đăng ký (kể cả qua thời gian phản hồi).

### `GET /auth/me`
- **Quyết định:** thêm endpoint này (không có trong danh sách API ban đầu) để frontend lấy thông tin chủ trọ đang đăng nhập, đồng thời là điểm kiểm chứng `owner_id` chỉ lấy từ token.

### Phạm vi test cô lập dữ liệu ở giai đoạn 2
- **Quyết định:** hiện mới có dữ liệu của chủ trọ nên test cô lập chứng minh cơ chế: `owner_id` chỉ lấy từ JWT, bỏ qua mọi `ownerId` trong query hoặc body, token giả hay hết hạn bị từ chối.
- **Việc tiếp theo:** từ giai đoạn 3, mỗi feature có bảng nghiệp vụ phải có test chủ A không đọc/sửa/xóa được dữ liệu chủ B.

### Chưa làm ở giai đoạn 2 (đã ghi vào `docs/backlog.md`)
- Rate limit cho đăng nhập (CLAUDE.md mục 10), cần làm chung với rate limit cho endpoint công khai trước khi deploy.
- Phát hiện dùng lại refresh token đã thu hồi, đăng xuất phía server, dọn token hết hạn.

## Giai đoạn 3: Property, room, service

### Backend
- **Xóa cơ sở:** bị chặn (409 `PROPERTY_HAS_ROOMS`) khi còn phòng; dịch vụ của cơ sở bị xóa theo. Hai feature không phụ thuộc vòng: `room` đăng ký `PropertyDeletionGuard`, `property` chỉ gọi guard.
- **Dịch vụ mặc định:** tạo cơ sở xong tự thêm điện 3.500đ/kWh và nước 20.000đ/m³ (qua `PropertyCreatedEvent`). Mỗi cơ sở tối đa một dịch vụ điện và một dịch vụ nước.
- **Trạng thái phòng:** chủ trọ chỉ tự đặt `EMPTY`/`MAINTENANCE`. `OCCUPIED` do hợp đồng quyết định (giai đoạn 4); phòng đang ở không đổi trạng thái và không xóa được (409 `ROOM_OCCUPIED`).
- **Cô lập dữ liệu:** tài nguyên của chủ khác trả 404 (không lộ là có tồn tại). Khóa ngoại ghép (`property_id`, `owner_id`) ở mức DB để không thể gắn phòng/dịch vụ vào cơ sở của chủ khác.
- **Hoãn lại:** `room_service_override` (ghi đè đơn giá theo phòng) để đến giai đoạn cần dùng (chốt điện nước/hóa đơn).

### Frontend
- **Làm cả màn hình đăng nhập/đăng ký ngay giai đoạn 3** (phạm vi gốc ghi ở giai đoạn 2) vì không có chúng thì không thể dùng thử các màn hình cơ sở/phòng/dịch vụ.
- **Lưu token trong `localStorage`** (access + refresh) để giữ đăng nhập trên điện thoại. **Rủi ro:** mã XSS đọc được `localStorage` và lấy được token. Giảm thiểu: Angular tự escape dữ liệu, không dùng `innerHTML` với dữ liệu người dùng, access token ngắn hạn (15 phút), refresh token xoay vòng. Cách an toàn hơn là cookie `HttpOnly` + chống CSRF; cân nhắc khi deploy (giai đoạn 10) nếu cần.
- **Refresh token chỉ một lần, không lặp:** khi gặp 401, interceptor gọi refresh một lần (mọi yêu cầu đồng thời dùng chung một lần refresh vì backend xoay vòng token), gửi lại yêu cầu đúng một lần; nếu vẫn 401 hoặc refresh bị từ chối (4xx) thì đăng xuất và quay về trang đăng nhập. Mất mạng khi refresh thì không đăng xuất.
- **Hiển thị lỗi:** `errorInterceptor` hiện thông báo tiếng Việt (message của backend) cho mọi lỗi API, trừ lỗi kiểm tra dữ liệu có `fieldErrors`, những lỗi này hiện ngay cạnh ô nhập (`applyServerErrors`).
- **Không hard-code địa chỉ backend:** mọi lời gọi dùng đường dẫn tương đối `/api/v1`; khi dev `proxy.conf.json` chuyển `/api` sang `http://localhost:8080`, khi deploy Nginx làm việc này.
- **Điều hướng:** menu dưới cùng gồm "Phòng" và "Cài đặt". Cơ sở đang chọn nằm trên thanh trên và được nhớ lại. Quản lý cơ sở (kèm thông tin ngân hàng) và dịch vụ/đơn giá đều nằm trong "Cài đặt".
- **Danh sách một trang:** cơ sở và phòng nạp một lần với `size=200` (tối đa backend cho phép); chủ trọ nhỏ có 5-50 phòng nên chưa cần phân trang trên giao diện.
- **Dịch vụ thêm tay:** chỉ cho thêm loại "cố định theo phòng" và "theo đầu người"; điện và nước đã có sẵn, chỉ sửa giá (vẫn xóa được theo backend).
- **Tiền:** một hàm/pipe dùng chung `formatVnd`/`vnd` (`1.500.000đ`) và `vndInputFormatter/Parser` cho ô nhập tiền, đặt trong `shared/money`.
- **Không thêm thư viện mới** ngoài ng-zorro-antd, date-fns, icons đã có.
- **Chưa làm:** trạng thái "đang nợ" trên sơ đồ phòng (giai đoạn 7), danh sách nhiều trang trên giao diện, đăng xuất phía server (đã có trong backlog).
