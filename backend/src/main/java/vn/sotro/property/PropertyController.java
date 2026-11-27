package vn.sotro.property;

import jakarta.validation.Valid;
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
import vn.sotro.common.PageParams;
import vn.sotro.common.PageResponse;
import vn.sotro.property.dto.PropertyRequest;
import vn.sotro.property.dto.PropertyResponse;

@RestController
@RequestMapping("/api/v1/properties")
public class PropertyController {

	private final PropertyService propertyService;

	public PropertyController(PropertyService propertyService) {
		this.propertyService = propertyService;
	}

	@GetMapping
	PageResponse<PropertyResponse> list(@CurrentOwnerId Long ownerId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return propertyService.list(ownerId, PageParams.of(page, size));
	}

	@GetMapping("/{propertyId}")
	PropertyResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId) {
		return propertyService.get(ownerId, propertyId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	PropertyResponse create(@CurrentOwnerId Long ownerId, @Valid @RequestBody PropertyRequest request) {
		return propertyService.create(ownerId, request);
	}

	@PutMapping("/{propertyId}")
	PropertyResponse update(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId,
			@Valid @RequestBody PropertyRequest request) {
		return propertyService.update(ownerId, propertyId, request);
	}

	@DeleteMapping("/{propertyId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId) {
		propertyService.delete(ownerId, propertyId);
	}

}
