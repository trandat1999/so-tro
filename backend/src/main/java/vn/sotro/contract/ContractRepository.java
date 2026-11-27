package vn.sotro.contract;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.sotro.common.OwnerScopedRepository;

/**
 * Mọi truy vấn qua {@link JpaSpecificationExecutor} phải tự thêm điều kiện owner_id
 * (xem {@code ContractService.list}).
 */
public interface ContractRepository extends OwnerScopedRepository<Contract>, JpaSpecificationExecutor<Contract> {

	boolean existsByOwnerIdAndRoomIdAndStatus(Long ownerId, Long roomId, ContractStatus status);

	/** Đếm mọi hợp đồng của một phòng kể cả đã xóa mềm, vì chúng vẫn giữ khóa ngoại tới phòng. */
	@Query(value = "select count(*) from contract where room_id = :roomId and owner_id = :ownerId", nativeQuery = true)
	long countByRoomIncludingDeleted(@Param("ownerId") Long ownerId, @Param("roomId") Long roomId);

}
