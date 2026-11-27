package vn.sotro.service;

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

/** Dịch vụ tính tiền của một cơ sở (bảng {@code service}). Loại dịch vụ không đổi sau khi tạo. */
@Entity
@Table(name = "service")
public class ServiceItem extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "property_id", nullable = false, updatable = false)
	private Long propertyId;

	@Column(nullable = false, length = 100)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false, length = 20)
	private ServiceType type;

	@Column(nullable = false, length = 30)
	private String unit;

	@Column(name = "unit_price", nullable = false, precision = 12, scale = 0)
	private BigDecimal unitPrice;

	protected ServiceItem() {
	}

	public ServiceItem(Long ownerId, Long propertyId, String name, ServiceType type, String unit,
			BigDecimal unitPrice) {
		super(ownerId);
		this.propertyId = propertyId;
		this.type = type;
		update(name, unit, unitPrice);
	}

	public void update(String name, String unit, BigDecimal unitPrice) {
		this.name = name;
		this.unit = unit;
		this.unitPrice = unitPrice;
	}

	public Long getId() {
		return id;
	}

	public Long getPropertyId() {
		return propertyId;
	}

	public String getName() {
		return name;
	}

	public ServiceType getType() {
		return type;
	}

	public String getUnit() {
		return unit;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

}
