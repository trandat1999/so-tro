package vn.sotro.service;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.service.dto.RoomServicePriceResponse;
import vn.sotro.service.dto.RoomServicePriceUpdateRequest;

@RestController
@RequestMapping("/api/v1/properties/{propertyId}/rooms/{roomId}/service-prices")
public class RoomServicePriceController {

	private final RoomServicePriceService prices;

	public RoomServicePriceController(RoomServicePriceService prices) {
		this.prices = prices;
	}

	@GetMapping
	List<RoomServicePriceResponse> list(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId,
			@PathVariable Long roomId) {
		return prices.list(ownerId, propertyId, roomId);
	}

	@PutMapping
	List<RoomServicePriceResponse> replace(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId,
			@PathVariable Long roomId, @Valid @RequestBody RoomServicePriceUpdateRequest request) {
		return prices.replace(ownerId, propertyId, roomId, request);
	}

}
