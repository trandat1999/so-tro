package vn.sotro.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.property.PropertyService;
import vn.sotro.service.dto.ServiceCreateRequest;
import vn.sotro.service.dto.ServiceResponse;
import vn.sotro.service.dto.ServiceUpdateRequest;

@Service
@Transactional(readOnly = true)
public class ServiceItemService {

	/** Đơn giá gợi ý ban đầu, chủ trọ chỉnh lại theo thực tế ở màn hình Cài đặt. */
	static final BigDecimal DEFAULT_ELECTRIC_PRICE = BigDecimal.valueOf(3_500);
	static final BigDecimal DEFAULT_WATER_PRICE = BigDecimal.valueOf(20_000);

	private final ServiceItemRepository services;
	private final PropertyService properties;
	private final List<ServiceDeletionGuard> deletionGuards;

	public ServiceItemService(ServiceItemRepository services, PropertyService properties,
			List<ServiceDeletionGuard> deletionGuards) {
		this.services = services;
		this.properties = properties;
		this.deletionGuards = deletionGuards;
	}

	/** Mọi dịch vụ của cơ sở (dùng để tính hóa đơn). */
	public List<ServiceItem> findAllByProperty(Long ownerId, Long propertyId) {
		return services.findByOwnerIdAndPropertyIdOrderByIdAsc(ownerId, propertyId);
	}

	/** Dịch vụ điện và nước của cơ sở (dùng để nhập chỉ số). */
	public List<ServiceItem> findMeteredByProperty(Long ownerId, Long propertyId) {
		return services.findByOwnerIdAndPropertyIdOrderByIdAsc(ownerId, propertyId).stream()
				.filter(item -> item.getType().isMetered())
				.toList();
	}

	/** Lấy dịch vụ thuộc chủ trọ theo id. Id không thuộc chủ trọ sẽ không xuất hiện trong kết quả. */
	public Map<Long, ServiceItem> findOwnedByIds(Long ownerId, Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return services.findByOwnerIdAndIdIn(ownerId, ids).stream()
				.collect(Collectors.toMap(ServiceItem::getId, Function.identity()));
	}

	public List<ServiceResponse> list(Long ownerId, Long propertyId) {
		properties.requireOwned(ownerId, propertyId);
		return services.findByOwnerIdAndPropertyIdOrderByIdAsc(ownerId, propertyId).stream()
				.map(ServiceResponse::from)
				.toList();
	}

	public ServiceResponse get(Long ownerId, Long serviceId) {
		return ServiceResponse.from(requireService(ownerId, serviceId));
	}

	@Transactional
	public ServiceResponse create(Long ownerId, ServiceCreateRequest request) {
		properties.requireOwned(ownerId, request.propertyId());
		String name = request.name().trim();
		if (request.type().isMetered() && services.existsByPropertyIdAndType(request.propertyId(), request.type())) {
			throw BusinessException.conflict("SERVICE_TYPE_EXISTS",
					"Cơ sở này đã có dịch vụ " + (request.type() == ServiceType.ELECTRIC ? "điện" : "nước"));
		}
		if (services.existsByPropertyIdAndName(request.propertyId(), name)) {
			throw nameAlreadyExists(name);
		}
		ServiceItem item = new ServiceItem(ownerId, request.propertyId(), name, request.type(),
				request.unit().trim(), request.unitPrice());
		return ServiceResponse.from(services.save(item));
	}

	@Transactional
	public ServiceResponse update(Long ownerId, Long serviceId, ServiceUpdateRequest request) {
		ServiceItem item = requireService(ownerId, serviceId);
		String name = request.name().trim();
		if (services.existsByPropertyIdAndNameAndIdNot(item.getPropertyId(), name, serviceId)) {
			throw nameAlreadyExists(name);
		}
		item.update(name, request.unit().trim(), request.unitPrice());
		return ServiceResponse.from(item);
	}

	@Transactional
	public void delete(Long ownerId, Long serviceId) {
		ServiceItem item = requireService(ownerId, serviceId);
		deletionGuards.forEach(guard -> guard.assertDeletable(ownerId, serviceId));
		services.delete(item);
	}

	/** Tạo dịch vụ điện và nước mặc định cho cơ sở mới. */
	@Transactional
	void createDefaults(Long ownerId, Long propertyId) {
		services.save(new ServiceItem(ownerId, propertyId, "Tiền điện", ServiceType.ELECTRIC, "kWh",
				DEFAULT_ELECTRIC_PRICE));
		services.save(new ServiceItem(ownerId, propertyId, "Tiền nước", ServiceType.WATER, "m³",
				DEFAULT_WATER_PRICE));
	}

	private ServiceItem requireService(Long ownerId, Long serviceId) {
		return services.findByIdAndOwnerId(serviceId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("SERVICE_NOT_FOUND", "Không tìm thấy dịch vụ"));
	}

	private BusinessException nameAlreadyExists(String name) {
		return BusinessException.conflict("SERVICE_NAME_EXISTS", "Dịch vụ \"" + name + "\" đã có trong cơ sở này");
	}

}
