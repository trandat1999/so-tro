package vn.sotro.contract.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.sotro.common.VndAmount;

/**
 * allowMissingMeters: nếu kỳ trả phòng chưa chốt điện nước, đặt true để lập hóa đơn cuối tạm (không có dòng điện nước).
 * Mặc định là không cho phép: khi thiếu chỉ số, việc trả phòng bị hủy để chủ trọ chốt chỉ số trước.
 */
public record EndContractRequest(
		@NotNull(message = "Vui lòng chọn ngày trả phòng")
		LocalDate endDate,

		/** Chi phí khác trừ vào tiền cọc (sửa chữa, mất đồ...). Nhập 0 nếu không có. */
		@VndAmount
		BigDecimal otherCharges,

		Boolean allowMissingMeters
) {
}
