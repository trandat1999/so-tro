package vn.sotro.payment;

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
import org.hibernate.annotations.SQLRestriction;
import vn.sotro.common.OwnerScopedEntity;

/** Một lần thu tiền cho hóa đơn. Đã xóa mềm (deleted_at) thì bị ẩn khỏi mọi truy vấn. */
@Entity
@Table(name = "payment")
@SQLRestriction("deleted_at IS NULL")
public class Payment extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "invoice_id", nullable = false, updatable = false)
	private Long invoiceId;

	@Column(nullable = false, precision = 12, scale = 0, updatable = false)
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private PaymentMethod method;

	@Column(name = "paid_at", nullable = false, updatable = false)
	private Instant paidAt;

	@Column(length = 255)
	private String note;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	protected Payment() {
	}

	public Payment(Long ownerId, Long invoiceId, BigDecimal amount, PaymentMethod method, Instant paidAt,
			String note) {
		super(ownerId);
		this.invoiceId = invoiceId;
		this.amount = amount;
		this.method = method;
		this.paidAt = paidAt;
		this.note = note;
	}

	public void softDelete(Instant at) {
		this.deletedAt = at;
	}

	public Long getId() {
		return id;
	}

	public Long getInvoiceId() {
		return invoiceId;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public PaymentMethod getMethod() {
		return method;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

	public String getNote() {
		return note;
	}

}
