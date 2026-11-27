package vn.sotro.meter;

import java.util.Collection;
import java.util.List;
import vn.sotro.common.OwnerScopedRepository;

/** Mọi truy vấn đều nhận ownerId tường minh, không có hàm findAll/findById trần. */
public interface MeterReadingRepository extends OwnerScopedRepository<MeterReading> {

	List<MeterReading> findByOwnerIdAndPeriodAndRoomIdIn(Long ownerId, String period, Collection<Long> roomIds);

	/** Ba kỳ gần nhất trước kỳ đang xét, mới nhất đứng đầu. Dùng để lấy chỉ số đầu và tính trung bình. */
	List<MeterReading> findTop3ByOwnerIdAndRoomIdAndServiceIdAndPeriodLessThanOrderByPeriodDesc(Long ownerId,
			Long roomId, Long serviceId, String period);

	boolean existsByOwnerIdAndRoomIdAndServiceIdAndPeriodGreaterThan(Long ownerId, Long roomId, Long serviceId,
			String period);

	long countByOwnerIdAndRoomId(Long ownerId, Long roomId);

	long countByOwnerIdAndServiceId(Long ownerId, Long serviceId);

}
