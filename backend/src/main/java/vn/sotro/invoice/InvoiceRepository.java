package vn.sotro.invoice;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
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

	/**
	 * Tra hóa đơn theo mã công khai. KHÔNG lọc theo chủ trọ: quyền truy cập là biết token ngẫu nhiên.
	 * Chỉ dùng cho trang hóa đơn công khai (PublicInvoiceService).
	 */
	Optional<Invoice> findByPublicToken(String publicToken);

	/** Tổng tiền đã lập và đã thu của các hóa đơn (chưa xóa) trong một kỳ, của các phòng đã cho. */
	@Query("select sum(i.totalAmount) as billed, sum(i.paidAmount) as paid from Invoice i "
			+ "where i.ownerId = :ownerId and i.period = :period and i.roomId in :roomIds")
	PeriodSums sumByPeriod(@Param("ownerId") Long ownerId, @Param("period") String period,
			@Param("roomIds") Collection<Long> roomIds);

	/** Kết quả gộp của {@link #sumByPeriod}; các giá trị là null khi không có hóa đơn nào. */
	interface PeriodSums {

		BigDecimal getBilled();

		BigDecimal getPaid();

	}

	/** Kỳ sớm nhất sau {@code period} của cùng hợp đồng, hoặc null nếu chưa có (nợ chưa chuyển đi). */
	@Query("select min(i.period) from Invoice i where i.ownerId = :ownerId and i.contractId = :contractId "
			+ "and i.period > :period")
	String findNextPeriod(@Param("ownerId") Long ownerId, @Param("contractId") Long contractId,
			@Param("period") String period);

	/**
	 * Cặp (hợp đồng, kỳ) của MỌI hóa đơn thuộc các hợp đồng đã cho, bằng một truy vấn duy nhất, để tính hóa đơn nào
	 * đã có hóa đơn kỳ sau cho cả một trang danh sách mà không phải hỏi từng dòng.
	 */
	@Query("select i.contractId as contractId, i.period as period from Invoice i "
			+ "where i.ownerId = :ownerId and i.contractId in :contractIds")
	List<ContractPeriod> findPeriodsByContractIds(@Param("ownerId") Long ownerId,
			@Param("contractIds") Collection<Long> contractIds);

	interface ContractPeriod {

		Long getContractId();

		String getPeriod();

	}

	/** Khóa dòng hóa đơn trong giao dịch để hai lần thu tiền đồng thời không vượt quá số nợ. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Invoice i where i.id = :id and i.ownerId = :ownerId")
	Optional<Invoice> lockByIdAndOwnerId(@Param("id") Long id, @Param("ownerId") Long ownerId);

}
