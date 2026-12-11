package vn.sotro.auth;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import vn.sotro.common.BaseEntity;

@Entity
@Table(name = "owner")
public class Owner extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(nullable = false, unique = true, length = 15)
	private String phone;

	@Column(name = "password_hash", nullable = false, length = 100)
	private String passwordHash;

	@Column(name = "privacy_accepted_at")
	private Instant privacyAcceptedAt;

	@Column(name = "privacy_policy_version", length = 20)
	private String privacyPolicyVersion;

	@Column(name = "disabled_at")
	private Instant disabledAt;

	protected Owner() {
	}

	public Owner(String name, String phone, String passwordHash) {
		this.name = name;
		this.phone = phone;
		this.passwordHash = passwordHash;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getPhone() {
		return phone;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void changePasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public void acceptPrivacyPolicy(Instant at, String version) {
		this.privacyAcceptedAt = at;
		this.privacyPolicyVersion = version;
	}

	public Instant getPrivacyAcceptedAt() {
		return privacyAcceptedAt;
	}

	public String getPrivacyPolicyVersion() {
		return privacyPolicyVersion;
	}

	public Instant getDisabledAt() {
		return disabledAt;
	}

	public void disable(Instant at) {
		this.disabledAt = at;
	}

	public void enable() {
		this.disabledAt = null;
	}

}
