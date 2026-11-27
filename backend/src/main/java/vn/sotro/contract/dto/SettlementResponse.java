package vn.sotro.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Quyết toán khi trả phòng.
 * <p>{@code refundAmount} = tiền cọc - tiền phòng tháng trả (theo ngày) - chi phí khác. Âm nghĩa là khách còn phải trả thêm.
 * <p>Phiên bản hiện tại CHƯA cộng điện nước cuối kỳ và công nợ kỳ trước: sẽ bổ sung khi có hóa đơn (giai đoạn 6-7).
 */
public record SettlementResponse(
		LocalDate endDate,
		BigDecimal finalRent,
		BigDecimal deposit,
		BigDecimal otherCharges,
		BigDecimal refundAmount
) {
}
