package vn.sotro.meter.dto;

import java.math.BigDecimal;
import java.util.List;
import vn.sotro.room.RoomStatus;
import vn.sotro.service.ServiceType;

/**
 * Bảng chốt điện nước của một cơ sở trong một kỳ: mỗi phòng một dòng, mỗi dịch vụ điện/nước một ô.
 * previousValue đã được điền sẵn từ kỳ trước khi previousAutoFilled = true. Nếu null: phải nhập chỉ số đầu.
 */
public record MeterSheetResponse(String period, List<Row> rows) {

	public record Row(Long roomId, String roomCode, int floor, RoomStatus roomStatus, List<Item> items) {
	}

	public record Item(
			Long serviceId,
			String serviceName,
			ServiceType serviceType,
			String unit,
			BigDecimal previousValue,
			boolean previousAutoFilled,
			BigDecimal currentValue,
			boolean replaced,
			BigDecimal oldMeterFinalValue,
			BigDecimal newMeterStartValue,
			BigDecimal consumption,
			boolean saved
	) {
	}

}
