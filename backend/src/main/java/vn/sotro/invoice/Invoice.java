package vn.sotro.invoice;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.SQLRestriction;
import vn.sotro.common.OwnerScopedEntity;
import vn.sotro.invoice.InvoiceCalculator.Draft;

/**
 * Hóa đơn của một hợp đồng trong một kỳ. Chỉ được tính lại khi chưa có thanh toán nào.
 * Hóa đơn đã xóa mềm (deleted_at) bị ẩn khỏi mọi truy vấn qua {@link SQLRestriction}.
 */
@Entity
@Table(name = "invoice")
@SQLRestriction("deleted_at IS NULL")
public class Invoice extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "contract_id", nullable = false, updatable = false)
	private Long contractId;

	@Column(name = "room_id", nullable = false, updatable = false)
	private Long roomId;

	@Column(nullable = false, length = 7, updatable = false)
	private String period;

	@Column(name = "total_amount", nullable = false, precision = 12, scale = 0)
	private BigDecimal totalAmount;

	@Column(name = "paid_amount", nullable = false, precision = 12, scale = 0)
	private BigDecimal paidAmount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private InvoiceStatus status;

	@Column(name = "due_date", nullable = false)
	private LocalDate dueDate;

	/** Ngày cuối được tính tiền trong kỳ (ngày trả phòng nếu hợp đồng kết thúc giữa tháng). */
	@Column(name = "billed_to", nullable = false)
	private LocalDate billedTo;

	@Column(name = "public_token", nullable = false, length = 64, updatable = false)
	private String publicToken;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	@OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder ASC")
	private List<InvoiceLine> lines = new ArrayList<>();

	protected Invoice() {
	}

	Invoice(Long ownerId, Long contractId, Long roomId, String period, LocalDate dueDate, Draft draft) {
		super(ownerId);
		this.contractId = contractId;
		this.roomId = roomId;
		this.period = period;
		this.publicToken = PublicToken.generate();
		this.paidAmount = BigDecimal.ZERO;
		this.dueDate = dueDate;
		replaceDraft(draft, dueDate);
	}

	/** Thay toàn bộ dòng và tổng tiền theo bản tính mới. Chỉ gọi khi paidAmount = 0. */
	void replaceDraft(Draft draft, LocalDate newDueDate) {
		lines.clear();
		int order = 1;
		for (var line : draft.lines()) {
			lines.add(new InvoiceLine(this, line, order++));
		}
		this.totalAmount = draft.total();
		this.billedTo = draft.billedTo();
		this.dueDate = newDueDate;
		this.status = recalculatedStatus();
	}

	/** Số tiền còn phải thu. */
	public BigDecimal outstanding() {
		return totalAmount.subtract(paidAmount);
	}

	/**
	 * Kỳ của hóa đơn mà công nợ của hóa đơn này đã chuyển sang, hoặc null nếu chưa chuyển.
	 * "Đã chuyển nợ" nghĩa là có hóa đơn kỳ sau của cùng hợp đồng VÀ hóa đơn này còn nợ; hóa đơn đã trả đủ
	 * thì không có nợ nào để chuyển nên không bao giờ được coi là đã chuyển.
	 *
	 * @param nextPeriod kỳ sớm nhất sau kỳ này của cùng hợp đồng, null nếu chưa có hóa đơn kỳ sau
	 */
	public String carriedToPeriod(String nextPeriod) {
		return nextPeriod != null && outstanding().signum() > 0 ? nextPeriod : null;
	}

	/** Cập nhật số đã thu theo tổng các lần thanh toán còn hiệu lực, và trạng thái theo đó. */
	public void applyPaidAmount(BigDecimal paid) {
		this.paidAmount = paid;
		this.status = recalculatedStatus();
	}

	InvoiceStatus recalculatedStatus() {
		if (paidAmount.signum() == 0) {
			return InvoiceStatus.UNPAID;
		}
		return paidAmount.compareTo(totalAmount) >= 0 ? InvoiceStatus.PAID : InvoiceStatus.PARTIAL;
	}

	public Long getId() {
		return id;
	}

	public Long getContractId() {
		return contractId;
	}

	public Long getRoomId() {
		return roomId;
	}

	public String getPeriod() {
		return period;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public BigDecimal getPaidAmount() {
		return paidAmount;
	}

	public InvoiceStatus getStatus() {
		return status;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public LocalDate getBilledTo() {
		return billedTo;
	}

	public String getPublicToken() {
		return publicToken;
	}

	public List<InvoiceLine> getLines() {
		return lines;
	}

}
