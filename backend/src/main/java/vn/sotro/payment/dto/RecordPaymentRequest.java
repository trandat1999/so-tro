package vn.sotro.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import vn.sotro.common.VndAmount;
import vn.sotro.payment.PaymentMethod;

/** paidAt: thời điểm thu tiền (UTC). Bỏ trống thì lấy thời điểm hiện tại. */
public record RecordPaymentRequest(
		@VndAmount
		BigDecimal amount,

		@NotNull(message = "Vui lòng chọn hình thức thu")
		PaymentMethod method,

		Instant paidAt,

		@Size(max = 255, message = "Ghi chú không được quá 255 ký tự")
		String note
) {
}
