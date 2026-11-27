package vn.sotro.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Quyết toán khi trả phòng.
 * <ul>
 *   <li>finalInvoiceTotal: tổng hóa đơn của kỳ có ngày trả phòng (tiền phòng theo ngày + điện nước + dịch vụ + nợ cũ).</li>
 *   <li>outstandingAmount: tổng còn phải thu của mọi hóa đơn của hợp đồng, kể cả hóa đơn cuối.</li>
 *   <li>refundAmount = tiền cọc - outstandingAmount - chi phí khác. Âm nghĩa là khách còn phải trả thêm.</li>
 *   <li>missingMeters: phòng còn thiếu chỉ số điện nước kỳ trả (chỉ có khi chọn "tạo tạm").</li>
 * </ul>
 */
public record SettlementResponse(
		LocalDate endDate,
		BigDecimal finalInvoiceTotal,
		BigDecimal outstandingAmount,
		BigDecimal deposit,
		BigDecimal otherCharges,
		BigDecimal refundAmount,
		List<String> missingMeters
) {
}
