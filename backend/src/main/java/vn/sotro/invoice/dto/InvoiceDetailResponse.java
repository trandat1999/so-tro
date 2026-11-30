package vn.sotro.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import vn.sotro.invoice.Invoice;
import vn.sotro.invoice.InvoiceLine;
import vn.sotro.invoice.InvoiceStatus;
import vn.sotro.invoice.LineType;

public record InvoiceDetailResponse(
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
		LocalDate billedTo,
		String publicToken,
		/** Công nợ còn lại của hóa đơn này đã chuyển sang hóa đơn kỳ sau (có hóa đơn kỳ sau VÀ còn nợ). */
		boolean carriedOver,
		String carriedToPeriod,
		List<Line> lines
) {

	public record Line(LineType type, String description, String unit, BigDecimal quantity, BigDecimal unitPrice,
			BigDecimal amount) {
	}

	/** @param nextPeriod kỳ sớm nhất sau kỳ của hóa đơn (cùng hợp đồng), null nếu chưa có */
	public static InvoiceDetailResponse from(Invoice invoice, String roomCode, String nextPeriod) {
		String carriedToPeriod = invoice.carriedToPeriod(nextPeriod);
		List<Line> lines = invoice.getLines().stream()
				.map(InvoiceDetailResponse::toLine)
				.toList();
		return new InvoiceDetailResponse(invoice.getId(), invoice.getContractId(), invoice.getRoomId(), roomCode,
				invoice.getPeriod(), invoice.getTotalAmount(), invoice.getPaidAmount(), invoice.outstanding(),
				invoice.getStatus(), invoice.getDueDate(), invoice.getBilledTo(), invoice.getPublicToken(), carriedToPeriod != null, carriedToPeriod, lines);
	}

	private static Line toLine(InvoiceLine line) {
		return new Line(line.getType(), line.getDescription(), line.getUnit(), line.getQuantity(),
				line.getUnitPrice(), line.getAmount());
	}

}
