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
		LocalDate dueDate
) {

	public static InvoiceSummaryResponse from(Invoice invoice, String roomCode) {
		return new InvoiceSummaryResponse(invoice.getId(), invoice.getContractId(), invoice.getRoomId(), roomCode,
				invoice.getPeriod(), invoice.getTotalAmount(), invoice.getPaidAmount(), invoice.outstanding(),
				invoice.getStatus(), invoice.getDueDate());
	}

}
