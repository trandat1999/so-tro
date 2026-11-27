package vn.sotro.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import vn.sotro.payment.Payment;
import vn.sotro.payment.PaymentMethod;

public record PaymentResponse(
		Long id,
		Long invoiceId,
		BigDecimal amount,
		PaymentMethod method,
		Instant paidAt,
		String note
) {

	public static PaymentResponse from(Payment payment) {
		return new PaymentResponse(payment.getId(), payment.getInvoiceId(), payment.getAmount(), payment.getMethod(),
				payment.getPaidAt(), payment.getNote());
	}

}
