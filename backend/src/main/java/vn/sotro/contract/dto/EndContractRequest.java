package vn.sotro.contract.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.sotro.common.VndAmount;

public record EndContractRequest(
		@NotNull(message = "Vui lòng chọn ngày trả phòng")
		LocalDate endDate,

		/** Chi phí khác trừ vào tiền cọc (sửa chữa, mất đồ...). Nhập 0 nếu không có. */
		@VndAmount
		BigDecimal otherCharges
) {
}
