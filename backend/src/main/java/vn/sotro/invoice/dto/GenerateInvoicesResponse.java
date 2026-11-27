package vn.sotro.invoice.dto;

import java.util.List;

/**
 * Kết quả sinh hóa đơn kỳ. skippedPaid: phòng có hóa đơn đã thanh toán nên không tính lại.
 * skippedLaterPeriod: hợp đồng đã có hóa đơn kỳ sau (công nợ đã chuyển đi) nên không lập lại kỳ cũ.
 * meterWarnings: phòng được lập hóa đơn tạm, thiếu dòng điện/nước.
 */
public record GenerateInvoicesResponse(int created, int updated, List<String> skippedPaid,
		List<String> skippedLaterPeriod, List<String> meterWarnings) {
}
