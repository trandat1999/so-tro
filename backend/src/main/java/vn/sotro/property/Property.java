package vn.sotro.property;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.sotro.common.OwnerScopedEntity;

/** Cơ sở / dãy trọ. */
@Entity
@Table(name = "property")
public class Property extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(length = 255)
	private String address;

	@Column(name = "bank_name", length = 100)
	private String bankName;

	@Column(name = "bank_account", length = 30)
	private String bankAccount;

	@Column(name = "bank_account_name", length = 100)
	private String bankAccountName;

	protected Property() {
	}

	public Property(Long ownerId, String name, String address, String bankName, String bankAccount,
			String bankAccountName) {
		super(ownerId);
		update(name, address, bankName, bankAccount, bankAccountName);
	}

	public void update(String name, String address, String bankName, String bankAccount, String bankAccountName) {
		this.name = name;
		this.address = address;
		this.bankName = bankName;
		this.bankAccount = bankAccount;
		this.bankAccountName = bankAccountName;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getAddress() {
		return address;
	}

	public String getBankName() {
		return bankName;
	}

	public String getBankAccount() {
		return bankAccount;
	}

	public String getBankAccountName() {
		return bankAccountName;
	}

}
