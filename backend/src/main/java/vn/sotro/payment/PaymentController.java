package vn.sotro.payment;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.payment.dto.PaymentResponse;
import vn.sotro.payment.dto.RecordPaymentRequest;

@RestController
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@GetMapping("/api/v1/invoices/{invoiceId}/payments")
	List<PaymentResponse> list(@CurrentOwnerId Long ownerId, @PathVariable Long invoiceId) {
		return paymentService.list(ownerId, invoiceId);
	}

	@PostMapping("/api/v1/invoices/{invoiceId}/payments")
	@ResponseStatus(HttpStatus.CREATED)
	PaymentResponse record(@CurrentOwnerId Long ownerId, @PathVariable Long invoiceId,
			@Valid @RequestBody RecordPaymentRequest request) {
		return paymentService.record(ownerId, invoiceId, request);
	}

	@DeleteMapping("/api/v1/payments/{paymentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long paymentId) {
		paymentService.delete(ownerId, paymentId);
	}

}
