package vn.sotro.room;

/**
 * Điểm mở rộng: feature khác (hợp đồng) chặn việc xóa phòng đã từng có hợp đồng để giữ lịch sử.
 * Ném {@link vn.sotro.common.BusinessException} nếu không cho xóa.
 */
public interface RoomDeletionGuard {

	void assertDeletable(Long ownerId, Long roomId);

}
