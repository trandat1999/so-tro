# Backlog

Ý tưởng và việc ngoài phạm vi giai đoạn hiện tại. Không làm khi chưa tới giai đoạn phù hợp.

## Bảo mật (cần làm trước khi deploy, giai đoạn 8 đến 10)
- [ ] **Rate limit cho đăng nhập, đăng ký, refresh** (CLAUDE.md mục 10). Làm chung cơ chế với rate limit cho `GET /public/invoices/{token}` ở giai đoạn 8.
- [ ] **Phát hiện dùng lại refresh token đã thu hồi:** nếu một token đã xoay vòng bị gửi lại, thu hồi toàn bộ phiên của chủ trọ đó.
- [ ] **Đăng xuất phía server:** endpoint thu hồi refresh token (hiện frontend chỉ xóa token cục bộ).
- [ ] **Dọn refresh token hết hạn hoặc đã thu hồi** bằng job định kỳ.
- [ ] **Mã hóa cột CCCD** ở mức ứng dụng (giai đoạn 4, khi có bảng tenant).

## Tài liệu và công cụ
- [ ] springdoc-openapi để tài liệu hóa API (CLAUDE.md mục 8).
- [ ] Spring Boot Actuator cho health check khi deploy (giai đoạn 10).

## Sau MVP (đã nêu trong CLAUDE.md mục 5)
- Quên mật khẩu, đổi mật khẩu.
- Nhắc nợ tự động, Zalo ZNS, khách thuê tự đăng nhập, báo cáo thu chi, quản lý sửa chữa, phân quyền nhiều nhân viên, bậc thang giá điện, gói đăng ký.
