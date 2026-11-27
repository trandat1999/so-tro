package vn.sotro.tenant;

/**
 * Điểm mở rộng: feature khác (hợp đồng) chặn việc xóa khách đã từng thuê để giữ lịch sử.
 * Ném {@link vn.sotro.common.BusinessException} nếu không cho xóa.
 */
public interface TenantDeletionGuard {

	void assertDeletable(Long ownerId, Long tenantId);

}
