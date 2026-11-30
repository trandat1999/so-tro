package vn.sotro.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import vn.sotro.invoice.Invoice;
import vn.sotro.invoice.InvoiceStatus;

public record InvoiceSummaryResponse(
		Long id,
		Long contractId,
		Long roomId,
		String roomCode,
		String period,
		BigDecimal totalAmount,
		BigDecimal paidAmount,
		BigDecimal outstanding,
		InvoiceStatus status,
		LocalDate dueDate,
		/** Công nợ còn lại của hóa đơn này đã chuyển sang hóa đơn kỳ sau (có hóa đơn kỳ sau VÀ còn nợ). */
		boolean carriedOver,
		String carriedToPeriod
) {

	/** @param nextPeriod kỳ sớm nhất sau kỳ của hóa đơn (cùng hợp đồng), null nếu chưa có */
	public static InvoiceSummaryResponse from(Invoice invoice, String roomCode, String nextPeriod) {
		String carriedToPeriod = invoice.carriedToPeriod(nextPeriod);
		return new InvoiceSummaryResponse(invoice.getId(), invoice.getContractId(), invoice.getRoomId(), roomCode,
				invoice.getPeriod(), invoice.getTotalAmount(), invoice.getPaidAmount(), invoice.outstanding(),
				invoice.getStatus(), invoice.getDueDate(), carriedToPeriod != null, carriedToPeriod);
	}

}
