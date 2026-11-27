package vn.sotro.invoice;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.common.PageParams;
import vn.sotro.common.PageResponse;
import vn.sotro.invoice.dto.GenerateInvoicesRequest;
import vn.sotro.invoice.dto.GenerateInvoicesResponse;
import vn.sotro.invoice.dto.InvoiceDetailResponse;
import vn.sotro.invoice.dto.InvoiceSummaryResponse;
import vn.sotro.invoice.dto.RoomDebtResponse;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

	private final InvoiceService invoiceService;

	public InvoiceController(InvoiceService invoiceService) {
		this.invoiceService = invoiceService;
	}

	@PostMapping("/generate")
	GenerateInvoicesResponse generate(@CurrentOwnerId Long ownerId, @Valid @RequestBody GenerateInvoicesRequest request) {
		return invoiceService.generate(ownerId, request.propertyId(), request.period(),
				Boolean.TRUE.equals(request.allowMissingMeters()));
	}

	@GetMapping
	PageResponse<InvoiceSummaryResponse> list(@CurrentOwnerId Long ownerId,
			@RequestParam Long propertyId,
			@RequestParam(required = false) String period,
			@RequestParam(required = false) InvoiceStatus status,
			@RequestParam(defaultValue = "false") boolean openOnly,
			@RequestParam(required = false) Long roomId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return invoiceService.list(ownerId, propertyId, period, status, openOnly, roomId, PageParams.of(page, size));
	}

	@GetMapping("/debts")
	List<RoomDebtResponse> debts(@CurrentOwnerId Long ownerId, @RequestParam Long propertyId) {
		return invoiceService.debts(ownerId, propertyId);
	}

	@GetMapping("/{invoiceId}")
	InvoiceDetailResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long invoiceId) {
		return invoiceService.get(ownerId, invoiceId);
	}

}
