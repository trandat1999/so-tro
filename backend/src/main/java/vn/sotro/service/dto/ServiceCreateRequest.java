package vn.sotro.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import vn.sotro.common.VndAmount;
import vn.sotro.service.ServiceType;

public record ServiceCreateRequest(
		@NotNull(message = "Vui lòng chọn cơ sở")
		Long propertyId,

		@NotBlank(message = "Vui lòng nhập tên dịch vụ")
		@Size(max = 100, message = "Tên dịch vụ không được quá 100 ký tự")
		String name,

		@NotNull(message = "Vui lòng chọn loại dịch vụ")
		ServiceType type,

		@NotBlank(message = "Vui lòng nhập đơn vị tính")
		@Size(max = 30, message = "Đơn vị tính không được quá 30 ký tự")
		String unit,

		@VndAmount(message = "Đơn giá phải là số nguyên không âm")
		BigDecimal unitPrice
) {
}
