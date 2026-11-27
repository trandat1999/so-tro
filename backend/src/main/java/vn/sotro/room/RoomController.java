package vn.sotro.room;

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
import vn.sotro.room.dto.RoomRequest;
import vn.sotro.room.dto.RoomResponse;

@RestController
@RequestMapping("/api/v1/properties/{propertyId}/rooms")
public class RoomController {

	private final RoomService roomService;

	public RoomController(RoomService roomService) {
		this.roomService = roomService;
	}

	@GetMapping
	PageResponse<RoomResponse> list(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId,
			@RequestParam(required = false) RoomStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return roomService.list(ownerId, propertyId, status, PageParams.of(page, size));
	}

	@GetMapping("/{roomId}")
	RoomResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId, @PathVariable Long roomId) {
		return roomService.get(ownerId, propertyId, roomId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	RoomResponse create(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId,
			@Valid @RequestBody RoomRequest request) {
		return roomService.create(ownerId, propertyId, request);
	}

	@PutMapping("/{roomId}")
	RoomResponse update(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId, @PathVariable Long roomId,
			@Valid @RequestBody RoomRequest request) {
		return roomService.update(ownerId, propertyId, roomId, request);
	}

	@DeleteMapping("/{roomId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long propertyId, @PathVariable Long roomId) {
		roomService.delete(ownerId, propertyId, roomId);
	}

}
