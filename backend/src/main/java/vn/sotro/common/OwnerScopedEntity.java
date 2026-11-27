package vn.sotro.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * Entity nghiệp vụ thuộc về một chủ trọ. Cột owner_id được gán khi tạo và không bao giờ đổi,
 * giá trị luôn lấy từ người đăng nhập (JWT), không lấy từ request.
 */
@MappedSuperclass
public abstract class OwnerScopedEntity extends BaseEntity {

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	protected OwnerScopedEntity() {
	}

	protected OwnerScopedEntity(Long ownerId) {
		this.ownerId = ownerId;
	}

	public Long getOwnerId() {
		return ownerId;
	}

}
