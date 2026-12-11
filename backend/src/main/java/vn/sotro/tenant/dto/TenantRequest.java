package vn.sotro.tenant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Thông tin khách thuê.
 * idNumber: {@code null} nghĩa là giữ nguyên CCCD đã lưu (vì API không bao giờ trả số đầy đủ),
 * chuỗi rỗng nghĩa là xóa CCCD, chuỗi khác rỗng là số mới.
 */
public record TenantRequest(
		@NotBlank(message = "Vui lòng nhập họ tên")
		@Size(max = 100, message = "Họ tên không được quá 100 ký tự")
		String fullName,

		@Size(max = 20, message = "Số điện thoại không hợp lệ")
		String phone,

		@Size(max = 20, message = "Số CCCD không hợp lệ")
		String idNumber,

		@Size(max = 255, message = "Quê quán không được quá 255 ký tự")
		String hometown,

		@Min(value = 1900, message = "Năm sinh không hợp lệ")
		@Max(value = 2100, message = "Năm sinh không hợp lệ")
		Integer birthYear,

		@Size(max = 500, message = "Ghi chú không được quá 500 ký tự")
		String note,

		/**
		 * Bắt buộc {@code true} khi gửi số CCCD mới.
		 * Chủ trọ xác nhận đã có sự đồng ý của khách, hoặc căn cứ pháp luật (ví dụ khai báo tạm trú).
		 */
		Boolean idNumberBasisConfirmed
) {
}
