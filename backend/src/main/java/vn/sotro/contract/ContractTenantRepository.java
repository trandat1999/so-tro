package vn.sotro.contract;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.sotro.contract.ContractTenant.ContractTenantId;

public interface ContractTenantRepository extends JpaRepository<ContractTenant, ContractTenantId> {

	List<ContractTenant> findByIdContractId(Long contractId);

	List<ContractTenant> findByIdContractIdIn(Collection<Long> contractIds);

	/**
	 * Các khách trong danh sách đang thuê một hợp đồng hiệu lực khác (không tính {@code excludeContractId}).
	 * Hợp đồng đã xóa mềm bị loại qua @SQLRestriction của {@link Contract}.
	 */
	@Query("""
			select ct.id.tenantId from ContractTenant ct, Contract c
			where c.id = ct.id.contractId
			  and ct.ownerId = :ownerId
			  and ct.id.tenantId in :tenantIds
			  and ct.id.contractId <> :excludeContractId
			  and c.status = :active
			""")
	List<Long> findTenantIdsInOtherActiveContracts(@Param("ownerId") Long ownerId,
			@Param("tenantIds") Collection<Long> tenantIds,
			@Param("excludeContractId") Long excludeContractId, @Param("active") ContractStatus active);

	/** Đếm mọi liên kết kể cả hợp đồng đã xóa mềm, vì chúng vẫn giữ khóa ngoại tới khách. */
	@Query(value = "select count(*) from contract_tenant where tenant_id = :tenantId and owner_id = :ownerId",
			nativeQuery = true)
	long countByTenantIncludingDeleted(@Param("ownerId") Long ownerId, @Param("tenantId") Long tenantId);

}
