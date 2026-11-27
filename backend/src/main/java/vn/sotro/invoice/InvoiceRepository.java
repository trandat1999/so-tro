package vn.sotro.invoice;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.sotro.common.OwnerScopedRepository;

public interface InvoiceRepository extends OwnerScopedRepository<Invoice>, JpaSpecificationExecutor<Invoice> {

	List<Invoice> findByOwnerIdAndPeriodAndContractIdIn(Long ownerId, String period, Collection<Long> contractIds);

	List<Invoice> findByOwnerIdAndContractIdIn(Long ownerId, Collection<Long> contractIds);

	boolean existsByOwnerIdAndContractId(Long ownerId, Long contractId);

}
