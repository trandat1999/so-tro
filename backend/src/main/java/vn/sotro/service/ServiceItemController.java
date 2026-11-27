package vn.sotro.service;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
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
import vn.sotro.service.dto.ServiceCreateRequest;
import vn.sotro.service.dto.ServiceResponse;
import vn.sotro.service.dto.ServiceUpdateRequest;

@RestController
@RequestMapping("/api/v1/services")
public class ServiceItemController {

	private final ServiceItemService serviceItemService;

	public ServiceItemController(ServiceItemService serviceItemService) {
		this.serviceItemService = serviceItemService;
	}

	/** Mỗi cơ sở chỉ có vài dịch vụ nên trả về toàn bộ danh sách, không phân trang. */
	@GetMapping
	List<ServiceResponse> list(@CurrentOwnerId Long ownerId, @RequestParam Long propertyId) {
		return serviceItemService.list(ownerId, propertyId);
	}

	@GetMapping("/{serviceId}")
	ServiceResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long serviceId) {
		return serviceItemService.get(ownerId, serviceId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ServiceResponse create(@CurrentOwnerId Long ownerId, @Valid @RequestBody ServiceCreateRequest request) {
		return serviceItemService.create(ownerId, request);
	}

	@PutMapping("/{serviceId}")
	ServiceResponse update(@CurrentOwnerId Long ownerId, @PathVariable Long serviceId,
			@Valid @RequestBody ServiceUpdateRequest request) {
		return serviceItemService.update(ownerId, serviceId, request);
	}

	@DeleteMapping("/{serviceId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long serviceId) {
		serviceItemService.delete(ownerId, serviceId);
	}

}
