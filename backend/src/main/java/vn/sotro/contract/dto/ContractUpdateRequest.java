package vn.sotro.contract.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import vn.sotro.common.VndAmount;

/** Chỉ sửa giá, cọc, ngày chốt và danh sách khách của hợp đồng đang hiệu lực. Phòng và ngày bắt đầu không đổi. */
public record ContractUpdateRequest(
		@VndAmount
		BigDecimal rentPrice,

		@VndAmount
		BigDecimal deposit,

		/** Ngày dự kiến hết hạn (tùy chọn). PUT thay thế toàn bộ: bỏ trống trường này hoặc gửi null đều xóa ngày. */
		LocalDate plannedEndDate,

		@NotNull(message = "Vui lòng nhập ngày chốt hóa đơn")
		@Min(value = 1, message = "Ngày chốt hóa đơn phải từ 1 đến 28")
		@Max(value = 28, message = "Ngày chốt hóa đơn phải từ 1 đến 28")
		Integer billingDay,

		@NotEmpty(message = "Vui lòng chọn ít nhất một khách thuê")
		@Size(max = 10, message = "Một hợp đồng tối đa 10 người")
		List<@NotNull Long> tenantIds,

		@NotNull(message = "Vui lòng chọn người đại diện")
		Long representativeTenantId
) {
}
