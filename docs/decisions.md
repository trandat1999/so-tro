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
- **Budget bundle:** CSS đầy đủ nặng ~557 kB thô (~51 kB gzip), nên nâng ngưỡng cảnh báo `initial` lên 1,3 MB (lỗi 1,6 MB). Bundle hiện ~1,23 MB, phần tăng chủ yếu do modal và drag-drop của ng-zorro. Khi tối ưu ở giai đoạn 9 có thể chuyển sang nạp style theo component.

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

## Giai đoạn 4: Tenant, contract, kết thúc hợp đồng

### Mã hóa CCCD ở mức ứng dụng
- **Quyết định:** cột `tenant.id_number` mã hóa AES-256-GCM qua `EncryptedStringConverter` (JPA converter, Spring-managed). Khóa 256 bit suy ra bằng SHA-256 từ `CRYPTO_KEY` (tối thiểu 32 ký tự). Đầu ra là Base64 của IV 12 byte + ciphertext + tag. Dùng JDK thuần, không thêm thư viện.
- **Hệ quả:** đổi `CRYPTO_KEY` sau khi đã có dữ liệu thì không đọc được CCCD cũ. Trước deploy phải đặt khóa thật và lưu an toàn. Cần công cụ xoay khóa (ghi trong backlog).
- **Hiển thị:** API chỉ trả `idNumberMasked` (4 số cuối). Log và trang công khai không bao giờ có CCCD. Test kiểm tra giá trị trong DB không chứa số gốc.
- **Cập nhật:** trường `idNumber` vắng mặt hoặc `null` = giữ nguyên, chuỗi rỗng = xóa, số mới = thay thế (phải đủ 9 hoặc 12 chữ số).

### Khách thuê
- **Số điện thoại** không bắt buộc và không unique (nhiều người có thể dùng chung số của người nhà). Chuẩn hóa như đăng nhập.
- **Xóa khách:** bị chặn (409 `TENANT_HAS_CONTRACTS`) nếu khách đã từng nằm trong bất kỳ hợp đồng nào, kể cả hợp đồng đã hủy, để giữ lịch sử. Cơ chế: `TenantDeletionGuard`, `contract` đăng ký.

### Hợp đồng
- **Một phòng một hợp đồng đang hiệu lực:** kiểm tra ở service (409 `CONTRACT_ALREADY_ACTIVE`) và có partial unique index `WHERE status = 'ACTIVE' AND deleted_at IS NULL` ở DB.
- **Một khách một hợp đồng đang hiệu lực:** kiểm tra ở service (409 `TENANT_ALREADY_IN_CONTRACT`). Chưa có ràng buộc DB vì một khách có thể thuê nhiều phòng theo thời gian.
- **Người đại diện:** đúng một người trong mỗi hợp đồng (partial unique index `is_representative`), và phải nằm trong danh sách khách.
- **Phòng phải trống để cho thuê:** tạo hợp đồng chuyển phòng sang `OCCUPIED` (qua `RoomService.occupy`). Phòng bảo trì không cho thuê (409 `ROOM_NOT_EMPTY`).
- **Sửa hợp đồng đang hiệu lực:** được đổi giá thuê, cọc, ngày chốt và danh sách khách. Không đổi phòng và ngày bắt đầu. Hợp đồng đã kết thúc không sửa được (409 `CONTRACT_NOT_ACTIVE`).
- **Cập nhật người thuê:** xóa các liên kết cũ, flush, rồi chèn lại. Không cập nhật tại chỗ, vì chỉ mục "một người đại diện" sẽ xung đột nếu đổi người đại diện trong cùng lần flush.
- **Hủy hợp đồng (`DELETE`):** xóa mềm (`deleted_at`). Nếu đang hiệu lực thì trả phòng về trống. Dùng để sửa nhầm, không phải kết thúc bình thường. Từ giai đoạn 6, hợp đồng đã có hóa đơn sẽ không được hủy.
- **Phòng đã từng có hợp đồng** không xóa được (409 `ROOM_HAS_CONTRACTS`), cơ chế `RoomDeletionGuard`.

### Tiền phòng tháng trả theo ngày (`RentProration`)
- **Công thức:** số ngày ở trong tháng trả = từ max(ngày bắt đầu, ngày 1 của tháng) đến ngày trả, tính cả hai đầu. Tiền = giá thuê × số ngày ở / số ngày thực của tháng đó (tháng 2 có 28 hoặc 29 ngày).
- **Làm tròn:** đến 1.000đ, nửa lên (`ROUNDING_UNIT`). Ở đủ cả tháng thì trả đúng giá thuê, không làm tròn.
- **Chỉ áp dụng cho tháng trả phòng.** Các tháng trước đã được tính theo hóa đơn tháng (giai đoạn 6).
- **Cần xác nhận với chủ dự án:** làm tròn đến 1.000đ có đúng ý không (CLAUDE.md để ngỏ, chọn 1.000đ là mặc định an toàn).

### Quyết toán khi trả phòng (`SettlementResponse`)
- **Công thức hiện tại:** hoàn lại = tiền cọc - tiền phòng tháng trả (theo ngày) - chi phí khác. Âm nghĩa là khách còn phải trả thêm.
- **Chưa có:** điện nước cuối kỳ và công nợ kỳ trước. Hai khoản này sẽ được cộng vào khi có hóa đơn (giai đoạn 6-7). API đã ghi rõ trong tài liệu, frontend hiển thị ghi chú tương ứng.
- **Cần xác nhận với chủ dự án:** tiền phòng tháng trả có luôn trừ vào cọc không (cách hiện tại), hay tạo thành hóa đơn riêng để khách trả khi trả phòng. Ảnh hưởng đến luồng giai đoạn 6-7.
- **Xem trước không ghi dữ liệu:** `GET /contracts/{id}/settlement` dùng cùng hàm `settle` với `POST /contracts/{id}/end`, nên hai bên luôn khớp nhau.

### Trạng thái phòng và giới hạn của `RoomService`
- Thêm `requireOwned`, `findOwnedByIds`, `occupy`, `vacate` để feature hợp đồng đổi trạng thái phòng qua service của `room`, không ghi trực tiếp vào bảng.

### Chưa làm ở giai đoạn 4 (ghi vào `docs/backlog.md`)
- Xoay khóa mã hóa CCCD, đổi `CRYPTO_KEY` an toàn.
- Lịch sử thay đổi giá thuê và danh sách khách của hợp đồng (hiện chỉ có giá trị hiện tại).
- Cảnh báo hợp đồng sắp hết hạn: thuộc dashboard giai đoạn 9.
- Xuất danh sách khách thuê để khai báo tạm trú: giai đoạn 9.

## Giai đoạn 5: Chốt chỉ số điện nước

### Phạm vi dữ liệu
- **Bảng `meter_reading`:** mỗi cặp (phòng, dịch vụ điện/nước, kỳ) một dòng, ràng buộc unique như CLAUDE.md. Khóa ngoại ghép tới `room` và `service` để không gắn chỉ số của chủ này vào phòng/dịch vụ của chủ khác.
- **Số lẻ:** `numeric(12,2)`. Đồng hồ nước thường có số lẻ (ví dụ 20,75 m³). Tiền sẽ làm tròn đến đồng khi tính hóa đơn (giai đoạn 6).
- **Kỳ:** `YYYY-MM`. "Hiện tại" tính theo múi giờ Asia/Ho_Chi_Minh, nên chốt được tháng mới ngay từ 0h sáng giờ Việt Nam. Không chốt kỳ trong tương lai (`PERIOD_IN_FUTURE`).

### Chỉ số đầu kỳ
- **Quyết định:** chỉ số đầu kỳ luôn lấy từ chỉ số cuối của kỳ trước (gần nhất trước kỳ đang chốt). Chủ trọ không sửa tay được, tránh lệch số giữa các kỳ.
- **Khi chưa có kỳ trước** (khách mới vào ở hoặc chưa từng chốt): phải nhập chỉ số đầu. Thiếu thì báo lỗi ở đúng ô.

### Thay đồng hồ
- **Cách ghi:** đánh dấu "thay đồng hồ", nhập thêm chỉ số cuối của đồng hồ cũ và chỉ số đầu của đồng hồ mới (thường là 0).
- **Tiêu thụ:** (chỉ số cuối cũ - chỉ số đầu kỳ) + (chỉ số cuối mới - chỉ số đầu mới). Ràng buộc: chỉ số cuối cũ không nhỏ hơn chỉ số đầu kỳ, chỉ số đầu mới không lớn hơn chỉ số cuối kỳ.
- **Hệ quả:** thêm hai cột nullable `old_meter_final_value` và `new_meter_start_value` (ràng buộc CHECK bắt buộc có đủ cặp khi thay đồng hồ). CLAUDE.md chưa có hai cột này, đã ghi nhận ở đây.

### Lỗi cứng và cảnh báo (điểm lệch so với CLAUDE.md, cần xác nhận)
- **Chỉ số giảm mà không đánh dấu thay đồng hồ: lỗi cứng, không cho lưu, không có nút "xác nhận".** CLAUDE.md ghi là "cảnh báo", nhưng tiêu thụ âm sẽ làm hóa đơn âm nếu lưu. Chỉ có thể sửa bằng cách đánh dấu thay đồng hồ hoặc sửa số nhập sai.
- **Tiêu thụ bất thường: cảnh báo, cần xác nhận.** Lớn hơn 3 lần trung bình của tối đa 3 kỳ gần nhất thì không lưu ngay. API trả HTTP 409 kèm `warnings` và không ghi gì. Gửi lại cùng dữ liệu với `confirmWarnings: true` để lưu. Không có lịch sử, hoặc trung bình bằng 0 (phòng để trống nhiều kỳ), thì không cảnh báo.
- **Ngưỡng 3 lần** là giá trị mặc định (`UsageAnomaly.FACTOR`), chưa cấu hình được. Điều chỉnh sau khi có dữ liệu thật.

### Kỳ cũ và kỳ sau
- **Không sửa kỳ cũ khi đã có chỉ số kỳ sau** của cùng phòng và dịch vụ. Lý do: chỉ số đầu của kỳ sau lấy từ kỳ cũ, sửa kỳ cũ sẽ làm lệch cả chuỗi.
- **Hệ quả:** nếu nhập sai kỳ gần nhất, sửa được (vì chưa có kỳ sau). Nếu nhập sai kỳ cũ, phải làm thủ công hoặc mở rộng tính năng sau này (ghi trong backlog).

### Bảng chốt
- **Hiển thị:** mọi phòng của cơ sở, kể cả phòng trống (phòng bảo trì hoặc vừa trả vẫn có thể cần chốt chỉ số cuối). Mỗi dịch vụ điện, nước một ô.
- **Gợi ý:** ô chỉ số đầu được điền sẵn từ kỳ trước (`previousAutoFilled`). Khi đã có dòng đã chốt của kỳ đó thì hiện đúng giá trị đã lưu.
- **Lưu:** một lần cho cả bảng (`PUT /meter-readings/bulk`), trong một giao dịch. Lỗi nằm ở dòng nào thì báo ở dòng đó (`fieldErrors` với đường dẫn `items[i].trường`).

### Ràng buộc đi kèm
- **Phòng có chỉ số không xóa được** (409 `ROOM_HAS_METER_READINGS`). **Dịch vụ điện/nước có chỉ số không xóa được** (409 `SERVICE_HAS_METER_READINGS`). Cơ chế `RoomDeletionGuard`, `ServiceDeletionGuard`.
- **Lỗi nghiệp vụ nhiều trường:** `BusinessException` nhận danh sách `FieldError`, nên một lần lưu có thể báo lỗi của nhiều dòng cùng lúc.

### Chưa làm (ghi vào `docs/backlog.md`)
- Khóa chỉ số sau khi đã lập hóa đơn: sẽ quyết định ở giai đoạn 6.
- Sửa chỉ số kỳ cũ có kéo theo các kỳ sau: chưa làm.
- Đơn giá riêng theo phòng (`room_service_override`): chưa làm, chuyển sang giai đoạn 6 khi tính tiền.

## Giai đoạn 6: Sinh hóa đơn

### Cấu trúc hóa đơn
- **Một hóa đơn cho mỗi hợp đồng mỗi kỳ** (unique contract_id + period). Hóa đơn gồm dòng `RENT` (tiền phòng), `ELECTRIC` và `WATER` (theo số tiêu thụ × đơn giá), `FIXED` (phí cố định như rác, wifi), `PER_PERSON` (theo số người ở), và `DEBT` (công nợ kỳ trước).
- **Tiền phòng theo ngày:** dùng `RentProration` của giai đoạn 4. Hợp đồng vào giữa tháng hoặc kết thúc giữa tháng thì tính theo ngày ở thực tế.
- **Hạn thanh toán (`due_date`):** ngày chốt hóa đơn (`billing_day`) của tháng sau. Ví dụ hóa đơn tháng 2, chốt ngày 5, thì hạn là 5/3.
- **Ngày kết thúc kỳ (`billed_to`):** cuối tháng, hoặc ngày trả phòng nếu hợp đồng kết thúc trong tháng.

### Chạy lại không tạo trùng
- `POST /invoices/generate` theo kỳ cho cả cơ sở. Chạy lại: hóa đơn chưa có thanh toán được tính lại theo chỉ số mới nhất (`updated`). Hóa đơn đã có thanh toán giữ nguyên và báo trong `skippedPaid`.

### Thiếu chỉ số điện nước
- **Mặc định chặn:** nếu có phòng chưa chốt chỉ số điện/nước của kỳ, trả 409 `MISSING_METER_READINGS` kèm danh sách phòng, không tạo hóa đơn nào. Không tự đoán tiêu thụ.
- **Tạo tạm (`allowMissingMeters: true`):** vẫn lập hóa đơn nhưng không có dòng điện/nước của phòng thiếu, và trả cảnh báo trong `meterWarnings`. Chốt chỉ số rồi chạy lại sẽ cập nhật hóa đơn chưa thanh toán.

### Chuyển công nợ (quyết định của chủ dự án)
- **Cách làm:** công nợ kỳ trước được chuyển sang dòng `DEBT` của hóa đơn kỳ mới, bằng đúng số còn thiếu của hóa đơn ngay trước đó. Hóa đơn ngay trước đó gồm cả chuỗi nợ trước nó, nên chỉ lấy một hóa đơn, không cộng dồn các hóa đơn cũ hơn.
- **Hóa đơn cũ đã chuyển nợ** (đã có hóa đơn kỳ sau của cùng hợp đồng):
  - Không thu thêm được. `POST /invoices/{id}/payments` và `DELETE /payments/{id}` trả 409 `INVOICE_CARRIED_OVER`. Mọi thao tác thu tiền thực hiện trên hóa đơn kỳ sau.
  - Không lập lại kỳ cũ. `generate` bỏ qua hợp đồng này và báo trong `skippedLaterPeriod`. Lý do: sửa kỳ cũ sẽ làm lệch dòng `DEBT` của kỳ sau.
- **Lý do chọn cách này:** tránh hai lỗi. Lỗi thứ nhất là cộng trùng nợ (kỳ cũ và dòng `DEBT` của kỳ mới cùng được tính). Lỗi thứ hai là dòng `DEBT` bị lệch khi thu tiền kỳ cũ sau khi kỳ mới đã lập.
- **Đã phát hiện và sửa:** bản đầu tính công nợ bằng tổng mọi hóa đơn chưa trả, làm khoản 3.255.000đ bị tính hai lần (test `carriedDebtIsCountedOnceAndOldInvoiceStopsTakingPayments` kiểm tra điều này).

### Công nợ phòng
- `GET /invoices/debts?propertyId=` chỉ cộng số còn thiếu của hóa đơn **mới nhất** của mỗi hợp đồng, vì hóa đơn đó đã gồm nợ trước. Sắp theo số nợ giảm dần, chỉ liệt kê phòng đang nợ.

### Hợp đồng đã có hóa đơn
- Không xóa được (409 `CONTRACT_HAS_INVOICES`). Hủy hợp đồng chỉ dùng khi nhập nhầm, và không được khi đã có hóa đơn.

### Chưa làm (ghi vào `docs/backlog.md`)
- Đơn giá riêng theo phòng (`room_service_override`). Đã làm sau, xem mục "Đơn giá dịch vụ theo phòng".
- Khóa chỉ số sau khi đã lập hóa đơn.
- Giao diện cho hóa đơn cũ đã chuyển nợ (hiển thị "đã chuyển sang kỳ sau" thay vì "còn nợ"). Làm ở giai đoạn 7 (frontend) và 8 (trang công khai).

## Giai đoạn 7: Thanh toán và công nợ

### Thu tiền
- Một hóa đơn có nhiều lần thu (bảng `payment`). Mỗi lần: số tiền (VND nguyên, lớn hơn 0), hình thức (`CASH` hoặc `TRANSFER`), thời điểm thu (mặc định bây giờ), ghi chú tùy chọn.
- **Không thu vượt số còn nợ:** 409 `PAYMENT_EXCEEDS_DEBT`. Không cho trả dư, để tránh tiền dư không có chỗ ghi nhận.
- **Khóa hóa đơn** (`PESSIMISTIC_WRITE`) trong lúc thu và hủy thu, để hai thao tác đồng thời không cùng vượt số nợ.

### Trạng thái hóa đơn
- `paid_amount` và `status` được tính lại từ tổng các lần thu còn hiệu lực, sau mỗi lần thêm hoặc xóa. Không cộng dồn tay, tránh lệch.
- `UNPAID` khi chưa thu đồng nào, `PARTIAL` khi thu một phần, `PAID` khi đã thu đủ.

### Xóa thu tiền
- Xóa mềm (`deleted_at`). Lịch sử thu vẫn còn trong DB nhưng bị ẩn khỏi mọi truy vấn. Xóa lần thứ hai trả 404.
- Chỉ xóa được ở hóa đơn mới nhất của hợp đồng (xem mục chuyển nợ giai đoạn 6).

### Quyền truy cập
- Thu, xem và hủy thu đều kiểm tra hóa đơn thuộc chủ đang đăng nhập. Chủ khác nhận 404.

### Trừ cọc khi trả phòng
- **Vấn đề đã sửa:** trước đây quyết toán trừ cọc khi tính tiền hoàn lại, nhưng hóa đơn cuối vẫn chưa thu, nên công nợ phòng còn hiện số đó (tính trùng).
- **Cách làm:** khi kết thúc hợp đồng, phần cọc trừ vào hóa đơn cuối = `min(tiền cọc, số phải thu của hóa đơn cuối)`. Phần này được ghi thành một khoản thu hình thức `DEPOSIT` ("Trừ cọc khi trả phòng") trên hóa đơn cuối, trong cùng giao dịch kết thúc.
- **Tiền hoàn lại** = tiền cọc - phần đã trừ vào hóa đơn - chi phí khác. Âm nghĩa là khách còn phải trả thêm.
- **Cọc không đủ:** phần hóa đơn còn lại vẫn là công nợ phòng (thu như bình thường). Tiền hoàn lại lúc này bằng 0 trừ chi phí khác. Tổng tiền khách phải trả không bị tính trùng.
- **Quy tắc đi kèm:** người dùng không ghi tay được `DEPOSIT` (400 `INVALID_METHOD`), không xóa được khoản trừ cọc (409 `DEPOSIT_NOT_DELETABLE`). Migration `V11` thêm giá trị `DEPOSIT` vào ràng buộc.
- **Ý nghĩa các trường quyết toán:** `outstandingAmount` là số phải thu của hóa đơn cuối trước khi trừ cọc. `depositApplied` là phần cọc đã trừ. Số còn nợ thật sau cọc đọc ở công nợ phòng.

### Chưa làm (ghi vào `docs/backlog.md`)
- Giao diện hiển thị khoản "trừ cọc" và khoản nợ còn lại khi cọc không đủ (làm cùng giao diện giai đoạn 7).

## Giao diện giai đoạn 5-7

- **Kỳ mặc định:** tháng hiện tại theo Asia/Ho_Chi_Minh. Kỳ tương lai bị chặn (PERIOD_IN_FUTURE), nút chọn tháng sau bị khóa ở tháng hiện tại.
- **Thời điểm thu:** mặc định là lúc bấm lưu. Chỉ gửi paidAt khi người dùng đổi giờ, và không cho chọn ngày tương lai.
- **Hóa đơn cần thu của phòng:** công nợ kỳ trước đã gộp vào hóa đơn kỳ sau, nên nút "Thu tiền" luôn dẫn tới hóa đơn chưa thu có kỳ mới nhất (kỳ bằng nhau thì lấy id lớn nhất).
- **Thu quá số còn nợ:** bị chặn cả ở giao diện lẫn backend. Không cho trả dư.
- **Khoản trừ cọc (DEPOSIT):** do hệ thống ghi khi trả phòng, giao diện hiển thị "Trừ cọc khi trả phòng" và không có nút xóa.
- **Chốt số điện nước:** Enter chuyển sang ô kế tiếp. Lỗi cứng (chỉ số giảm, không đánh dấu thay đồng hồ) hiện ngay tại dòng. Cảnh báo bất thường mở hộp xác nhận rồi gửi lại với confirmWarnings.
- **Trang công nợ /cong-no:** danh sách phòng nợ, nợ nhiều nhất trước, có tổng. Mỗi dòng dẫn tới hóa đơn cần thu.

## Giai đoạn 8-9 và bảo mật (backend)

### Lọc hóa đơn và cờ chuyển nợ
- `GET /invoices` thêm `openOnly=true` (chỉ UNPAID hoặc PARTIAL, kết hợp AND với `status` nếu có) và `roomId` (phòng phải thuộc chủ trọ và nằm trong `propertyId`, nếu không 404 `ROOM_NOT_FOUND`).
- `carriedOver`/`carriedToPeriod` tính bằng một truy vấn (`min(period)` lớn hơn kỳ hiện tại của cùng hợp đồng), không tính ở controller. Có trong chi tiết hóa đơn của chủ trọ và trang công khai.
- Hóa đơn bật `@SQLRestriction("deleted_at IS NULL")` như hợp đồng và thanh toán, để hóa đơn xóa mềm biến mất khỏi mọi truy vấn (danh sách, công nợ, dashboard, trang công khai).

### Ngày dự kiến hết hạn hợp đồng
- Cột mới `contract.planned_end_date` (nullable, migration V12, có ràng buộc `>= start_date`). Không dùng lại `end_date`: `end_date` là ngày trả phòng thực tế do thao tác kết thúc hợp đồng đặt và dùng để tính tiền.
- Nhập khi tạo hoặc sửa hợp đồng đang hiệu lực (gửi `null` để xóa). Nhỏ hơn `startDate` thì 400 `INVALID_PLANNED_END_DATE`.

### Dashboard
- Một endpoint `GET /dashboard/summary?propertyId=&period=` theo từng cơ sở. Kỳ mặc định là tháng hiện tại (Asia/Ho_Chi_Minh).
- `billedTotal`, `paidTotal`, `outstandingTotal` là tổng trên các hóa đơn của kỳ (không tính xóa mềm). Vì hóa đơn kỳ sau đã mang dòng `DEBT` của kỳ trước, `billedTotal` của một kỳ có thể gồm nợ cũ. `outstandingTotal` = `billedTotal` - `paidTotal` của kỳ đó, khác với tổng công nợ thật trong `debtRooms`.
- `debtRooms` gọi thẳng `InvoiceService.debts` (hóa đơn mới nhất mỗi hợp đồng), không có bản sao logic.
- Hợp đồng sắp hết hạn: `ACTIVE` và `plannedEndDate` từ hôm nay đến hôm nay + 30 ngày, tính cả hai đầu (theo ngày Việt Nam), sắp theo ngày tăng dần. Hợp đồng không nhập ngày dự kiến thì không xuất hiện.

### Xuất danh sách tạm trú
- `GET /tenants/export?propertyId=&delimiter=`: mọi khách (không chỉ người đại diện) thuộc hợp đồng `ACTIVE` của cơ sở. Dấu phân cách mặc định `;`, chỉ nhận `;` hoặc `,` (400 `INVALID_DELIMITER`).
- CSV UTF-8 có BOM, xuống dòng CRLF, ngày dạng `dd/MM/yyyy`. Số CCCD và số điện thoại xuất đầy đủ vì là dữ liệu của chính chủ trọ; không ghi vào log. Phản hồi `Cache-Control: no-store`.
- Chống chèn công thức: ô bắt đầu bằng `=`, `+`, `-`, `@` được thêm dấu nháy đơn đứng đầu. Hệ quả: số điện thoại ghi dạng `+84...` sẽ có dấu `'` đứng đầu.
- **Hạn chế đã biết:** Excel mở thẳng file CSV sẽ bỏ số 0 đầu của số điện thoại và CCCD (ví dụ `0912345678` thành `912345678`). Cách tránh hiện tại: dùng "Data > From Text/CSV" và đặt cột là Text. Có thể xử lý sau bằng cách xuất `.xlsx` (cần thêm thư viện, chưa làm).

### Trang hóa đơn công khai và VietQR
- `GET /public/invoices/{token}` cho phép ẩn danh (chỉ phương thức GET). Quyền truy cập là biết `public_token` (192 bit ngẫu nhiên). Đây là chỗ duy nhất đọc dữ liệu không lọc theo `owner_id` từ JWT; phòng, cơ sở, thanh toán được tra theo chủ của chính hóa đơn đó.
- Không trả: tên, số điện thoại, CCCD của khách, số điện thoại chủ trọ, ghi chú thanh toán, mọi id nội bộ. Test kiểm tra đúng tập tên trường.
- Hóa đơn đã chuyển nợ (`carriedOver`) vẫn hiện `outstandingAmount` của chính hóa đơn đó nhưng `qrImageUrl` là null: tiền phải thu ở hóa đơn kỳ sau.
- Phản hồi có `X-Robots-Tag: noindex, nofollow`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store` vì URL chứa token bí mật.
- **VietQR:** dùng Quick Link `https://img.vietqr.io/image/<BIN>-<SỐ TÀI KHOẢN>-compact2.png?amount=&addInfo=&accountName=` (không cần đăng ký). Số tiền là số còn phải thu. Chỉ tạo QR khi còn nợ, hóa đơn chưa chuyển nợ, cơ sở có tên ngân hàng và số tài khoản (chữ và số), và nhận ra được ngân hàng.
- **Đổi tên ngân hàng sang BIN:** `property.bank_name` là chữ gõ tay nên dùng bảng alias trong `VietQrBanks` (bỏ dấu, chữ thường, khớp theo cụm từ nguyên vẹn, alias dài nhất thắng, hòa giữa các BIN khác nhau thì bỏ). Mã BIN đối chiếu với `https://api.vietqr.io/v2/banks` ngày 27/11/2026. Không nhận ra thì `qrImageUrl` là null, trang vẫn hiện số tài khoản và nội dung chuyển khoản. **Backlog:** nên thêm ô chọn ngân hàng từ danh sách thay vì gõ tay.
- **Nội dung chuyển khoản:** `TIEN TRO {MÃ PHÒNG} T{MM} {YYYY}`, chữ in hoa không dấu, chỉ A-Z, 0-9 và khoảng trắng đơn, tối đa 50 ký tự (cắt mã phòng nếu quá dài, giữ nguyên kỳ).

### Rate limit
- Bộ đếm cửa sổ cố định trong bộ nhớ (một VPS, một tiến trình), khóa theo `nhóm + IP`, có dọn các cửa sổ cũ. Không dùng Redis và không thêm thư viện: một người dùng, một VPS nhỏ. Hết giờ thì chạy lại là về 0, chấp nhận được ở MVP.
- Vượt giới hạn: HTTP 429, mã `RATE_LIMITED`, kèm header `Retry-After`. Mức mặc định theo IP mỗi phút: trang công khai 60. Cấu hình bằng `app.rate-limit.*`.
- Test dùng chung một IP và đăng ký rất nhiều chủ trọ nên `IntegrationTest` nâng mọi giới hạn lên 100000; test rate limit hạ xuống bằng `@TestPropertySource` riêng (context riêng).
### Cứng hóa đăng nhập
- **Rate limit theo IP mỗi phút:** đăng nhập 10, đăng ký 5, làm mới token 30 (cùng bộ đếm với trang công khai). Lần đăng nhập sai cũng được tính. Vượt mức thì 429 `RATE_LIMITED`. Cấu hình: `RATE_LIMIT_LOGIN`, `RATE_LIMIT_REGISTER`, `RATE_LIMIT_REFRESH`, `RATE_LIMIT_WINDOW`.
- **Lấy IP khách:** ứng dụng chỉ dùng `request.getRemoteAddr()`, không tự đọc `X-Forwarded-For`. Đặt `server.forward-headers-strategy: native` để Tomcat (RemoteIpValve) thay `remoteAddr` bằng IP thật trong `X-Forwarded-For`, nhưng chỉ khi yêu cầu đến từ proxy nội bộ tin cậy (mặc định `10/8`, `172.16/12`, `192.168/16`, `127/8`; chỉnh bằng `server.tomcat.remoteip.internal-proxies`). Khách từ ngoài tự thêm header cũng không giả được IP. **Yêu cầu cho deploy:** Nginx phải gửi `X-Forwarded-For` và nằm trong dải proxy nội bộ (ví dụ mạng Docker Compose); nếu không, mọi người dùng sẽ cùng một IP của Nginx và chung một giới hạn.
- **Đăng xuất:** `POST /auth/logout` với `{ refreshToken }` thu hồi đúng token đó, luôn trả 204 dù token lạ, đã thu hồi hay hết hạn (không tiết lộ token có tồn tại hay không). Không cần access token. Các phiên khác của chủ trọ vẫn giữ.
- **Phát hiện dùng lại refresh token:** token đã thu hồi hoặc đã xoay vòng bị gửi lại thì thu hồi mọi refresh token còn hiệu lực của chủ trọ đó và trả 401 `REFRESH_TOKEN_REUSED` (việc thu hồi được lưu dù ném lỗi, `noRollbackFor`). Token lạ hoặc hết hạn vẫn là `REFRESH_TOKEN_INVALID` và không thu hồi gì. Dòng token được khóa (`PESSIMISTIC_WRITE`) khi làm mới, nên hai lần làm mới đồng thời cùng một token chỉ một lần thành công và lần kia bị coi là dùng lại. Log chỉ ghi id chủ trọ, không ghi token.
- **Lưu ý cho frontend:** nếu hai tab cùng làm mới bằng một token cũ, tab đến sau sẽ làm cả tài khoản bị đăng xuất (phải đăng nhập lại). Frontend nên chỉ gửi một yêu cầu làm mới tại một thời điểm (single-flight) và lưu token mới trước khi dùng lại.
- **Dọn token:** `@Scheduled` mỗi ngày 03:30 (Asia/Ho_Chi_Minh) xóa refresh token đã hết hạn hoặc đã thu hồi quá 30 ngày. Giữ token thu hồi 30 ngày để còn phát hiện việc dùng lại. Logic ở `AuthService.purgeStaleRefreshTokens(now)` được test trực tiếp.
### Tài liệu API và health check (thêm thư viện, CLAUDE.md mục 4 quy tắc 11)
- **`springdoc-openapi-starter-webmvc-ui` 3.2.1:** sinh `/v3/api-docs` từ chính các controller và DTO nên tài liệu không bao giờ lệch code. Chọn dòng 3.x vì pom của 3.2.1 dựa trên Spring Boot 4.2.0 (dòng 2.x dành cho Spring Boot 3). Lấy bản `-ui` (có Swagger UI) thay vì `-api` để dev có thể thử API ngay; UI mặc định **tắt**.
- **`spring-boot-starter-actuator`:** chỉ để có `/actuator/health` cho Docker `HEALTHCHECK` và Nginx. Không có thư viện nào khác ngoài hai starter này.
- **Swagger UI:** bật bằng biến môi trường `SWAGGER_UI_ENABLED=true` (mặc định `false`). Chỉ khi bật mới permit `/swagger-ui.html` và `/swagger-ui/**`; khi tắt thì các đường dẫn này cần đăng nhập và không có gì để phục vụ. Khuyến nghị để tắt trên production.
- **`/v3/api-docs`** luôn công khai (chỉ mô tả hình dạng API, kiểm tra trong test là không chứa khóa bí mật). Nếu muốn ẩn hoàn toàn trên production thì chặn ở Nginx.
- **Actuator:** chỉ mở `health` (`show-details: never`, chỉ trả `{"status":"UP"}`), cho phép không cần đăng nhập. Mọi đường dẫn `/actuator/**` khác bị `denyAll` (401 hoặc 403), kể cả khi có access token.
### Bổ sung theo phản hồi frontend (chuyển nợ, danh sách hóa đơn, ngân hàng)
- **Định nghĩa "đã chuyển nợ" (`carriedOver`):** có hóa đơn kỳ sau của cùng hợp đồng **và** hóa đơn này còn nợ (`outstanding > 0`). Hóa đơn đã trả đủ thì không có nợ nào để chuyển, nên `carriedOver=false` và `carriedToPeriod=null` dù kỳ sau đã tồn tại. Quy tắc nằm một chỗ ở `Invoice.carriedToPeriod(nextPeriod)`, dùng chung cho chi tiết hóa đơn, danh sách và trang công khai (ẩn QR khi đã chuyển nợ). Nếu hóa đơn đã trả đủ thì QR vốn đã không hiện vì không còn tiền phải thu.
- **Chặn thu tiền `INVOICE_CARRIED_OVER` giữ nguyên:** vẫn dựa vào "có hóa đơn kỳ sau" (không xét còn nợ hay không), vì phép tính nợ kỳ sau đã chốt từ lúc lập hóa đơn kỳ sau; cho thu thêm ở hóa đơn cũ sẽ làm sai số. Hai quy tắc khác mục đích nên cố ý không dùng chung.
- **Danh sách `GET /invoices`:** mỗi phần tử có thêm `carriedOver` và `carriedToPeriod` cùng nghĩa trên. Tính cho cả trang bằng **một** truy vấn phụ (`findPeriodsByContractIds`, lấy cặp hợp đồng và kỳ của mọi hóa đơn thuộc các hợp đồng trong trang) rồi tìm kỳ sau sớm nhất trong bộ nhớ, không gọi từng dòng (không N+1).
- **`plannedEndDate` khi PUT hợp đồng:** PUT thay thế toàn bộ nên bỏ trống trường hoặc gửi `null` đều xóa ngày dự kiến (frontend xóa bằng cách không gửi). Đã có test cho cả hai trường hợp.
- **`GET /api/v1/banks`:** trả mảng `[{name, fullName}]` sắp theo `name` (không phân biệt hoa thường), cần đăng nhập, mọi chủ trọ thấy giống nhau. Lấy từ **cùng bảng** `VietQrBanks` dùng để đổi tên sang BIN, nên mọi `name` đều tra ra BIN (có test); `name` là chuỗi chuẩn cần lưu vào `bank_name` (lấy `shortName` của VietQR), `fullName` lấy từ trường `name` của danh sách VietQR để hiển thị. Chỉ có các ngân hàng đã ánh xạ BIN.
- **Lưu ý:** gõ tay tên đầy đủ của CBBank ("...Ngoại thương Công nghệ số (Vietcombank Neo Limited)") sẽ bị nhận là Vietcombank vì có cụm "Vietcombank"/"Ngoại thương". Chọn từ danh sách (`name` = "CBBank") thì không bị. Đây cũng là lý do frontend nên cho chọn từ danh sách thay vì gõ tay.
## Giao diện giai đoạn 8-9 (frontend)
- **Nút "Thu tiền" ở sơ đồ và công nợ:** mở hóa đơn còn nợ có kỳ lớn nhất của phòng (bằng kỳ thì lấy id lớn nhất). Hóa đơn đã chuyển nợ sang kỳ sau không nhận thu tiền (backend cũng chặn bằng 409 INVOICE_CARRIED_OVER); giao diện ẩn nút và ghi "Đã chuyển nợ sang tháng MM/YYYY", cả ở danh sách lẫn chi tiết.
- **Tổng quan** dùng chung ô chọn cơ sở ở thanh trên cùng với các màn hình khác.
- **Trang hóa đơn công khai** (/xem-hoa-don/:token): ẩn mã QR và thông tin ngân hàng khi hóa đơn đã chuyển nợ hoặc đã trả đủ. Chỉ hiển thị ảnh QR nếu địa chỉ là https. Không có dữ liệu khách thuê.
- **Nút cài đặt vào màn hình chính (PWA):** thông báo bị ẩn 30 ngày sau khi bấm "Để sau".
- **Hợp đồng:** ngày kết thúc dự kiến phải từ ngày bắt đầu trở đi; xóa ngày bằng cách bỏ trống.
- **Đăng xuất:** gọi /auth/logout không kèm Bearer, và bỏ qua nếu phiên đã bị server từ chối.
- **Làm mới token:** nhiều yêu cầu cùng gặp 401 chỉ gửi một yêu cầu /auth/refresh (single-flight). Giữa các tab dùng Web Locks, kèm sự kiện storage làm phương án dự phòng; nếu tab khác đã làm mới thì dùng lại token đó. Làm mới thất bại (kể cả REFRESH_TOKEN_REUSED) thì xóa phiên và về trang đăng nhập đúng một lần.
- **Ngân hàng:** ô chọn có tìm kiếm không dấu từ GET /banks, lưu `name` vào `bankName`. Ngân hàng cũ không có trong danh sách hiện "Khác (hiện tại)" kèm gợi ý chưa hỗ trợ QR.

## Triển khai (DevOps)

### Image GHCR và máy LAN (2026-12-15)
- **Quyết định:** push `main` (và workflow_dispatch) build hai image đa kiến trúc `linux/amd64` + `linux/arm64`, đẩy lên `ghcr.io/<owner>/so-tro-backend` và `so-tro-web` bằng `GITHUB_TOKEN`. Tag là SHA ngắn 7 ký tự; tag `latest` chỉ gắn khi cả hai image của cùng SHA đã có, để Watchtower không cập nhật một nửa.
- **Build:** giai đoạn Maven và npm dùng `--platform=$BUILDPLATFORM` vì jar và file tĩnh không phụ thuộc CPU. Image chạy vẫn là JRE Alpine và Nginx Alpine đúng kiến trúc đích.
- **Máy đích:** Ubuntu Server 26.04 x86_64 trong LAN (`192.168.1.138`), không IP công cộng, đã chạy DaysLeft. `docker-compose.ghcr.yml` kéo image, không build. `docker-compose.prod.yml` giữ nguyên cho VPS tự build và tự giữ TLS.
- **Bộ nhớ backend:** `mem_limit` / `memswap_limit` 768m. `MaxRAMPercentage=75` đọc trần cgroup (heap khoảng 576 MB). Trước đó Dockerfile đặt phần trăm này nhưng không có trần container, nên JVM có thể lấy 75% RAM cả máy.
- **Proxy:** web chỉ publish `127.0.0.1:8081`. Nginx HTTP (`nginx.behind-proxy.conf`) tin `X-Forwarded-For` và `X-Forwarded-Proto` từ dải nội bộ. Không 443, không certbot trên đường này. TLS để sau, ở Cloudflare Tunnel hoặc Caddy dùng chung.
- **Watchtower:** chỉ gắn `com.centurylinklabs.watchtower.enable=true` lên backend và web. Không bật Watchtower thứ hai vì DaysLeft đã chạy một instance label-enable cho cả máy. Profile `watchtower` tắt mặc định, dành cho máy chỉ có Sổ Trọ. Không dùng `WATCHTOWER_SCOPE` trừ khi cả hai app cùng một scope.
- **Package:** repo public nên package Actions tạo ra có thể public. Người vận hành phải chuyển hai package sang private và giữ quyền Actions write cho repo. Máy chủ dùng PAT classic `read:packages` và `docker login ghcr.io`; Watchtower đọc `~/.docker/config.json` của user đó.

- **Một container web (Nginx)** vừa phục vụ file tĩnh Angular vừa proxy /api/ sang backend: cùng origin nên không cần CORS và không cần profile prod. Chỉ web công bố cổng ra ngoài.
- **Compose production** đặt `name: sotro-prod` để down -v không đụng volume của môi trường dev.
- **Sao lưu:** pg_dump -Fc (định dạng custom, tự nén, đuôi .dump, không nén thêm), chạy 02:30 giờ Việt Nam, giữ 14 ngày; đẩy ra ngoài VPS bằng rclone (tùy chọn). Diễn tập khôi phục vào database sotro_restore.
- **IP khách:** Nginx đặt X-Forwarded-For bằng $remote_addr (không nối chuỗi do khách gửi) để rate limit của backend không bị giả mạo.
- **CSP:** dùng hash cho script inline của Angular; khi nâng Angular phải tính lại (docs/deploy.md, mục sự cố). Hash nằm ở cả ba file nginx (prod, local, behind-proxy).
- **Chặn từ bên ngoài:** /actuator, /v3/api-docs, /swagger-ui trả 404 ở Nginx. Health check chạy bên trong container backend.
- **Đã kiểm thử cục bộ (30/11/2026):** dựng docker-compose.prod.yml với `nginx.local.conf`; Actuator UP, / và /manifest.webmanifest 200, /api/v1/auth/me 401, đăng ký và GET /banks qua Nginx chạy đúng, `backup.sh` tạo được file .dump. Chưa thử HTTPS, Let's Encrypt, offsite vì cần VPS và tên miền thật.

## Đơn giá dịch vụ theo phòng
- Mỗi nhà vẫn có một bảng giá chung (điện, nước, rác, wifi). Phòng không khai giá riêng thì dùng giá đó.
- Giá riêng nằm ở bảng `room_service_override`, mỗi phòng mỗi dịch vụ một dòng. Chỉ lưu khi khác giá nhà. Gửi lại đúng giá nhà, hoặc không gửi dịch vụ đó, thì xóa dòng và phòng về giá nhà.
- `PUT /api/v1/properties/{propertyId}/rooms/{roomId}/service-prices` thay toàn bộ giá riêng của phòng. Danh sách rỗng nghĩa là mọi dịch vụ về giá nhà. Dịch vụ của nhà khác bị từ chối (400 `INVALID_ROOM_SERVICE_PRICE`). Phòng của chủ khác trả 404.
- Hóa đơn (lập cả nhà và hóa đơn cuối khi trả phòng) lấy giá riêng nếu có, không thì lấy giá nhà. Đơn giá được chép vào dòng hóa đơn, nên hóa đơn đã lập không đổi khi sửa giá sau này.
- Sửa giá của nhà không đụng các phòng đã đặt giá riêng.
- Xóa phòng hoặc xóa dịch vụ thì giá riêng đi theo (khóa ngoại ON DELETE CASCADE).

## Đổi mật khẩu và quên mật khẩu

- **Đổi mật khẩu** (`POST /auth/change-password`, phải đăng nhập): cần mật khẩu hiện tại. Mật khẩu mới 8–72 ký tự và phải khác mật khẩu cũ. Sai mật khẩu hiện tại trả 400 `INVALID_CURRENT_PASSWORD` (không trả 401, để app không bị đăng xuất). Sau khi đổi, xóa mọi refresh token rồi cấp phiên mới cho thiết bị đang dùng. Điện thoại khác phải đăng nhập lại. Xóa hẳn token chứ không thu hồi: token cũ gửi lại bị coi là hết hạn (`REFRESH_TOKEN_INVALID`), không bị coi là đánh cắp (nếu thu hồi, phiên vừa cấp cũng bị hủy khi điện thoại cũ tự làm mới).
- **Quên mật khẩu:** mã 6 số, hiệu lực 10 phút, tối đa 5 lần nhập sai (test hạ còn 2), chỉ lưu hash BCrypt. Hết hạn hoặc hết lượt thì xóa mã. Sai mã, hết hạn, hết lượt hay số chưa đăng ký đều trả cùng thông báo `INVALID_RESET_CODE`. Số chưa đăng ký vẫn so sánh với hash giả để không lộ qua thời gian phản hồi. Đặt lại thành công thì đổi mật khẩu, xóa mã, xóa mọi phiên và trả token để đăng nhập luôn.
- **Chưa có SMS.** `app.password-reset.expose-code` (mặc định true khi chạy `spring-boot:run` để thử trên máy): API trả `devCode` chỉ khi số đã đăng ký, giao diện hiện mã. Docker production truyền `PASSWORD_RESET_EXPOSE_CODE=false`. Khi tắt, `POST /auth/forgot-password` trả 503 `PASSWORD_RESET_UNAVAILABLE` cho mọi số, không tra cứu tài khoản, không tạo mã. Không bật true trên server công khai: ai biết số điện thoại cũng đặt lại được mật khẩu.
- **Giới hạn theo IP mỗi phút:** xin mã 3 lần, đặt lại mật khẩu 10 lần. Cấu hình `RATE_LIMIT_FORGOT_PASSWORD`, `RATE_LIMIT_RESET_PASSWORD`. Nginx vẫn giới hạn cả nhóm `/api/v1/auth/`.
- Gửi mã qua tin nhắn để sau (cùng Zalo ZNS). Khi có kênh gửi, tắt `expose-code` và gửi mã thay vì trả trong API.

## Trang quản trị

- **Tài khoản riêng**, bảng `admin_account`, không phải một dòng trong `owner`. Token có claim `role` = `ADMIN` hoặc `OWNER`. Token cũ không có claim được coi là chủ trọ. `/api/v1/admin/**` chỉ `ADMIN` (trừ đăng nhập, làm mới, đăng xuất). Các API còn lại chỉ `OWNER`. Chủ trọ gọi API quản trị thì 403. Quản trị gọi API chủ trọ thì 403. `CurrentOwner` từ chối token quản trị để id quản trị không bị dùng như `owner_id`.
- **Phiên quản trị** nằm ở `admin_refresh_token`, xoay vòng và phát hiện dùng lại giống chủ trọ. Giao diện lưu token ở `sotro.admin.tokens`, tách khỏi `sotro.tokens`.
- **Tạo tài khoản một lần** lúc khởi động từ `ADMIN_PHONE` / `ADMIN_PASSWORD`. Đã có số đó thì không ghi đè mật khẩu. Cả hai để trống thì không tạo. Máy dev có mặc định trong `application.yml`. Docker production truyền chuỗi rỗng khi `.env` không đặt, để không dùng mật khẩu mặc định. Đăng nhập quản trị giới hạn 5 lần/phút/IP (`RATE_LIMIT_ADMIN_LOGIN`).
- **Số liệu:** số chủ trọ, chủ mới trong tháng, tài khoản đang khóa, nhà, phòng theo trạng thái, hợp đồng đang ở, khách thuê. Tiền là tổng hóa đơn chủ trọ đã lập (phải thu, đã thu, còn nợ) của tháng hiện tại và 6 tháng gần đây. Đây không phải phí phần mềm. Giao diện ghi rõ điều đó.
- **Danh sách và chi tiết chủ trọ:** tìm theo tên hoặc số điện thoại, phân trang. Chi tiết có nhà, địa chỉ, số tài khoản nhận tiền đã che (chỉ 4 số cuối). Không hiện số CCCD, số điện thoại khách thuê.
- **Đặt lại mật khẩu** (`POST /admin/owners/{id}/password`): 8–72 ký tự, xóa refresh token và mã quên mật khẩu của chủ đó. **Khóa / mở khóa** (`disabled_at`): khóa thì xóa phiên; access token còn hạn bị filter trả 403 `ACCOUNT_DISABLED` ngay, không đợi 15 phút. Sai mật khẩu khi đăng nhập vẫn 401, không lộ tài khoản đang khóa. Đăng ký bằng đúng số điện thoại quản trị bị từ chối như số đã có người dùng.
- **Đường dẫn:** `/quan-tri/dang-nhap`, `/quan-tri`, `/quan-tri/chu-tro`. Thẻ robots `noindex`. Không đặt link từ trang đăng nhập chủ trọ.

## Điều khoản và chính sách quyền riêng tư

Căn cứ đã đọc trên văn bản công bố: Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 (hiệu lực 01/01/2026) và Nghị định 356/2025/NĐ-CP (hiệu lực 01/01/2026).

- **Vai trò:** người vận hành là bên kiểm soát và xử lý dữ liệu tài khoản chủ trọ (họ tên, số điện thoại, mật khẩu đã băm, nhà trọ, tài khoản nhận tiền). Chủ trọ là bên kiểm soát dữ liệu khách thuê. Người vận hành chỉ xử lý dữ liệu khách theo thao tác của chủ trọ, không dùng cho mục đích riêng, không mua bán.
- **Số CCCD/CMND** là dữ liệu cá nhân cơ bản (số định danh cá nhân, khoản 7 Điều 3 Nghị định 356). **Ảnh thẻ** mới là dữ liệu nhạy cảm (điểm i khoản 1 Điều 4) và phần mềm không lưu ảnh thẻ. Số tài khoản nhận tiền là dữ liệu cơ bản (khoản 10 Điều 3), không phải mật khẩu ngân hàng hay lịch sử giao dịch.
- **Đồng ý khi đăng ký** (Điều 9 Luật, Điều 6 Nghị định): ô không tích sẵn, một mục đích (tạo tài khoản và vận hành phần mềm), không gộp quảng cáo. Im lặng không tính là đồng ý. `POST /auth/register` bắt `acceptPrivacy=true`. Server tự ghi `owner.privacy_accepted_at` và `privacy_policy_version` (`2026-12-11`), không nhận mốc thời gian từ client. Thiếu ô thì 400 `VALIDATION_ERROR`.
- **Số CCCD mới** chỉ lưu khi chủ trọ gửi `idNumberBasisConfirmed=true` (đã có đồng ý của khách, hoặc căn cứ pháp luật như khai báo tạm trú). Thiếu hoặc `false` thì 400 `ID_NUMBER_BASIS_REQUIRED`. Thời điểm ghi vào `tenant.id_number_basis_confirmed_at`. Sửa khách mà không gửi số thì giữ nguyên mốc. Gửi chuỗi rỗng để xóa số thì xóa luôn mốc. Đổi số thì phải xác nhận lại.
- **Trang:** `/dieu-khoan` và `/chinh-sach`, không cần đăng nhập, mở được cả khi đã đăng nhập. Liên kết ở đăng nhập, đăng ký, quên mật khẩu, Cài đặt và trang hóa đơn công khai. Liên kết trong ô đồng ý mở tab mới để khỏi mất form.
- **VietQR:** trang hóa đơn gửi tên ngân hàng, số tài khoản, số tiền và nội dung chuyển khoản tới dịch vụ vẽ mã. Không gửi số CCCD.
- **Chuyển dữ liệu ra nước ngoài:** nếu máy chủ đặt ngoài Việt Nam thì là chuyển dữ liệu xuyên biên giới (Điều 20 Luật). Người vận hành phải làm đánh giá tác động và nộp hồ sơ trong 60 ngày kể từ lần chuyển đầu. Nên đặt máy chủ tại Việt Nam.
- **Hồ sơ đánh giá tác động xử lý dữ liệu** (Điều 21, 22 và khoản 2 Điều 33): hộ kinh doanh và doanh nghiệp siêu nhỏ được miễn, trừ khi kinh doanh dịch vụ xử lý dữ liệu, xử lý dữ liệu nhạy cảm, hoặc xử lý dữ liệu của số lượng lớn chủ thể (Điều 38). Người vận hành tự xác định mình có thuộc diện miễn hay không. Hai trang này không thay cho hồ sơ đó.
- **Liên hệ:** điền số điện thoại và email thật vào `frontend/src/app/features/legal/legal-meta.ts` (`LEGAL_OPERATOR`) trước khi mở đăng ký công khai. Để trống thì trang chính sách hiện cảnh báo. Đổi nội dung chính sách thì tăng `LEGAL_POLICY_VERSION` và `PrivacyPolicy.VERSION` cùng một lúc.
- **Thời hạn trả lời yêu cầu** ghi trên trang theo Điều 5 Nghị định 356: nhận trong 02 ngày làm việc; xem/sửa 10 ngày (15 nếu nhờ bên khác); rút đồng ý, hạn chế, phản đối 15 ngày (20); xóa 20 ngày (30). Gia hạn một lần, không quá đúng khoảng đó.
