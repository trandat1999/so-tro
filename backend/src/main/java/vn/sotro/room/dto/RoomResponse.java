package vn.sotro.room.dto;

import java.math.BigDecimal;
import vn.sotro.room.Room;
import vn.sotro.room.RoomStatus;

public record RoomResponse(
		Long id,
		Long propertyId,
		String code,
		int floor,
		BigDecimal area,
		BigDecimal basePrice,
		RoomStatus status,
		String note
) {

	public static RoomResponse from(Room room) {
		return new RoomResponse(room.getId(), room.getPropertyId(), room.getCode(), room.getFloor(),
				room.getArea(), room.getBasePrice(), room.getStatus(), room.getNote());
	}

}
