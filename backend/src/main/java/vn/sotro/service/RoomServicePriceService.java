package vn.sotro.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.ApiError.FieldError;
import vn.sotro.common.BusinessException;
import vn.sotro.room.RoomService;
import vn.sotro.service.dto.RoomServicePriceResponse;
import vn.sotro.service.dto.RoomServicePriceUpdateRequest;
import vn.sotro.service.dto.RoomServicePriceUpdateRequest.Price;

/** Đơn giá dịch vụ theo phòng. Không có ghi đè thì dùng đơn giá của nhà. */
@Service
@Transactional(readOnly = true)
public class RoomServicePriceService {

	private final RoomServiceOverrideRepository overrides;
	private final ServiceItemService services;
	private final RoomService rooms;

	public RoomServicePriceService(RoomServiceOverrideRepository overrides, ServiceItemService services,
			RoomService rooms) {
		this.overrides = overrides;
		this.services = services;
		this.rooms = rooms;
	}

	/** serviceId → đơn giá ghi đè của một phòng. Dịch vụ không có trong map dùng giá nhà. */
	public Map<Long, BigDecimal> forRoom(Long ownerId, Long roomId) {
		Map<Long, BigDecimal> prices = new HashMap<>();
		for (RoomServiceOverride row : overrides.findByOwnerIdAndRoomId(ownerId, roomId)) {
			prices.put(row.getServiceId(), row.getUnitPrice());
		}
		return prices;
	}

	/** roomId → (serviceId → đơn giá ghi đè). Phòng không có ghi đè không xuất hiện. */
	public Map<Long, Map<Long, BigDecimal>> byRoom(Long ownerId, Collection<Long> roomIds) {
		if (roomIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Map<Long, BigDecimal>> result = new HashMap<>();
		for (RoomServiceOverride row : overrides.findByOwnerIdAndRoomIdIn(ownerId, roomIds)) {
			result.computeIfAbsent(row.getRoomId(), id -> new HashMap<>())
					.put(row.getServiceId(), row.getUnitPrice());
		}
		return result;
	}

	public List<RoomServicePriceResponse> list(Long ownerId, Long propertyId, Long roomId) {
		rooms.requireInProperty(ownerId, propertyId, roomId);
		return responses(ownerId, propertyId, roomId);
	}

	/** Thay toàn bộ giá riêng của phòng. Danh sách rỗng nghĩa là mọi dịch vụ về giá nhà. */
	@Transactional
	public List<RoomServicePriceResponse> replace(Long ownerId, Long propertyId, Long roomId,
			RoomServicePriceUpdateRequest request) {
		rooms.requireInProperty(ownerId, propertyId, roomId);
		Map<Long, ServiceItem> servicesById = services.findAllByProperty(ownerId, propertyId).stream()
				.collect(Collectors.toMap(ServiceItem::getId, Function.identity()));
		Map<Long, BigDecimal> wanted = wantedOverrides(request.prices(), servicesById);

		Map<Long, RoomServiceOverride> existing = overrides.findByOwnerIdAndRoomId(ownerId, roomId).stream()
				.collect(Collectors.toMap(RoomServiceOverride::getServiceId, Function.identity()));
		for (RoomServiceOverride row : existing.values()) {
			BigDecimal next = wanted.remove(row.getServiceId());
			if (next == null) {
				overrides.delete(row);
			} else if (row.getUnitPrice().compareTo(next) != 0) {
				row.changePrice(next);
			}
		}
		for (Map.Entry<Long, BigDecimal> entry : wanted.entrySet()) {
			overrides.save(new RoomServiceOverride(ownerId, roomId, entry.getKey(), entry.getValue()));
		}
		return responses(ownerId, propertyId, roomId);
	}

	private Map<Long, BigDecimal> wantedOverrides(List<Price> prices, Map<Long, ServiceItem> servicesById) {
		Set<Long> seen = new HashSet<>();
		Map<Long, BigDecimal> wanted = new LinkedHashMap<>();
		List<FieldError> errors = new ArrayList<>();
		for (int i = 0; i < prices.size(); i++) {
			Price price = prices.get(i);
			if (!seen.add(price.serviceId())) {
				errors.add(new FieldError("prices[" + i + "].serviceId", "Dịch vụ bị gửi trùng"));
				continue;
			}
			ServiceItem service = servicesById.get(price.serviceId());
			if (service == null) {
				errors.add(new FieldError("prices[" + i + "].serviceId", "Dịch vụ không thuộc nhà này"));
				continue;
			}
			if (price.unitPrice().compareTo(service.getUnitPrice()) != 0) {
				wanted.put(service.getId(), price.unitPrice());
			}
		}
		if (!errors.isEmpty()) {
			throw BusinessException.badRequest("INVALID_ROOM_SERVICE_PRICE", "Có đơn giá không hợp lệ", errors);
		}
		return wanted;
	}

	private List<RoomServicePriceResponse> responses(Long ownerId, Long propertyId, Long roomId) {
		Map<Long, BigDecimal> overridden = forRoom(ownerId, roomId);
		return services.findAllByProperty(ownerId, propertyId).stream()
				.map(service -> {
					BigDecimal custom = overridden.get(service.getId());
					boolean hasOverride = custom != null;
					return new RoomServicePriceResponse(service.getId(), service.getName(), service.getType(),
							service.getUnit(), service.getUnitPrice(), hasOverride ? custom : service.getUnitPrice(),
							hasOverride);
				})
				.toList();
	}

}
