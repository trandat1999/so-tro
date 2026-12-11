package vn.sotro.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import vn.sotro.common.BaseEntity;

/**
 * Mã đặt lại mật khẩu của một chủ trọ. Không phải bảng nghiệp vụ: mã được tạo khi người dùng quên mật khẩu,
 * không lấy {@code owner_id} từ JWT. Chỉ lưu hash, không lưu mã gốc.
 */
@Entity
@Table(name = "password_reset_code")
public class PasswordResetCode extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_id", nullable = false, unique = true)
	private Long ownerId;

	@Column(name = "code_hash", nullable = false, length = 100)
	private String codeHash;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(nullable = false)
	private int attempts;

	protected PasswordResetCode() {
	}

	public PasswordResetCode(Long ownerId, String codeHash, Instant expiresAt) {
		this.ownerId = ownerId;
		this.codeHash = codeHash;
		this.expiresAt = expiresAt;
	}

	public String getCodeHash() {
		return codeHash;
	}

	public boolean isExpired(Instant now) {
		return !expiresAt.isAfter(now);
	}

	public void recordFailedAttempt() {
		this.attempts++;
	}

	public boolean tooManyAttempts(int maxAttempts) {
		return attempts >= maxAttempts;
	}

	/** Dùng trong test để giả lập mã đã hết hạn. */
	void expire(Instant at) {
		this.expiresAt = at;
	}

}
