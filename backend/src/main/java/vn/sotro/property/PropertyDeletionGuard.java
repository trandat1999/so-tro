package vn.sotro.property;

import vn.sotro.common.BusinessException;

/**
 * Điểm mở rộng: feature khác cài đặt interface này để chặn việc xóa cơ sở khi còn dữ liệu phụ thuộc
 * (ví dụ còn phòng). Ném {@link BusinessException} với thông báo thân thiện nếu không cho xóa.
 */
public interface PropertyDeletionGuard {

	void assertDeletable(Long ownerId, Long propertyId);

}
