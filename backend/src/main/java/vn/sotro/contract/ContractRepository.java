package vn.sotro.contract;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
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

	/** Mọi hợp đồng (đang hiệu lực hoặc đã kết thúc, chưa hủy) của các phòng. */
	List<Contract> findByOwnerIdAndRoomIdIn(Long ownerId, Collection<Long> roomIds);

	/** Hợp đồng theo trạng thái có ngày dự kiến hết hạn trong khoảng [from, to], sớm nhất trước. */
	List<Contract> findByOwnerIdAndRoomIdInAndStatusAndPlannedEndDateBetweenOrderByPlannedEndDateAscIdAsc(
			Long ownerId, Collection<Long> roomIds, ContractStatus status, LocalDate from, LocalDate to);

	/** Đếm mọi hợp đồng của một phòng kể cả đã xóa mềm, vì chúng vẫn giữ khóa ngoại tới phòng. */
	@Query(value = "select count(*) from contract where room_id = :roomId and owner_id = :ownerId", nativeQuery = true)
	long countByRoomIncludingDeleted(@Param("ownerId") Long ownerId, @Param("roomId") Long roomId);

}
