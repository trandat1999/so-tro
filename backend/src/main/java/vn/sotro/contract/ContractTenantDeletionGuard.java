package vn.sotro.contract;

import org.springframework.stereotype.Component;
import vn.sotro.common.BusinessException;
import vn.sotro.tenant.TenantDeletionGuard;

/** Khách đã từng thuê phòng (kể cả hợp đồng đã hủy) thì không được xóa, để giữ lịch sử thuê. */
@Component
class ContractTenantDeletionGuard implements TenantDeletionGuard {

	private final ContractTenantRepository links;

	ContractTenantDeletionGuard(ContractTenantRepository links) {
		this.links = links;
	}

	@Override
	public void assertDeletable(Long ownerId, Long tenantId) {
		if (links.countByTenantIncludingDeleted(ownerId, tenantId) > 0) {
			throw BusinessException.conflict("TENANT_HAS_CONTRACTS",
					"Khách này đã từng thuê phòng nên không thể xóa. Hãy sửa thông tin thay vì xóa");
		}
	}

}
