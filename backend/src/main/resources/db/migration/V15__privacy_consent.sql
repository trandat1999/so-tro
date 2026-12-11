-- Thời điểm chủ trọ đồng ý Điều khoản và Chính sách quyền riêng tư khi đăng ký.
-- Cột để trống với tài khoản tạo trước khi có trang này.
ALTER TABLE owner
    ADD COLUMN privacy_accepted_at TIMESTAMPTZ,
    ADD COLUMN privacy_policy_version VARCHAR(20);

-- Thời điểm chủ trọ xác nhận đã có đồng ý của khách, hoặc căn cứ pháp luật, trước khi lưu số CCCD.
ALTER TABLE tenant
    ADD COLUMN id_number_basis_confirmed_at TIMESTAMPTZ;
