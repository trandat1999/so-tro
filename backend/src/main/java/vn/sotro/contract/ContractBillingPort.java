package vn.sotro.contract;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Cổng để hợp đồng nhờ feature hóa đơn tính hóa đơn cuối và số dư khi trả phòng.
 * Tách thành interface để {@code contract} không phụ thuộc trực tiếp vào {@code invoice}.
 */
public interface ContractBillingPort {

	/**
	 * @param finalInvoiceTotal tổng hóa đơn của kỳ có ngày trả phòng
	 * @param outstandingAmount tổng còn phải thu của mọi hóa đơn của hợp đồng (kể cả hóa đơn cuối)
	 * @param missingMeters các phòng/dịch vụ còn thiếu chỉ số trong kỳ trả phòng (rỗng nếu đủ)
	 * @param finalInvoiceId id hóa đơn cuối đã ghi (null khi chỉ xem trước)
	 */
	record SettlementFigures(BigDecimal finalInvoiceTotal, BigDecimal outstandingAmount, List<String> missingMeters,
			Long finalInvoiceId) {
	}

	/** Xem trước, không ghi dữ liệu. */
	SettlementFigures previewEnd(Long ownerId, Long contractId, LocalDate endDate);

	/**
	 * Lập hoặc cập nhật hóa đơn cuối (nếu chưa có thanh toán). Thiếu chỉ số mà không cho phép thì ném lỗi
	 * và giao dịch sẽ bị hủy. Công nợ kỳ trước đã nằm trong hóa đơn cuối nên {@code outstandingAmount} chỉ là của hóa đơn này.
	 */
	SettlementFigures finalizeEnd(Long ownerId, Long contractId, LocalDate endDate, boolean allowMissingMeters);

	boolean hasInvoices(Long ownerId, Long contractId);

}
