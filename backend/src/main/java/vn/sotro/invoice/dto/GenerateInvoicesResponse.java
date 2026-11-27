package vn.sotro.invoice.dto;

import java.util.List;

/**
 * Kết quả sinh hóa đơn kỳ. skippedPaid: phòng có hóa đơn đã thanh toán nên không tính lại.
 * meterWarnings: phòng được lập hóa đơn tạm, thiếu dòng điện/nước.
 */
public record GenerateInvoicesResponse(int created, int updated, List<String> skippedPaid,
		List<String> meterWarnings) {
}
