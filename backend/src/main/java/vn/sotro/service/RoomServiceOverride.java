package vn.sotro.service;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import vn.sotro.common.OwnerScopedEntity;

/** Đơn giá dịch vụ ghi đè cho một phòng. Không có dòng thì phòng dùng giá của nhà. */
@Entity
@Table(name = "room_service_override")
public class RoomServiceOverride extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private Long roomId;

	@Column(name = "service_id", nullable = false, updatable = false)
	private Long serviceId;

	@Column(name = "unit_price", nullable = false, precision = 12, scale = 0)
	private BigDecimal unitPrice;

	protected RoomServiceOverride() {
	}

	public RoomServiceOverride(Long ownerId, Long roomId, Long serviceId, BigDecimal unitPrice) {
		super(ownerId);
		this.roomId = roomId;
		this.serviceId = serviceId;
		this.unitPrice = unitPrice;
	}

	public void changePrice(BigDecimal unitPrice) {
		this.unitPrice = unitPrice;
	}

	public Long getId() {
		return id;
	}

	public Long getRoomId() {
		return roomId;
	}

	public Long getServiceId() {
		return serviceId;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

}
