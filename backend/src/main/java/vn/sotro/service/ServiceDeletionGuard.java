package vn.sotro.service;

/**
 * Điểm mở rộng: feature khác (chỉ số điện nước) chặn việc xóa dịch vụ đã có dữ liệu ghi nhận.
 * Ném {@link vn.sotro.common.BusinessException} nếu không cho xóa.
 */
public interface ServiceDeletionGuard {

	void assertDeletable(Long ownerId, Long serviceId);

}
