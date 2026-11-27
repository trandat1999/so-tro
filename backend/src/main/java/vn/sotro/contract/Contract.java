package vn.sotro.contract;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.SQLRestriction;
import vn.sotro.common.OwnerScopedEntity;

/**
 * Hợp đồng thuê phòng. Hợp đồng đã xóa mềm (deleted_at) bị ẩn khỏi mọi truy vấn qua {@link SQLRestriction}.
 */
@Entity
@Table(name = "contract")
@SQLRestriction("deleted_at IS NULL")
public class Contract extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private Long roomId;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "end_date")
	private LocalDate endDate;

	/** Ngày dự kiến hết hạn (tùy chọn). Không dùng để tính tiền, khác với {@link #endDate}. */
	@Column(name = "planned_end_date")
	private LocalDate plannedEndDate;

	@Column(name = "rent_price", nullable = false, precision = 12, scale = 0)
	private BigDecimal rentPrice;

	@Column(nullable = false, precision = 12, scale = 0)
	private BigDecimal deposit;

	@Column(name = "billing_day", nullable = false)
	private int billingDay;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ContractStatus status;

	@Column(name = "ended_at")
	private Instant endedAt;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	protected Contract() {
	}

	public Contract(Long ownerId, Long roomId, LocalDate startDate, BigDecimal rentPrice, BigDecimal deposit,
			int billingDay, LocalDate plannedEndDate) {
		super(ownerId);
		this.roomId = roomId;
		this.startDate = startDate;
		this.status = ContractStatus.ACTIVE;
		update(rentPrice, deposit, billingDay, plannedEndDate);
	}

	/** Chỉ áp dụng cho hợp đồng đang hiệu lực (service kiểm tra trước). */
	public void update(BigDecimal rentPrice, BigDecimal deposit, int billingDay, LocalDate plannedEndDate) {
		this.rentPrice = rentPrice;
		this.deposit = deposit;
		this.billingDay = billingDay;
		this.plannedEndDate = plannedEndDate;
	}

	public void end(LocalDate endDate, Instant at) {
		this.endDate = endDate;
		this.status = ContractStatus.ENDED;
		this.endedAt = at;
	}

	public void softDelete(Instant at) {
		this.deletedAt = at;
	}

	public boolean isActive() {
		return status == ContractStatus.ACTIVE;
	}

	public Long getId() {
		return id;
	}

	public Long getRoomId() {
		return roomId;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public LocalDate getPlannedEndDate() {
		return plannedEndDate;
	}

	public BigDecimal getRentPrice() {
		return rentPrice;
	}

	public BigDecimal getDeposit() {
		return deposit;
	}

	public int getBillingDay() {
		return billingDay;
	}

	public ContractStatus getStatus() {
		return status;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

}
