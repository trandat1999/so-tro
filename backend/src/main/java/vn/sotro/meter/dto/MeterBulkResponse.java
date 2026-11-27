package vn.sotro.meter.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kết quả chốt hàng loạt. Khi có cảnh báo và chưa xác nhận: HTTP 409, savedCount = 0, kèm danh sách warnings.
 * Khi lưu thành công: HTTP 200.
 */
public record MeterBulkResponse(int savedCount, List<Warning> warnings) {

	public record Warning(
			Long roomId,
			String roomCode,
			Long serviceId,
			String serviceName,
			BigDecimal consumption,
			BigDecimal recentAverage,
			String message
	) {
	}

}
