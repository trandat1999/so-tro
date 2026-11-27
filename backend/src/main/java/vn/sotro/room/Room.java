package vn.sotro.room;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import vn.sotro.common.OwnerScopedEntity;

@Entity
@Table(name = "room")
public class Room extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "property_id", nullable = false, updatable = false)
	private Long propertyId;

	@Column(nullable = false, length = 20)
	private String code;

	@Column(nullable = false)
	private int floor;

	@Column(precision = 6, scale = 2)
	private BigDecimal area;

	@Column(name = "base_price", nullable = false, precision = 12, scale = 0)
	private BigDecimal basePrice;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RoomStatus status;

	@Column(length = 500)
	private String note;

	protected Room() {
	}

	public Room(Long ownerId, Long propertyId, String code, int floor, BigDecimal area, BigDecimal basePrice,
			RoomStatus status, String note) {
		super(ownerId);
		this.propertyId = propertyId;
		this.status = status;
		updateDetails(code, floor, area, basePrice, note);
	}

	/** Cập nhật thông tin mô tả. Trạng thái đổi riêng qua {@link #changeStatus} vì có quy tắc nghiệp vụ. */
	public void updateDetails(String code, int floor, BigDecimal area, BigDecimal basePrice, String note) {
		this.code = code;
		this.floor = floor;
		this.area = area;
		this.basePrice = basePrice;
		this.note = note;
	}

	public void changeStatus(RoomStatus status) {
		this.status = status;
	}

	public boolean isOccupied() {
		return status == RoomStatus.OCCUPIED;
	}

	public Long getId() {
		return id;
	}

	public Long getPropertyId() {
		return propertyId;
	}

	public String getCode() {
		return code;
	}

	public int getFloor() {
		return floor;
	}

	public BigDecimal getArea() {
		return area;
	}

	public BigDecimal getBasePrice() {
		return basePrice;
	}

	public RoomStatus getStatus() {
		return status;
	}

	public String getNote() {
		return note;
	}

}
