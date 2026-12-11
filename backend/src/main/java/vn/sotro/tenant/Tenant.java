package vn.sotro.tenant;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.sotro.common.OwnerScopedEntity;
import vn.sotro.common.crypto.EncryptedStringConverter;

/** Khách thuê của chủ trọ. CCCD được mã hóa khi lưu xuống database. */
@Entity
@Table(name = "tenant")
public class Tenant extends OwnerScopedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@Column(length = 15)
	private String phone;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(name = "id_number", length = 255)
	private String idNumber;

	@Column(length = 255)
	private String hometown;

	@Column(name = "birth_year")
	private Integer birthYear;

	@Column(length = 500)
	private String note;

	/** Thời điểm chủ trọ xác nhận căn cứ lưu số CCCD. Xóa cùng lúc với số. */
	@Column(name = "id_number_basis_confirmed_at")
	private Instant idNumberBasisConfirmedAt;

	protected Tenant() {
	}

	public Tenant(Long ownerId, String fullName, String phone, String idNumber, String hometown, Integer birthYear,
			String note) {
		super(ownerId);
		update(fullName, phone, idNumber, hometown, birthYear, note);
	}

	/** Cập nhật toàn bộ thông tin. {@code idNumber} là giá trị cuối cùng sau khi service đã quyết định giữ hay xóa. */
	public void update(String fullName, String phone, String idNumber, String hometown, Integer birthYear,
			String note) {
		this.fullName = fullName;
		this.phone = phone;
		this.idNumber = idNumber;
		this.hometown = hometown;
		this.birthYear = birthYear;
		this.note = note;
	}

	public Long getId() {
		return id;
	}

	public String getFullName() {
		return fullName;
	}

	public String getPhone() {
		return phone;
	}

	public String getIdNumber() {
		return idNumber;
	}

	public String getHometown() {
		return hometown;
	}

	public Integer getBirthYear() {
		return birthYear;
	}

	public String getNote() {
		return note;
	}

	public Instant getIdNumberBasisConfirmedAt() {
		return idNumberBasisConfirmedAt;
	}

	public void setIdNumberBasisConfirmedAt(Instant idNumberBasisConfirmedAt) {
		this.idNumberBasisConfirmedAt = idNumberBasisConfirmedAt;
	}

}
