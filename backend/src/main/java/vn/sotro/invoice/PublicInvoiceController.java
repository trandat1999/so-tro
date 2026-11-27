package vn.sotro.invoice;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.invoice.dto.PublicInvoiceResponse;

/** Endpoint công khai (không cần đăng nhập, có rate limit theo IP). Chỉ đọc. */
@RestController
@RequestMapping("/api/v1/public/invoices")
public class PublicInvoiceController {

	private final PublicInvoiceService publicInvoiceService;

	public PublicInvoiceController(PublicInvoiceService publicInvoiceService) {
		this.publicInvoiceService = publicInvoiceService;
	}

	@GetMapping("/{token}")
	ResponseEntity<PublicInvoiceResponse> get(@PathVariable String token) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				// Link chứa token bí mật: không cho công cụ tìm kiếm lập chỉ mục, không gửi token qua Referer.
				.header("X-Robots-Tag", "noindex, nofollow")
				.header("Referrer-Policy", "no-referrer")
				.body(publicInvoiceService.get(token));
	}

}
