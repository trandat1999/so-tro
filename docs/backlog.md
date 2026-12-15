# Backlog

Ý tưởng và việc ngoài phạm vi giai đoạn hiện tại. Không làm khi chưa tới giai đoạn phù hợp.

## Bảo mật (cần làm trước khi deploy, giai đoạn 8 đến 10)
- [x] **Rate limit cho đăng nhập, đăng ký, refresh** (CLAUDE.md mục 10). Làm chung cơ chế với rate limit cho `GET /public/invoices/{token}` ở giai đoạn 8.
- [x] **Phát hiện dùng lại refresh token đã thu hồi:** nếu một token đã xoay vòng bị gửi lại, thu hồi toàn bộ phiên của chủ trọ đó.
- [x] **Đăng xuất phía server:** endpoint thu hồi refresh token (hiện frontend chỉ xóa token cục bộ).
- [x] **Dọn refresh token hết hạn hoặc đã thu hồi** bằng job định kỳ.
- [x] **Mã hóa cột CCCD** ở mức ứng dụng (đã làm ở giai đoạn 4).
- [ ] **Điền số liên hệ người vận hành** vào `frontend/src/app/features/legal/legal-meta.ts` trước khi mở đăng ký công khai. Trang chính sách đang báo là chưa có số.
- [ ] **Máy chủ đặt tại Việt Nam**, hoặc làm hồ sơ đánh giá tác động chuyển dữ liệu xuyên biên giới trong 60 ngày (Điều 20 Luật 91/2025/QH15). Xem `docs/decisions.md`.
- [ ] **Công cụ xoay khóa `CRYPTO_KEY`:** đọc bằng khóa cũ, ghi lại bằng khóa mới, chạy trong một giao dịch.
- [ ] **Lịch sử thay đổi hợp đồng:** giá thuê, cọc và danh sách khách đổi qua thời gian (hiện chỉ có giá trị hiện tại).

## Nghiệp vụ (chờ giai đoạn tương ứng)
- [x] **Trừ cọc vào hóa đơn cuối khi trả phòng:** đã ghi khoản thu `DEPOSIT` khi kết thúc hợp đồng (xem `docs/decisions.md` mục "Trừ cọc khi trả phòng").
- [ ] **Quyết toán đầy đủ:** chi phí khác (tiền sửa, đồ mất) hiện chỉ trừ vào tiền hoàn, chưa thành dòng hóa đơn. Xem `docs/decisions.md` mục giai đoạn 4.
- [x] **Chặn hủy hợp đồng đã có hóa đơn** (đã làm ở giai đoạn 6).
- [x] **Hiển thị hóa đơn cũ đã chuyển nợ:** giao diện và trang công khai phải ghi "đã chuyển sang kỳ sau" thay vì "còn nợ" (giai đoạn 7-8).
- [x] **`room_service_override`:** đơn giá dịch vụ riêng cho từng phòng. Xem `docs/decisions.md` mục "Đơn giá dịch vụ theo phòng".
- [ ] **Sửa chỉ số kỳ cũ kéo theo các kỳ sau** (hiện bị chặn khi đã có kỳ sau, xem `docs/decisions.md` giai đoạn 5).
- [ ] **Khóa chỉ số sau khi đã lập hóa đơn** (quyết định ở giai đoạn 6).

## Giao diện (phát sinh từ giai đoạn 4)
- [ ] **Chưa thử tay:** form sửa hợp đồng, nút "Hủy hợp đồng", và ca hoàn tiền dương. Cần kiểm tra trên trình duyệt trước khi xong giai đoạn 7.
- [ ] **Tham số `propertyId` trên route hợp đồng** (`/hop-dong/:id/sua?propertyId=`): link thiếu tham số thì nút quay lại phòng sai. Nên lấy từ hợp đồng thay vì query.
- [ ] **Tab "Phòng" không sáng** khi đang ở chi tiết phòng hoặc form hợp đồng.
- [ ] **Test cho date picker:** unit test không bắt được lỗi thiếu `NzDateAdapter` của ng-zorro 22. Cần thêm test render form có ô ngày hoặc kiểm tra thủ công trên trình duyệt mỗi lần đổi thư viện.

## Tài liệu và công cụ
- [x] springdoc-openapi để tài liệu hóa API (CLAUDE.md mục 8).
- [x] Spring Boot Actuator cho health check khi deploy (giai đoạn 10).

## Sau MVP (đã nêu trong CLAUDE.md mục 5)
- Nhắc nợ tự động, Zalo ZNS (kèm gửi mã quên mật khẩu qua SMS), khách thuê tự đăng nhập, báo cáo thu chi, quản lý sửa chữa, phân quyền nhiều nhân viên, bậc thang giá điện, gói đăng ký.

## Giao diện và API (phát sinh từ giai đoạn 5-7)
- [ ] **API lọc hóa đơn chưa thu đủ:** hiện danh sách hóa đơn chỉ lọc được một trạng thái, nên frontend gọi UNPAID và PARTIAL rồi gộp (mỗi lần tối đa 200 hóa đơn). Nên thêm bộ lọc "chưa thu đủ" phân trang đúng.
- [ ] **API hóa đơn cần thu theo phòng:** frontend phải tải toàn bộ hóa đơn chưa thu của cơ sở để tìm hóa đơn mới nhất của phòng. Nên thêm endpoint trả thẳng hóa đơn cần thu của một phòng.
- [ ] **Thẻ phòng trên màn hình hẹp:** thẻ 3 cột làm chữ "Nợ" và số tiền xuống dòng.
- [ ] **Sơ đồ phòng:** chưa có nút "Thu tiền" nhanh từ thẻ phòng.
- [ ] **Trang /cong-no:** chưa có tìm kiếm, phân trang và spec riêng (logic được phủ bởi debts.spec.ts, bản thân trang kiểm tra tay trên trình duyệt).
- [ ] **Chống bấm lưu hai lần:** mới làm ở hộp thoại thu tiền, các màn hình khác chưa có.
- [ ] **Chốt số điện nước:** chưa có chế độ ngoại tuyến hay lưu nháp.
- [ ] **Kiểm tra tay chưa làm:** PAYMENT_EXCEEDS_DEBT và INVOICE_CARRIED_OVER từ backend (giao diện chặn trước nên chưa gặp), và dòng DEPOSIT thật (cần một ca trả phòng thật).
- [ ] **Lỗi tải công nợ:** nếu GET /invoices/debts lỗi, interceptor vẫn hiện toast lỗi dù sơ đồ phòng vẫn dùng được. Nên giảm thành thông báo nhẹ.

## Vận hành và triển khai (phát sinh từ giai đoạn 10)
- [ ] **Theo dõi lỗi bên ngoài** (ví dụ Sentry): hiện chỉ xem log container, health check và cảnh báo thủ công.
- [ ] **Cảnh báo khi backup hoặc offsite thất bại:** hiện không có thông báo tự động.
- [ ] **Diễn tập khôi phục định kỳ tự động:** hiện chỉ diễn tập tay theo docs/deploy.md.
- [x] **CI build image Docker:** workflow Publish images build linux/amd64 + linux/arm64 và đẩy GHCR sau khi CI xanh. Máy chủ kéo image (`docker-compose.ghcr.yml`).
- [ ] **Rate limit Nginx theo IP:** nhiều người dùng sau cùng một NAT sẽ chia nhau hạn mức. Cân nhắc giới hạn theo tài khoản khi có đăng nhập.
- [x] **Nginx sau proxy:** `deploy/nginx/nginx.behind-proxy.conf` tin `X-Forwarded-For` / `X-Forwarded-Proto` từ Caddy hoặc Cloudflare Tunnel trên cùng máy. Việc chạy tunnel hoặc site Caddy làm trên máy chủ, mẫu lệnh trong docs/deploy.md.
- [ ] **Hash CSP inline:** khi nâng Angular phải tính lại hash script inline (có trong docs/deploy.md, mục sự cố).

## Giai đoạn 8-9 (phát sinh từ backend)
- [ ] **Xuất khai báo tạm trú dạng .xlsx:** CSV mở thẳng bằng Excel làm mất số 0 đầu của SĐT và CCCD. Hiện phải nhập bằng "From Text/CSV" và đặt cột là Text. Nên thêm xuất Excel thật.
- [x] **Ô chọn ngân hàng ở Cài đặt:** chọn từ danh sách (lưu BIN) thay vì gõ tên tay. Hiện tên gõ tay không khớp bảng BIN thì không có mã QR.
- [x] **Làm mới token đồng thời:** nếu hai tab cùng làm mới bằng một refresh token, tab đến sau bị coi là dùng lại và cả tài khoản bị đăng xuất. Frontend phải gom các yêu cầu làm mới thành một yêu cầu duy nhất.
- [x] **Đổi mật khẩu và quên mật khẩu:** đổi trong Cài đặt (cần mật khẩu hiện tại). Quên mật khẩu dùng mã 6 số. Chưa có SMS: máy chạy thử trả mã trên màn hình, server công khai tắt và báo liên hệ người quản lý. Gửi mã qua tin nhắn để sau, cùng Zalo ZNS.
