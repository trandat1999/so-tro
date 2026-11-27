package vn.sotro.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Quyết toán khi trả phòng.
 * <ul>
 *   <li>finalInvoiceTotal: tổng hóa đơn của kỳ có ngày trả phòng (tiền phòng theo ngày + điện nước + dịch vụ + nợ cũ).</li>
 *   <li>outstandingAmount: số phải thu của hóa đơn cuối (đã gồm nợ kỳ trước), tính trước khi trừ cọc.</li>
 *   <li>depositApplied = min(tiền cọc, outstandingAmount): phần cọc trừ vào hóa đơn cuối (ghi thành khoản thu "trừ cọc").</li>
 *   <li>refundAmount = tiền cọc - depositApplied - chi phí khác. Âm nghĩa là khách còn phải trả thêm.
 *       Phần hóa đơn còn lại (nếu cọc không đủ) nằm trong outstandingAmount và công nợ phòng, không tính lặp vào đây.</li>
 *   <li>missingMeters: phòng còn thiếu chỉ số điện nước kỳ trả (chỉ có khi chọn "tạo tạm").</li>
 * </ul>
 */
public record SettlementResponse(
		LocalDate endDate,
		BigDecimal finalInvoiceTotal,
		BigDecimal outstandingAmount,
		BigDecimal deposit,
		BigDecimal depositApplied,
		BigDecimal otherCharges,
		BigDecimal refundAmount,
		List<String> missingMeters
) {
}
