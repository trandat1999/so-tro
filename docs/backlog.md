# Backlog

Ý tưởng và việc ngoài phạm vi giai đoạn hiện tại. Không làm khi chưa tới giai đoạn phù hợp.

## Bảo mật (cần làm trước khi deploy, giai đoạn 8 đến 10)
- [ ] **Rate limit cho đăng nhập, đăng ký, refresh** (CLAUDE.md mục 10). Làm chung cơ chế với rate limit cho `GET /public/invoices/{token}` ở giai đoạn 8.
- [ ] **Phát hiện dùng lại refresh token đã thu hồi:** nếu một token đã xoay vòng bị gửi lại, thu hồi toàn bộ phiên của chủ trọ đó.
- [ ] **Đăng xuất phía server:** endpoint thu hồi refresh token (hiện frontend chỉ xóa token cục bộ).
- [ ] **Dọn refresh token hết hạn hoặc đã thu hồi** bằng job định kỳ.
- [x] **Mã hóa cột CCCD** ở mức ứng dụng (đã làm ở giai đoạn 4).
- [ ] **Công cụ xoay khóa `CRYPTO_KEY`:** đọc bằng khóa cũ, ghi lại bằng khóa mới, chạy trong một giao dịch.
- [ ] **Lịch sử thay đổi hợp đồng:** giá thuê, cọc và danh sách khách đổi qua thời gian (hiện chỉ có giá trị hiện tại).

## Nghiệp vụ (chờ giai đoạn tương ứng)
- [ ] **Trừ cọc vào hóa đơn cuối khi trả phòng (ưu tiên cao):** quyết toán đã trừ cọc khi tính tiền hoàn lại, nhưng hóa đơn cuối vẫn chưa thu nên công nợ phòng còn hiện số đó. Cần ghi một khoản thu hình thức "trừ cọc". Xem `docs/decisions.md` giai đoạn 7.
- [ ] **Quyết toán đầy đủ:** chi phí khác (tiền sửa, đồ mất) hiện chỉ trừ vào tiền hoàn, chưa thành dòng hóa đơn. Xem `docs/decisions.md` mục giai đoạn 4.
- [x] **Chặn hủy hợp đồng đã có hóa đơn** (đã làm ở giai đoạn 6).
- [ ] **Hiển thị hóa đơn cũ đã chuyển nợ:** giao diện và trang công khai phải ghi "đã chuyển sang kỳ sau" thay vì "còn nợ" (giai đoạn 7-8).
- [ ] **`room_service_override`:** đơn giá dịch vụ riêng cho từng phòng (chuyển sang giai đoạn 6, khi tính tiền).
- [ ] **Sửa chỉ số kỳ cũ kéo theo các kỳ sau** (hiện bị chặn khi đã có kỳ sau, xem `docs/decisions.md` giai đoạn 5).
- [ ] **Khóa chỉ số sau khi đã lập hóa đơn** (quyết định ở giai đoạn 6).

## Giao diện (phát sinh từ giai đoạn 4)
- [ ] **Chưa thử tay:** form sửa hợp đồng, nút "Hủy hợp đồng", và ca hoàn tiền dương. Cần kiểm tra trên trình duyệt trước khi xong giai đoạn 7.
- [ ] **Tham số `propertyId` trên route hợp đồng** (`/hop-dong/:id/sua?propertyId=`): link thiếu tham số thì nút quay lại phòng sai. Nên lấy từ hợp đồng thay vì query.
- [ ] **Tab "Phòng" không sáng** khi đang ở chi tiết phòng hoặc form hợp đồng.
- [ ] **Test cho date picker:** unit test không bắt được lỗi thiếu `NzDateAdapter` của ng-zorro 22. Cần thêm test render form có ô ngày hoặc kiểm tra thủ công trên trình duyệt mỗi lần đổi thư viện.

## Tài liệu và công cụ
- [ ] springdoc-openapi để tài liệu hóa API (CLAUDE.md mục 8).
- [ ] Spring Boot Actuator cho health check khi deploy (giai đoạn 10).

## Sau MVP (đã nêu trong CLAUDE.md mục 5)
- Quên mật khẩu, đổi mật khẩu.
- Nhắc nợ tự động, Zalo ZNS, khách thuê tự đăng nhập, báo cáo thu chi, quản lý sửa chữa, phân quyền nhiều nhân viên, bậc thang giá điện, gói đăng ký.
