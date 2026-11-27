package vn.sotro.invoice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * allowMissingMeters: đặt true để tạo hóa đơn tạm cho phòng chưa chốt điện nước (không có dòng điện/nước).
 * Mặc định false: có phòng thiếu chỉ số thì không tạo gì và trả danh sách phòng thiếu.
 */
public record GenerateInvoicesRequest(
		@NotNull(message = "Vui lòng chọn cơ sở")
		Long propertyId,

		@NotBlank(message = "Vui lòng chọn kỳ")
		@Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Kỳ phải có dạng YYYY-MM")
		String period,

		Boolean allowMissingMeters
) {
}
