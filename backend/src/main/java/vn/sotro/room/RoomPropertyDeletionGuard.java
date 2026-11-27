package vn.sotro.room;

import org.springframework.stereotype.Component;
import vn.sotro.common.BusinessException;
import vn.sotro.property.PropertyDeletionGuard;

/** Không cho xóa cơ sở khi còn phòng. */
@Component
class RoomPropertyDeletionGuard implements PropertyDeletionGuard {

	private final RoomRepository rooms;

	RoomPropertyDeletionGuard(RoomRepository rooms) {
		this.rooms = rooms;
	}

	@Override
	public void assertDeletable(Long ownerId, Long propertyId) {
		if (rooms.existsByOwnerIdAndPropertyId(ownerId, propertyId)) {
			throw BusinessException.conflict("PROPERTY_HAS_ROOMS",
					"Cơ sở còn phòng, hãy xóa hết phòng trước khi xóa cơ sở");
		}
	}

}
