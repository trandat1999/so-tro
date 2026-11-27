package vn.sotro.meter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import vn.sotro.common.OwnerScopedEntity;

/** Chỉ số của một phòng, một dịch vụ (điện hoặc nước) trong một kỳ. Mỗi cặp (phòng, dịch vụ, kỳ) một dòng. */
@Entity
@Table(name = "meter_reading")
public class MeterReading extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private Long roomId;

	@Column(name = "service_id", nullable = false, updatable = false)
	private Long serviceId;

	@Column(nullable = false, length = 7, updatable = false)
	private String period;

	@Column(name = "previous_value", nullable = false, precision = 12, scale = 2)
	private BigDecimal previousValue;

	@Column(name = "current_value", nullable = false, precision = 12, scale = 2)
	private BigDecimal currentValue;

	@Column(name = "is_meter_replaced", nullable = false)
	private boolean replaced;

	@Column(name = "old_meter_final_value", precision = 12, scale = 2)
	private BigDecimal oldMeterFinalValue;

	@Column(name = "new_meter_start_value", precision = 12, scale = 2)
	private BigDecimal newMeterStartValue;

	protected MeterReading() {
	}

	public MeterReading(Long ownerId, Long roomId, Long serviceId, String period, MeterValues values) {
		super(ownerId);
		this.roomId = roomId;
		this.serviceId = serviceId;
		this.period = period;
		apply(values);
	}

	/** Ghi đè các chỉ số khi chốt lại cùng kỳ. Các giá trị đã được kiểm tra ở service. */
	public void apply(MeterValues values) {
		this.previousValue = values.previous();
		this.currentValue = values.current();
		this.replaced = values.replaced();
		this.oldMeterFinalValue = values.oldMeterFinal();
		this.newMeterStartValue = values.newMeterStart();
	}

	public MeterValues values() {
		return new MeterValues(previousValue, currentValue, replaced, oldMeterFinalValue, newMeterStartValue);
	}

	public BigDecimal consumption() {
		return values().consumption();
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

	public String getPeriod() {
		return period;
	}

	public BigDecimal getPreviousValue() {
		return previousValue;
	}

	public BigDecimal getCurrentValue() {
		return currentValue;
	}

	public boolean isReplaced() {
		return replaced;
	}

	public BigDecimal getOldMeterFinalValue() {
		return oldMeterFinalValue;
	}

	public BigDecimal getNewMeterStartValue() {
		return newMeterStartValue;
	}

}
