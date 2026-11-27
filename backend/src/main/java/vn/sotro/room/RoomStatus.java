package vn.sotro.room;

public enum RoomStatus {

	/** Phòng trống, có thể cho thuê. */
	EMPTY,

	/** Đang có hợp đồng thuê. Chỉ hệ thống tự đặt khi tạo/kết thúc hợp đồng. */
	OCCUPIED,

	/** Đang bảo trì, chưa cho thuê. */
	MAINTENANCE

}
