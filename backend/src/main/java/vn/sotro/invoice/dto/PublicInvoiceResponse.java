package vn.sotro.invoice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.sotro.invoice.InvoiceStatus;
import vn.sotro.invoice.LineType;
import vn.sotro.payment.PaymentMethod;

/**
 * Hóa đơn hiển thị cho khách thuê qua link công khai. Cố ý KHÔNG có tên, số điện thoại, CCCD của khách,
 * số điện thoại chủ trọ, ghi chú thanh toán, và mọi id nội bộ (hóa đơn, phòng, hợp đồng, chủ trọ).
 */
public record PublicInvoiceResponse(
		String roomCode,
		String propertyName,
		String period,
		LocalDate billedTo,
		LocalDate dueDate,
		InvoiceStatus status,
		BigDecimal totalAmount,
		BigDecimal paidAmount,
		BigDecimal outstandingAmount,
		List<Line> lines,
		List<PaymentItem> payments,
		/** Thông tin ngân hàng của cơ sở; null khi chủ trọ chưa nhập đủ tên ngân hàng và số tài khoản. */
		Bank bank,
		String transferContent,
		/** Link ảnh VietQR; null khi không thể hoặc không nên tạo (đã trả đủ, đã chuyển nợ, thiếu hoặc không nhận ra ngân hàng). */
		String qrImageUrl,
		boolean carriedOver,
		String carriedToPeriod
) {

	public record Line(LineType type, String description, BigDecimal quantity, BigDecimal unitPrice,
			BigDecimal amount) {
	}

	public record PaymentItem(Instant paidAt, PaymentMethod method, BigDecimal amount) {
	}

	public record Bank(String bankName, String bankAccount, String bankAccountName) {
	}

}
