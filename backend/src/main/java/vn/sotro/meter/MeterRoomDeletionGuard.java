package vn.sotro.meter;

import org.springframework.stereotype.Component;
import vn.sotro.common.BusinessException;
import vn.sotro.room.RoomDeletionGuard;

/** Phòng đã có chỉ số điện nước thì không xóa được, để giữ lịch sử. */
@Component
class MeterRoomDeletionGuard implements RoomDeletionGuard {

	private final MeterReadingRepository readings;

	MeterRoomDeletionGuard(MeterReadingRepository readings) {
		this.readings = readings;
	}

	@Override
	public void assertDeletable(Long ownerId, Long roomId) {
		if (readings.countByOwnerIdAndRoomId(ownerId, roomId) > 0) {
			throw BusinessException.conflict("ROOM_HAS_METER_READINGS",
					"Phòng đã có chỉ số điện nước nên không thể xóa");
		}
	}

}
