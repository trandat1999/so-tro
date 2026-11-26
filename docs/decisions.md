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

### Thư viện UI: chưa chọn, để sang giai đoạn 3
- **Quyết định:** chưa thêm Angular Material hay PrimeNG ở giai đoạn 1.
- **Lý do:** quy tắc "không thêm thư viện nếu không cần". Giai đoạn 1 chỉ cần skeleton. Sẽ chọn khi làm màn hình đầu tiên (giai đoạn 3).

### PostgreSQL 17
- **Quyết định:** dùng `postgres:17-alpine` cho cả Docker Compose và Testcontainers.

### Cấu hình dev mặc định trong `application.yml`
- **Quyết định:** giá trị mặc định kết nối DB khớp với `docker-compose.yml` để chạy local nhanh.
- **Hệ quả:** giai đoạn 10 (deploy) phải bắt buộc đặt biến môi trường `DB_PASSWORD` thật, không dùng mặc định.

### Múi giờ
- **Quyết định:** Hibernate và Jackson dùng UTC. Frontend chịu trách nhiệm hiển thị theo Asia/Ho_Chi_Minh.

### Icon PWA: placeholder
- **Trạng thái:** icon trong `frontend/public/icons` là icon mặc định của Angular. Cần thay bằng icon Sổ Trọ trước khi phát hành (giai đoạn 9).
