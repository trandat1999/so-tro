package vn.sotro.invoice;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.sotro.common.OwnerScopedRepository;

public interface InvoiceRepository extends OwnerScopedRepository<Invoice>, JpaSpecificationExecutor<Invoice> {

	List<Invoice> findByOwnerIdAndPeriodAndContractIdIn(Long ownerId, String period, Collection<Long> contractIds);

	List<Invoice> findByOwnerIdAndContractIdIn(Long ownerId, Collection<Long> contractIds);

	boolean existsByOwnerIdAndContractId(Long ownerId, Long contractId);

	/** Có hóa đơn kỳ sau của cùng hợp đồng: nghĩa là công nợ của hóa đơn này đã chuyển sang kỳ đó. */
	boolean existsByOwnerIdAndContractIdAndPeriodGreaterThan(Long ownerId, Long contractId, String period);

	List<Invoice> findByOwnerIdAndRoomIdIn(Long ownerId, Collection<Long> roomIds);

	/** Kỳ sớm nhất sau {@code period} của cùng hợp đồng, hoặc null nếu chưa có (nợ chưa chuyển đi). */
	@Query("select min(i.period) from Invoice i where i.ownerId = :ownerId and i.contractId = :contractId "
			+ "and i.period > :period")
	String findNextPeriod(@Param("ownerId") Long ownerId, @Param("contractId") Long contractId,
			@Param("period") String period);

	/** Khóa dòng hóa đơn trong giao dịch để hai lần thu tiền đồng thời không vượt quá số nợ. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Invoice i where i.id = :id and i.ownerId = :ownerId")
	Optional<Invoice> lockByIdAndOwnerId(@Param("id") Long id, @Param("ownerId") Long ownerId);

}
