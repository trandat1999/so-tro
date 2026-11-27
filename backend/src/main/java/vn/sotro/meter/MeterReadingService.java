package vn.sotro.meter;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.ApiError.FieldError;
import vn.sotro.common.BusinessException;
import vn.sotro.common.Period;
import vn.sotro.meter.MeterValues.Problem;
import vn.sotro.meter.dto.MeterBulkRequest;
import vn.sotro.meter.dto.MeterBulkResponse;
import vn.sotro.meter.dto.MeterSheetResponse;
import vn.sotro.property.PropertyService;
import vn.sotro.room.Room;
import vn.sotro.room.RoomService;
import vn.sotro.service.ServiceItem;
import vn.sotro.service.ServiceItemService;

@Service
@Transactional(readOnly = true)
public class MeterReadingService {

	/** Số kỳ gần nhất dùng để lấy chỉ số đầu và tính trung bình tiêu thụ. */
	private static final int HISTORY_SIZE = 3;

	/** Kết quả chốt: {@code saved} = false nghĩa là đang chờ xác nhận cảnh báo, chưa ghi gì. */
	public record BulkOutcome(boolean saved, MeterBulkResponse body) {
	}

	private final MeterReadingRepository readings;
	private final PropertyService properties;
	private final RoomService rooms;
	private final ServiceItemService services;
	private final Clock clock;

	public MeterReadingService(MeterReadingRepository readings, PropertyService properties, RoomService rooms,
			ServiceItemService services, Clock clock) {
		this.readings = readings;
		this.properties = properties;
		this.rooms = rooms;
		this.services = services;
		this.clock = clock;
	}

	public MeterSheetResponse sheet(Long ownerId, Long propertyId, String periodRaw) {
		YearMonth period = requirePeriod(periodRaw);
		properties.requireOwned(ownerId, propertyId);
		List<Room> roomList = rooms.listAll(ownerId, propertyId);
		List<ServiceItem> metered = services.findMeteredByProperty(ownerId, propertyId);
		Map<String, MeterReading> saved = savedByKey(ownerId, period, roomList.stream().map(Room::getId).toList());

		List<MeterSheetResponse.Row> rows = roomList.stream()
				.map(room -> new MeterSheetResponse.Row(room.getId(), room.getCode(), room.getFloor(),
						room.getStatus(),
						metered.stream()
								.map(service -> toSheetItem(ownerId, room.getId(), service, period,
										saved.get(keyOf(room.getId(), service.getId()))))
								.toList()))
				.toList();
		return new MeterSheetResponse(period.toString(), rows);
	}

	@Transactional
	public BulkOutcome saveBulk(Long ownerId, MeterBulkRequest request) {
		YearMonth period = requirePeriod(request.period());
		properties.requireOwned(ownerId, request.propertyId());

		List<MeterBulkRequest.Item> items = request.items();
		List<Long> roomIds = items.stream().map(MeterBulkRequest.Item::roomId).distinct().toList();
		Map<Long, Room> roomById = rooms.findOwnedByIds(ownerId, roomIds);
		Map<Long, ServiceItem> serviceById = services.findMeteredByProperty(ownerId, request.propertyId()).stream()
				.collect(Collectors.toMap(ServiceItem::getId, Function.identity()));
		Map<String, MeterReading> saved = savedByKey(ownerId, period, roomIds);

		List<FieldError> errors = new ArrayList<>();
		List<MeterBulkResponse.Warning> warnings = new ArrayList<>();
		List<PendingWrite> writes = new ArrayList<>();
		Set<String> seen = new HashSet<>();

		for (int i = 0; i < items.size(); i++) {
			MeterBulkRequest.Item item = items.get(i);
			String field = "items[" + i + "]";
			Room room = roomById.get(item.roomId());
			ServiceItem service = serviceById.get(item.serviceId());

			if (room == null || !room.getPropertyId().equals(request.propertyId())) {
				errors.add(new FieldError(field + ".roomId", "Phòng không thuộc cơ sở này"));
				continue;
			}
			if (service == null) {
				errors.add(new FieldError(field + ".serviceId", "Chỉ ghi chỉ số cho dịch vụ điện hoặc nước của cơ sở này"));
				continue;
			}
			if (!seen.add(keyOf(room.getId(), service.getId()))) {
				errors.add(new FieldError(field + ".roomId", "Phòng và dịch vụ này bị nhập trùng trong cùng một lần lưu"));
				continue;
			}
			if (readings.existsByOwnerIdAndRoomIdAndServiceIdAndPeriodGreaterThan(ownerId, room.getId(),
					service.getId(), period.toString())) {
				errors.add(new FieldError(field + ".roomId",
						"Phòng " + room.getCode() + " đã có chỉ số kỳ sau, không sửa được kỳ cũ"));
				continue;
			}

			List<MeterReading> history = recentBefore(ownerId, room.getId(), service.getId(), period);
			BigDecimal previous = history.isEmpty() ? item.previousValue() : history.getFirst().getCurrentValue();
			if (previous == null) {
				errors.add(new FieldError(field + ".previousValue",
						"Phòng " + room.getCode() + " chưa có chỉ số kỳ trước, hãy nhập chỉ số đầu của đồng hồ"));
				continue;
			}

			MeterValues values = new MeterValues(previous, item.currentValue(),
					Boolean.TRUE.equals(item.meterReplaced()), item.oldMeterFinalValue(), item.newMeterStartValue());
			Optional<Problem> problem = values.problem();
			if (problem.isPresent()) {
				errors.add(new FieldError(field + "." + fieldOf(problem.get()), problem.get().message()));
				continue;
			}

			BigDecimal consumption = values.consumption();
			List<BigDecimal> historyConsumption = history.stream().map(MeterReading::consumption).toList();
			if (UsageAnomaly.isUnusual(consumption, historyConsumption)) {
				BigDecimal average = UsageAnomaly.average(historyConsumption);
				warnings.add(new MeterBulkResponse.Warning(room.getId(), room.getCode(), service.getId(),
						service.getName(), consumption, average,
						"Phòng " + room.getCode() + " dùng " + consumption.stripTrailingZeros().toPlainString()
								+ " " + service.getUnit() + ", gấp hơn " + UsageAnomaly.FACTOR.toPlainString()
								+ " lần mức trung bình " + average.stripTrailingZeros().toPlainString() + " "
								+ service.getUnit() + " của các kỳ trước"));
			}
			writes.add(new PendingWrite(room.getId(), service.getId(), values));
		}

		if (!errors.isEmpty()) {
			throw BusinessException.badRequest("METER_INVALID", "Có chỉ số chưa hợp lệ, vui lòng kiểm tra lại", errors);
		}
		if (!warnings.isEmpty() && !Boolean.TRUE.equals(request.confirmWarnings())) {
			return new BulkOutcome(false, new MeterBulkResponse(0, warnings));
		}
		for (PendingWrite write : writes) {
			MeterReading existing = saved.get(keyOf(write.roomId(), write.serviceId()));
			if (existing != null) {
				existing.apply(write.values());
			} else {
				readings.save(new MeterReading(ownerId, write.roomId(), write.serviceId(), period.toString(),
						write.values()));
			}
		}
		return new BulkOutcome(true, new MeterBulkResponse(writes.size(), List.of()));
	}

	private record PendingWrite(Long roomId, Long serviceId, MeterValues values) {
	}

	private MeterSheetResponse.Item toSheetItem(Long ownerId, Long roomId, ServiceItem service, YearMonth period,
			MeterReading saved) {
		if (saved != null) {
			return new MeterSheetResponse.Item(service.getId(), service.getName(), service.getType(),
					service.getUnit(), saved.getPreviousValue(), false, saved.getCurrentValue(), saved.isReplaced(),
					saved.getOldMeterFinalValue(), saved.getNewMeterStartValue(), saved.consumption(), true);
		}
		BigDecimal suggestedPrevious = recentBefore(ownerId, roomId, service.getId(), period).stream()
				.findFirst()
				.map(MeterReading::getCurrentValue)
				.orElse(null);
		return new MeterSheetResponse.Item(service.getId(), service.getName(), service.getType(),
				service.getUnit(), suggestedPrevious, suggestedPrevious != null, null, false, null, null, null,
				false);
	}

	private List<MeterReading> recentBefore(Long ownerId, Long roomId, Long serviceId, YearMonth period) {
		return readings.findTop3ByOwnerIdAndRoomIdAndServiceIdAndPeriodLessThanOrderByPeriodDesc(ownerId, roomId,
				serviceId, period.toString());
	}

	private Map<String, MeterReading> savedByKey(Long ownerId, YearMonth period, List<Long> roomIds) {
		if (roomIds.isEmpty()) {
			return Map.of();
		}
		return readings.findByOwnerIdAndPeriodAndRoomIdIn(ownerId, period.toString(), roomIds).stream()
				.collect(Collectors.toMap(r -> keyOf(r.getRoomId(), r.getServiceId()), Function.identity()));
	}

	private YearMonth requirePeriod(String raw) {
		YearMonth period = Period.parse(raw)
				.orElseThrow(() -> BusinessException.badRequest("INVALID_PERIOD", "Kỳ phải có dạng YYYY-MM"));
		if (period.isAfter(Period.current(clock))) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "PERIOD_IN_FUTURE",
					"Không thể chốt chỉ số cho kỳ trong tương lai");
		}
		return period;
	}

	private static String keyOf(Long roomId, Long serviceId) {
		return roomId + ":" + serviceId;
	}

	/** Gắn lỗi vào đúng ô trên bảng để giao diện tô đỏ. */
	private static String fieldOf(Problem problem) {
		return switch (problem) {
			case DECREASED_WITHOUT_REPLACEMENT -> "currentValue";
			case OLD_METER_BELOW_PREVIOUS, REPLACEMENT_VALUES_REQUIRED -> "oldMeterFinalValue";
			case NEW_METER_ABOVE_CURRENT -> "newMeterStartValue";
			case REPLACEMENT_VALUES_NOT_ALLOWED -> "meterReplaced";
		};
	}

}
