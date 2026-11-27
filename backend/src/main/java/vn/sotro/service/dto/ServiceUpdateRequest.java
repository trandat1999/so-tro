package vn.sotro.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import vn.sotro.common.VndAmount;

/** Cập nhật dịch vụ: không cho đổi loại dịch vụ và cơ sở. */
public record ServiceUpdateRequest(
		@NotBlank(message = "Vui lòng nhập tên dịch vụ")
		@Size(max = 100, message = "Tên dịch vụ không được quá 100 ký tự")
		String name,

		@NotBlank(message = "Vui lòng nhập đơn vị tính")
		@Size(max = 30, message = "Đơn vị tính không được quá 30 ký tự")
		String unit,

		@VndAmount(message = "Đơn giá phải là số nguyên không âm")
		BigDecimal unitPrice
) {
}
