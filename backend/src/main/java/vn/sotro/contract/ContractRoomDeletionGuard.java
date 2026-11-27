package vn.sotro.contract;

import org.springframework.stereotype.Component;
import vn.sotro.common.BusinessException;
import vn.sotro.room.RoomDeletionGuard;

/** Phòng đã từng có hợp đồng (kể cả đã hủy) thì không được xóa, để giữ lịch sử thuê. */
@Component
class ContractRoomDeletionGuard implements RoomDeletionGuard {

	private final ContractRepository contracts;

	ContractRoomDeletionGuard(ContractRepository contracts) {
		this.contracts = contracts;
	}

	@Override
	public void assertDeletable(Long ownerId, Long roomId) {
		if (contracts.countByRoomIncludingDeleted(ownerId, roomId) > 0) {
			throw BusinessException.conflict("ROOM_HAS_CONTRACTS",
					"Phòng đã từng có hợp đồng nên không thể xóa. Hãy đổi trạng thái sang bảo trì nếu không dùng nữa");
		}
	}

}
