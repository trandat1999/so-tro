# Sổ Trọ: Phần mềm quản lý nhà trọ cho chủ trọ cá nhân

> Đọc file này đầu mỗi phiên làm việc, sau đó tóm tắt ngắn gọn tiến độ hiện tại (xem mục "Tiến độ") trước khi bắt đầu code.

## 1. Bối cảnh sản phẩm

- **Sản phẩm:** web app (PWA) giúp chủ nhà trọ nhỏ lẻ quản lý phòng, khách thuê, hợp đồng, chốt điện nước, hóa đơn và công nợ.
- **Người dùng chính:** chủ trọ 40-60 tuổi quanh khu công nghiệp Bắc Ninh (Tiên Sơn, VSIP, Yên Phong), sở hữu 5-50 phòng, hiện ghi sổ tay hoặc Excel, dùng điện thoại là chính, không rành công nghệ.
- **Người dùng phụ:** khách thuê trọ (công nhân), chỉ xem hóa đơn qua link công khai, không cần tài khoản.
- **Mục tiêu giai đoạn đầu:** ra MVP nhanh, kiểm chứng có người dùng thật và trả phí. Ưu tiên đơn giản, đúng tiền, dễ dùng hơn là nhiều tính năng.
- **Ngôn ngữ giao diện:** 100% tiếng Việt. Code, tên biến, tên bảng, commit message dùng tiếng Anh.

## 2. Công nghệ

| Thành phần | Lựa chọn |
|---|---|
| Backend | Java 21, Spring Boot 4.2.x, Spring Web, Spring Security (JWT), Spring Data JPA, Bean Validation |
| Database | PostgreSQL + Flyway (mọi thay đổi schema phải qua migration) |
| Frontend | Angular (bản stable mới nhất) + Angular Material hoặc PrimeNG, cấu hình PWA, mobile-first |
| Test | JUnit 5, Mockito, Testcontainers (Postgres) cho backend; Jasmine/Karma hoặc Jest cho frontend |
| Build/Deploy | Maven (hoặc Gradle), Docker, Docker Compose (Nginx + backend + Postgres) trên một VPS nhỏ |
| Khác | MapStruct (tùy chọn) cho mapping DTO, springdoc-openapi cho tài liệu API |

**Kiến trúc: monolith.** Không dùng microservices. Một người phát triển, cần ra nhanh.

## 3. Cấu trúc thư mục

```
so-tro/
├── CLAUDE.md
├── docker-compose.yml
├── backend/          # Spring Boot
├── frontend/         # Angular PWA
└── docs/             # ghi chú nghiệp vụ, quyết định thiết kế
```

- Java package gốc: `vn.sotro`
- Backend tổ chức **theo feature** (không theo layer): `auth`, `property`, `room`, `service`, `tenant`, `contract`, `meter`, `invoice`, `payment`, `dashboard`, `common`. Mỗi feature có controller, service, repository, entity, dto.
- Frontend tổ chức theo feature module/route tương ứng, dùng standalone components và lazy loading.

## 4. Quy ước code (bắt buộc)

1. **Multi-tenant:** mọi bảng nghiệp vụ có cột `owner_id`. Mọi query đọc/ghi đều lọc theo `owner_id` lấy từ JWT của người đăng nhập, không bao giờ nhận `owner_id` từ request body. Phải có test chứng minh chủ A không đọc/sửa/xóa được dữ liệu chủ B.
2. **DTO riêng:** controller không trả entity trực tiếp, không nhận entity làm request body.
3. **Tiền tệ:** dùng `BigDecimal` trong Java và `numeric` trong Postgres. VND không có phần thập phân. Không dùng `double`/`float` cho tiền.
4. **Soft delete** cho contract, invoice, payment (không được mất lịch sử). Các bảng khác xóa mềm hay cứng tùy trường hợp nhưng phải có ràng buộc toàn vẹn.
5. **Validation:** Bean Validation ở DTO, và kiểm tra nghiệp vụ ở service.
6. **Lỗi:** một `@ControllerAdvice` thống nhất, trả về định dạng lỗi JSON cố định (code, message tiếng Việt thân thiện, field errors).
7. **Thời gian:** lưu UTC, hiển thị theo múi giờ Asia/Ho_Chi_Minh. Kỳ tính tiền (`period`) dạng `YYYY-MM`.
8. **Test:** logic tính tiền (hóa đơn, tính theo ngày, kết thúc hợp đồng) phải có unit test đầy đủ. Mỗi feature có integration test cho API chính.
9. **Commit nhỏ**, message rõ ràng bằng tiếng Anh, dạng `feat: ...`, `fix: ...`, `test: ...`, `chore: ...`.
10. **Không log dữ liệu nhạy cảm** (mật khẩu, token, số CCCD).
11. Không thêm thư viện mới nếu không cần; khi thêm phải nói rõ lý do.

## 5. Phạm vi MVP

**Làm trong MVP:**
1. Đăng ký / đăng nhập chủ trọ (bằng số điện thoại + mật khẩu)
2. Quản lý nhà trọ (cơ sở) và phòng
3. Quản lý khách thuê và hợp đồng
4. Chốt chỉ số điện nước hằng tháng
5. Tạo hóa đơn tự động, chia sẻ qua link công khai
6. Ghi nhận thanh toán, theo dõi công nợ
7. Dashboard tổng quan

**Để sau MVP (không làm bây giờ):** nhắc nợ tự động, Zalo ZNS, khách thuê tự đăng nhập, báo cáo thu chi, quản lý sửa chữa, nhiều nhân viên/phân quyền, tích hợp khai báo tạm trú chính thức, bậc thang giá điện, thu phí/gói đăng ký.

## 6. Mô hình dữ liệu

Tất cả bảng nghiệp vụ có `id`, `created_at`, `updated_at` và (trừ `owner`) có `owner_id`.

- **owner**: id, name, phone (unique, dùng đăng nhập), password_hash
- **refresh_token**: id, owner_id, token_hash (SHA-256, unique), expires_at, revoked_at. Hạ tầng đăng nhập, không phải bảng nghiệp vụ
- **property** (cơ sở/dãy trọ): id, owner_id, name, address, bank_name, bank_account, bank_account_name
- **room**: id, owner_id, property_id, code, floor, area, base_price, status (`EMPTY` / `OCCUPIED` / `MAINTENANCE`), note. Unique (property_id, code)
- **service**: id, owner_id, property_id, name, type (`ELECTRIC` / `WATER` / `FIXED` / `PER_PERSON`), unit, unit_price. Ví dụ: điện 3.500đ/kWh, nước 20.000đ/m³ hoặc 100.000đ/người, rác 20.000đ/phòng, wifi, gửi xe
- **room_service_override** (tùy chọn): ghi đè đơn giá dịch vụ cho từng phòng
- **tenant**: id, owner_id, full_name, phone, id_number (CCCD), hometown, birth_year, note
- **contract**: id, owner_id, room_id, start_date, end_date, rent_price, deposit, billing_day, status (`ACTIVE` / `ENDED`), ended_at, deleted_at
- **contract_tenant**: contract_id, tenant_id, is_representative (một phòng có thể nhiều người ở)
- **meter_reading**: id, owner_id, room_id, service_id, period (`YYYY-MM`), previous_value, current_value, is_meter_replaced, created_at. Unique (room_id, service_id, period)
- **invoice**: id, owner_id, contract_id, room_id, period, total_amount, paid_amount, status (`UNPAID` / `PARTIAL` / `PAID`), due_date, public_token (ngẫu nhiên, đủ dài, unique), deleted_at. Unique (contract_id, period)
- **invoice_line**: id, invoice_id, description, quantity, unit_price, amount
- **payment**: id, owner_id, invoice_id, amount, method (`CASH` / `TRANSFER`), paid_at, note, deleted_at

## 7. Nghiệp vụ chi tiết

### 7.1 Chốt điện nước
- Màn hình nhập hàng loạt: mỗi phòng một dòng, tự điền chỉ số cũ từ kỳ trước (hoặc chỉ số đầu khi mới vào ở).
- Cảnh báo nếu chỉ số mới nhỏ hơn chỉ số cũ, trừ khi đánh dấu "thay đồng hồ" (khi đó người dùng nhập chỉ số đầu mới).
- Cảnh báo nếu mức tiêu thụ bất thường so với trung bình vài tháng trước (ví dụ gấp 3 lần), nhưng vẫn cho lưu sau khi xác nhận.
- MVP chỉ dùng **đơn giá phẳng** (ví dụ 3.500đ/kWh). Cho phép ghi đè đơn giá ở từng phòng.

### 7.2 Tạo hóa đơn
- Nút "Tạo hóa đơn tháng này" cho cả cơ sở: với mỗi hợp đồng `ACTIVE`, sinh một hóa đơn gồm tiền phòng, điện, nước, các dịch vụ cố định/theo đầu người, và công nợ kỳ trước còn thiếu (nếu có, ghi thành dòng riêng).
- **Idempotent:** chạy lại không tạo trùng (dựa vào unique contract_id + period). Nếu hóa đơn đã có và chưa thanh toán, cho phép tạo lại/cập nhật khi chỉ số thay đổi; nếu đã có thanh toán thì không ghi đè, báo lỗi rõ ràng.
- Nếu một phòng chưa có chỉ số điện nước của kỳ đó, không tự đoán: trả về danh sách phòng thiếu chỉ số để người dùng bổ sung, hoặc cho tạo hóa đơn không có dòng điện/nước kèm cảnh báo.
- **Tính theo ngày:** khách vào hoặc ra giữa tháng thì tiền phòng tính theo tỷ lệ ngày thực ở trên số ngày của tháng đó. Làm tròn theo quy ước thống nhất (làm tròn đến 1.000đ hoặc 100đ, cấu hình được) và ghi rõ trong code. Đây là chỗ dễ sai nhất, cần unit test kỹ: vào giữa tháng, ra giữa tháng, vào và ra trong cùng tháng, tháng 2, năm nhuận.

### 7.3 Thanh toán và công nợ
- Cho phép trả một phần; một hóa đơn có nhiều lần thanh toán.
- Tự cập nhật `paid_amount` và `status` (`UNPAID` / `PARTIAL` / `PAID`) mỗi khi thêm/xóa mềm payment.
- Không cho tổng thanh toán vượt quá tổng hóa đơn (hoặc cảnh báo rõ nếu cho phép trả dư).
- Công nợ của một phòng = tổng (total_amount - paid_amount) của các hóa đơn chưa thanh toán đủ.

### 7.4 Hợp đồng
- Tạo hợp đồng: chọn phòng (phải đang `EMPTY`), chọn/thêm khách, ngày bắt đầu, giá thuê, tiền cọc, ngày chốt hóa đơn. Phòng chuyển sang `OCCUPIED`.
- Mỗi phòng chỉ có tối đa một hợp đồng `ACTIVE` tại một thời điểm.
- **Kết thúc hợp đồng** (`POST /contracts/{id}/end`): nhận ngày kết thúc, tính hóa đơn cuối (tiền phòng theo ngày, điện nước đến ngày trả), tính tiền cọc hoàn lại = cọc - nợ - chi phí khác, chuyển phòng về `EMPTY`.

### 7.5 Hóa đơn chia sẻ công khai
- Link chỉ đọc theo `public_token` ngẫu nhiên (không dùng id tuần tự).
- Trang hiển thị: thông tin phòng/kỳ, từng khoản, tổng tiền, đã trả/còn nợ, thông tin ngân hàng của chủ trọ và **mã QR chuyển khoản VietQR** với số tiền và nội dung chuyển khoản điền sẵn (ví dụ "TIEN TRO P101 T11-2026"). Hãy kiểm tra cách tạo QR VietQR hiện hành khi triển khai, ưu tiên cách đơn giản, không cần đăng ký phức tạp.
- Endpoint công khai có rate limit, không trả dữ liệu nhạy cảm (không CCCD, không số điện thoại khách).
- MVP: nút "Chia sẻ qua Zalo" dùng Web Share API của điện thoại kèm link hóa đơn. Không tích hợp Zalo ZNS.

### 7.6 Dashboard
- Số phòng trống / đang ở / bảo trì
- Tổng phải thu, đã thu, còn nợ của tháng đang chọn
- Danh sách phòng đang nợ (sắp xếp theo số tiền nợ giảm dần)
- Hợp đồng sắp hết hạn trong 30 ngày

## 8. API (REST, prefix `/api/v1`)

- Auth: `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `GET /auth/me`, `POST /auth/change-password`, `POST /auth/forgot-password`, `POST /auth/reset-password`
- Quản trị (chỉ tài khoản admin, không phải chủ trọ): `POST /admin/login`, `POST /admin/refresh`, `POST /admin/logout`, `GET /admin/me`, `GET /admin/summary`, `GET /admin/owners`, `GET /admin/owners/{id}`, `POST /admin/owners/{id}/password`, `POST /admin/owners/{id}/disable`, `POST /admin/owners/{id}/enable`
- CRUD: `/properties`, `/properties/{id}/rooms`, `/services`, `/tenants`
- Hợp đồng: `/contracts` (CRUD), `POST /contracts/{id}/end`
- Chỉ số: `GET /meter-readings?propertyId=&period=`, `PUT /meter-readings/bulk`
- Hóa đơn: `POST /invoices/generate` (body: propertyId, period), `GET /invoices?propertyId=&status=&period=`, `GET /invoices/{id}`
- Thanh toán: `POST /invoices/{id}/payments`, `DELETE /payments/{id}` (xóa mềm)
- Công khai: `GET /public/invoices/{token}` (không cần đăng nhập, có rate limit)
- Dashboard: `GET /dashboard/summary?propertyId=&period=`

Phân trang cho các danh sách lớn. Tài liệu hóa API bằng OpenAPI.

## 9. Màn hình frontend (mobile-first)

1. Đăng nhập / đăng ký
2. **Dashboard** (trang chủ)
3. **Sơ đồ phòng:** lưới thẻ phòng theo tầng, màu theo trạng thái (trống / đang ở / đang nợ)
4. Chi tiết phòng: khách, hợp đồng, lịch sử hóa đơn
5. Form thêm khách và tạo hợp đồng
6. **Chốt số điện nước:** bảng nhập nhanh, bàn phím số, tự nhảy sang phòng kế tiếp
7. Danh sách hóa đơn (lọc theo tháng, trạng thái), màn hình ghi nhận thanh toán
8. Cài đặt: cơ sở, dịch vụ và đơn giá, thông tin ngân hàng
9. Trang hóa đơn công khai (dành cho khách thuê, rất gọn, tải nhanh)

**Nguyên tắc UI/UX:**
- Chữ to, nút lớn, độ tương phản cao, ít bước; mỗi việc chính không quá 3 lần chạm.
- Tiếng Việt hoàn toàn, thuật ngữ đời thường (ví dụ "tiền nhà", "số điện", "còn nợ").
- Tối ưu cho điện thoại màn hình nhỏ, mạng yếu; hiển thị trạng thái tải và lỗi rõ ràng; định dạng tiền kiểu `1.500.000đ`.
- PWA: có manifest, icon, service worker, cho phép "Thêm vào màn hình chính". Không bắt buộc offline đầy đủ ở MVP.

## 10. Bảo mật và pháp lý

- Mật khẩu băm bằng BCrypt hoặc Argon2. Access token hạn ngắn + refresh token.
- Rate limit cho đăng nhập và endpoint công khai; bật HTTPS; cấu hình CORS chặt; kiểm tra quyền ở mọi endpoint.
- CCCD là dữ liệu cá nhân nhạy cảm: chỉ lưu khi cần, chỉ chủ trọ sở hữu xem được, không đưa vào log và không hiện trên trang công khai. Cân nhắc mã hóa cột ở mức ứng dụng. Có trang Điều khoản sử dụng và Chính sách quyền riêng tư đơn giản (người phát triển sẽ tự xác minh quy định bảo vệ dữ liệu cá nhân hiện hành).
- "Khai báo tạm trú": MVP chỉ **xuất danh sách khách thuê** (Excel/CSV) để chủ trọ tự khai báo. Không tích hợp cổng chính thức.
- Backup Postgres hằng ngày (`pg_dump`) đẩy ra nơi lưu trữ ngoài VPS.

## 11. Lộ trình triển khai theo giai đoạn

Mỗi giai đoạn làm trong một phiên riêng, hoàn tất đủ code + test rồi mới sang giai đoạn tiếp theo. Cuối mỗi giai đoạn, cập nhật mục "Tiến độ" bên dưới.

1. **Khởi tạo dự án:** Spring Boot, Docker Compose (Postgres), Flyway, Angular skeleton + PWA cơ bản, CI cơ bản chạy build và test, README hướng dẫn chạy local.
2. **Auth + multi-tenant:** đăng ký/đăng nhập, JWT, cơ chế lấy `owner_id` từ token, test cô lập dữ liệu giữa các chủ trọ.
3. **Property, room, service:** backend rồi frontend (sơ đồ phòng, cài đặt dịch vụ).
4. **Tenant, contract, kết thúc hợp đồng.**
5. **Meter reading:** nhập hàng loạt, validation, cảnh báo bất thường.
6. **Sinh hóa đơn:** logic tính tiền + unit test cho các ca: phòng vào/ra giữa tháng, trả thiếu kỳ trước, tháng thiếu chỉ số điện, thay đồng hồ, chạy lặp lại (idempotent).
7. **Payment và công nợ.**
8. **Link hóa đơn công khai + VietQR + nút chia sẻ.**
9. **Dashboard, xuất danh sách tạm trú, tinh chỉnh PWA và giao diện mobile.**
10. **Deploy:** Nginx + HTTPS, Docker Compose production, backup tự động, theo dõi lỗi, hướng dẫn vận hành.

## 12. Cách làm việc với Claude Code

- Trước khi code một giai đoạn: tóm tắt kế hoạch (file sẽ tạo/sửa, migration, endpoint) và hỏi lại nếu có điểm mơ hồ về nghiệp vụ.
- Viết test cùng lúc với code, chạy test và đảm bảo pass trước khi báo hoàn thành.
- Không làm thêm tính năng ngoài phạm vi giai đoạn hiện tại. Ghi ý tưởng mới vào `docs/backlog.md`.
- Khi gặp quyết định nghiệp vụ chưa rõ (làm tròn tiền, cách tính ngày, xử lý ngoại lệ), ghi quyết định vào `docs/decisions.md` thay vì tự đoán ngầm.
- Giữ commit nhỏ, mỗi commit một việc.

## 13. Tiến độ

- [x] Giai đoạn 1: Khởi tạo dự án
- [x] Giai đoạn 2: Auth + multi-tenant
- [x] Giai đoạn 3: Property, room, service
- [x] Giai đoạn 4: Tenant, contract
- [x] Giai đoạn 5: Meter reading
- [x] Giai đoạn 6: Sinh hóa đơn
- [x] Giai đoạn 7: Payment, công nợ
- [x] Giai đoạn 8: Hóa đơn công khai + VietQR
- [x] Giai đoạn 9: Dashboard, PWA, tinh chỉnh mobile
- [ ] Giai đoạn 10: Deploy, backup (CI đẩy image GHCR đa kiến trúc; `docker-compose.ghcr.yml` kéo image, Nginx HTTP trên `127.0.0.1:8081`, backup giữ nguyên. Máy đích là Ubuntu LAN 192.168.1.138 cạnh DaysLeft. Còn việc trên GitHub và trên máy: quyền Actions, package private, PAT, điền `.env`. Hướng dẫn: docs/deploy.md)
