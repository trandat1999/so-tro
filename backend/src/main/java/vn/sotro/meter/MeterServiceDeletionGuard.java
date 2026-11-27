package vn.sotro.meter;

import org.springframework.stereotype.Component;
import vn.sotro.common.BusinessException;
import vn.sotro.service.ServiceDeletionGuard;

/** Dịch vụ điện hoặc nước đã có chỉ số ghi nhận thì không xóa được, để giữ lịch sử. */
@Component
class MeterServiceDeletionGuard implements ServiceDeletionGuard {

	private final MeterReadingRepository readings;

	MeterServiceDeletionGuard(MeterReadingRepository readings) {
		this.readings = readings;
	}

	@Override
	public void assertDeletable(Long ownerId, Long serviceId) {
		if (readings.countByOwnerIdAndServiceId(ownerId, serviceId) > 0) {
			throw BusinessException.conflict("SERVICE_HAS_METER_READINGS",
					"Dịch vụ đã có chỉ số ghi nhận nên không thể xóa");
		}
	}

}
