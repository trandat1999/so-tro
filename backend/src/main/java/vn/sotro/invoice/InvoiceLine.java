package vn.sotro.invoice;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import vn.sotro.invoice.InvoiceCalculator.DraftLine;

@Entity
@Table(name = "invoice_line")
public class InvoiceLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "invoice_id", nullable = false, updatable = false)
	private Invoice invoice;

	@Enumerated(EnumType.STRING)
	@Column(name = "line_type", nullable = false, length = 20)
	private LineType type;

	@Column(nullable = false, length = 200)
	private String description;

	@Column(length = 30)
	private String unit;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal quantity;

	@Column(name = "unit_price", nullable = false, precision = 12, scale = 0)
	private BigDecimal unitPrice;

	@Column(nullable = false, precision = 12, scale = 0)
	private BigDecimal amount;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	protected InvoiceLine() {
	}

	InvoiceLine(Invoice invoice, DraftLine line, int sortOrder) {
		this.invoice = invoice;
		this.type = line.type();
		this.description = line.description();
		this.unit = line.unit();
		this.quantity = line.quantity();
		this.unitPrice = line.unitPrice();
		this.amount = line.amount();
		this.sortOrder = sortOrder;
	}

	public Long getId() {
		return id;
	}

	public LineType getType() {
		return type;
	}

	public String getDescription() {
		return description;
	}

	public String getUnit() {
		return unit;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public int getSortOrder() {
		return sortOrder;
	}

}
