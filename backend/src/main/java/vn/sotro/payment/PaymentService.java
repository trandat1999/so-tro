package vn.sotro.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.common.Texts;
import vn.sotro.invoice.Invoice;
import vn.sotro.invoice.InvoiceRepository;
import vn.sotro.payment.dto.PaymentResponse;
import vn.sotro.payment.dto.RecordPaymentRequest;

/**
 * Thu tiền và hoàn tác thu tiền. Mọi thay đổi đều khóa hóa đơn trước, rồi tính lại số đã thu từ các lần còn hiệu lực.
 * Không cho thu vượt số còn nợ: nếu thu dư thì phải báo lỗi rõ ràng.
 */
@Service
@Transactional(readOnly = true)
public class PaymentService {

	private static final String DEPOSIT_NOTE = "Trừ cọc khi trả phòng";

	private final PaymentRepository payments;
	private final InvoiceRepository invoices;
	private final Clock clock;

	public PaymentService(PaymentRepository payments, InvoiceRepository invoices, Clock clock) {
		this.payments = payments;
		this.invoices = invoices;
		this.clock = clock;
	}

	public List<PaymentResponse> list(Long ownerId, Long invoiceId) {
		requireInvoice(ownerId, invoiceId);
		return payments.findByOwnerIdAndInvoiceIdOrderByPaidAtAscIdAsc(ownerId, invoiceId).stream()
				.map(PaymentResponse::from)
				.toList();
	}

	@Transactional
	public PaymentResponse record(Long ownerId, Long invoiceId, RecordPaymentRequest request) {
		Invoice invoice = lockInvoice(ownerId, invoiceId);
		requireLatestPeriod(ownerId, invoice);
		BigDecimal amount = request.amount();
		if (request.method() == PaymentMethod.DEPOSIT) {
			throw BusinessException.badRequest("INVALID_METHOD",
					"Trừ cọc do hệ thống ghi khi kết thúc hợp đồng, không ghi tay được");
		}
		if (amount.signum() <= 0) {
			throw BusinessException.badRequest("INVALID_AMOUNT", "Số tiền thu phải lớn hơn 0");
		}
		if (amount.compareTo(invoice.outstanding()) > 0) {
			throw BusinessException.conflict("PAYMENT_EXCEEDS_DEBT",
					"Số tiền vượt quá số còn nợ (" + invoice.outstanding().toPlainString() + "đ)");
		}
		Instant paidAt = request.paidAt() != null ? request.paidAt() : Instant.now(clock);
		Payment payment = payments.save(new Payment(ownerId, invoiceId, amount, request.method(), paidAt,
				Texts.blankToNull(request.note())));
		invoice.applyPaidAmount(payments.sumByInvoice(ownerId, invoiceId));
		return PaymentResponse.from(payment);
	}

	/**
	 * Trừ tiền cọc vào hóa đơn cuối khi kết thúc hợp đồng. Gọi từ luồng trả phòng, trong cùng giao dịch.
	 * Số tiền không được vượt số còn nợ của hóa đơn (đã kiểm tra ở nơi gọi).
	 */
	@Transactional
	public void applyDeposit(Long ownerId, Long invoiceId, BigDecimal amount) {
		if (amount.signum() <= 0) {
			return;
		}
		Invoice invoice = lockInvoice(ownerId, invoiceId);
		if (amount.compareTo(invoice.outstanding()) > 0) {
			throw BusinessException.conflict("PAYMENT_EXCEEDS_DEBT", "Tiền cọc vượt quá số còn nợ của hóa đơn cuối");
		}
		payments.save(new Payment(ownerId, invoiceId, amount, PaymentMethod.DEPOSIT, Instant.now(clock),
				DEPOSIT_NOTE));
		invoice.applyPaidAmount(payments.sumByInvoice(ownerId, invoiceId));
	}

	/** Xóa mềm một lần thu tiền, số nợ của hóa đơn được tính lại. */
	@Transactional
	public void delete(Long ownerId, Long paymentId) {
		Payment payment = payments.findByIdAndOwnerId(paymentId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("PAYMENT_NOT_FOUND", "Không tìm thấy lần thu tiền"));
		if (payment.getMethod() == PaymentMethod.DEPOSIT) {
			throw BusinessException.conflict("DEPOSIT_NOT_DELETABLE",
					"Khoản trừ cọc không xóa được. Hãy kiểm tra lại quyết toán hợp đồng");
		}
		Invoice invoice = lockInvoice(ownerId, payment.getInvoiceId());
		requireLatestPeriod(ownerId, invoice);
		payment.softDelete(Instant.now(clock));
		payments.save(payment);
		// Truy vấn tổng bên dưới chạy sau khi Hibernate tự flush thay đổi deleted_at.
		invoice.applyPaidAmount(payments.sumByInvoice(ownerId, invoice.getId()));
	}

	private Invoice lockInvoice(Long ownerId, Long invoiceId) {
		return invoices.lockByIdAndOwnerId(invoiceId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn"));
	}

	/**
	 * Hóa đơn đã có kỳ sau thì công nợ của nó đã nằm trong hóa đơn kỳ sau. Thu hoặc hủy thu ở đây sẽ làm lệch số nợ đó,
	 * nên chỉ cho thu ở hóa đơn mới nhất của hợp đồng.
	 */
	private void requireLatestPeriod(Long ownerId, Invoice invoice) {
		if (invoices.existsByOwnerIdAndContractIdAndPeriodGreaterThan(ownerId, invoice.getContractId(),
				invoice.getPeriod())) {
			throw BusinessException.conflict("INVOICE_CARRIED_OVER",
					"Hóa đơn này đã chuyển công nợ sang kỳ sau. Hãy thu tiền trên hóa đơn kỳ sau");
		}
	}

	private void requireInvoice(Long ownerId, Long invoiceId) {
		if (invoices.findByIdAndOwnerId(invoiceId, ownerId).isEmpty()) {
			throw BusinessException.notFound("INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn");
		}
	}

}
