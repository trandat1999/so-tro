package vn.sotro.tenant;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.common.PageParams;
import vn.sotro.common.PageResponse;
import vn.sotro.tenant.dto.TenantRequest;
import vn.sotro.tenant.dto.TenantResponse;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantController {

	private final TenantService tenantService;
	private final TenantExportService exportService;

	public TenantController(TenantService tenantService, TenantExportService exportService) {
		this.tenantService = tenantService;
		this.exportService = exportService;
	}

	@GetMapping
	PageResponse<TenantResponse> list(@CurrentOwnerId Long ownerId,
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return tenantService.list(ownerId, q, PageParams.of(page, size));
	}

	/** Danh sách khách đang ở (hợp đồng hiệu lực) của một cơ sở, dạng CSV để khai báo tạm trú. */
	@GetMapping("/export")
	ResponseEntity<byte[]> export(@CurrentOwnerId Long ownerId, @RequestParam Long propertyId,
			@RequestParam(required = false) String delimiter) {
		char separator = TenantExportService.requireDelimiter(delimiter);
		byte[] body = exportService.exportActiveTenants(ownerId, propertyId, separator);
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"khai-bao-tam-tru.csv\"")
				.header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(body);
	}

	@GetMapping("/{tenantId}")
	TenantResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long tenantId) {
		return tenantService.get(ownerId, tenantId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	TenantResponse create(@CurrentOwnerId Long ownerId, @Valid @RequestBody TenantRequest request) {
		return tenantService.create(ownerId, request);
	}

	@PutMapping("/{tenantId}")
	TenantResponse update(@CurrentOwnerId Long ownerId, @PathVariable Long tenantId,
			@Valid @RequestBody TenantRequest request) {
		return tenantService.update(ownerId, tenantId, request);
	}

	@DeleteMapping("/{tenantId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long tenantId) {
		tenantService.delete(ownerId, tenantId);
	}

}
