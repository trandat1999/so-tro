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
- **Budget bundle:** CSS đầy đủ nặng ~557 kB thô (~51 kB gzip), nên nâng ngưỡng cảnh báo `initial` lên 900 kB (lỗi 1,2 MB). Khi tối ưu ở giai đoạn 9 có thể chuyển sang nạp style theo component.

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
