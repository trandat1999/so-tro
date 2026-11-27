package vn.sotro.contract;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;

/** Liên kết hợp đồng với người thuê. Một hợp đồng có đúng một người đại diện. */
@Entity
@Table(name = "contract_tenant")
public class ContractTenant {

	@EmbeddedId
	private ContractTenantId id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private Long ownerId;

	@Column(name = "is_representative", nullable = false)
	private boolean representative;

	protected ContractTenant() {
	}

	public ContractTenant(Long ownerId, Long contractId, Long tenantId, boolean representative) {
		this.id = new ContractTenantId(contractId, tenantId);
		this.ownerId = ownerId;
		this.representative = representative;
	}

	public void setRepresentative(boolean representative) {
		this.representative = representative;
	}

	public ContractTenantId getId() {
		return id;
	}

	public Long getOwnerId() {
		return ownerId;
	}

	public boolean isRepresentative() {
		return representative;
	}

	@Embeddable
	public record ContractTenantId(
			@Column(name = "contract_id") Long contractId,
			@Column(name = "tenant_id") Long tenantId) implements Serializable {
	}

}
