package vn.sotro.property;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.common.PageResponse;
import vn.sotro.common.Texts;
import vn.sotro.property.dto.PropertyRequest;
import vn.sotro.property.dto.PropertyResponse;

@Service
@Transactional(readOnly = true)
public class PropertyService {

	private final PropertyRepository properties;
	private final List<PropertyDeletionGuard> deletionGuards;
	private final ApplicationEventPublisher events;

	public PropertyService(PropertyRepository properties, List<PropertyDeletionGuard> deletionGuards,
			ApplicationEventPublisher events) {
		this.properties = properties;
		this.deletionGuards = deletionGuards;
		this.events = events;
	}

	public PageResponse<PropertyResponse> list(Long ownerId, Pageable pageable) {
		return PageResponse.of(properties.findByOwnerIdOrderByNameAscIdAsc(ownerId, pageable), PropertyResponse::from);
	}

	public PropertyResponse get(Long ownerId, Long propertyId) {
		return PropertyResponse.from(requireOwned(ownerId, propertyId));
	}

	@Transactional
	public PropertyResponse create(Long ownerId, PropertyRequest request) {
		Property property = new Property(ownerId, request.name().trim(), Texts.blankToNull(request.address()),
				Texts.blankToNull(request.bankName()), Texts.blankToNull(request.bankAccount()),
				Texts.blankToNull(request.bankAccountName()));
		Property saved = properties.save(property);
		events.publishEvent(new PropertyCreatedEvent(ownerId, saved.getId()));
		return PropertyResponse.from(saved);
	}

	@Transactional
	public PropertyResponse update(Long ownerId, Long propertyId, PropertyRequest request) {
		Property property = requireOwned(ownerId, propertyId);
		property.update(request.name().trim(), Texts.blankToNull(request.address()),
				Texts.blankToNull(request.bankName()), Texts.blankToNull(request.bankAccount()),
				Texts.blankToNull(request.bankAccountName()));
		return PropertyResponse.from(property);
	}

	@Transactional
	public void delete(Long ownerId, Long propertyId) {
		Property property = requireOwned(ownerId, propertyId);
		deletionGuards.forEach(guard -> guard.assertDeletable(ownerId, propertyId));
		properties.delete(property);
	}

	/**
	 * Lấy cơ sở thuộc chủ trọ, hoặc ném 404. Các feature con (phòng, dịch vụ...) gọi hàm này trước khi
	 * thao tác để bảo đảm cơ sở đúng là của người đang đăng nhập.
	 */
	public Property requireOwned(Long ownerId, Long propertyId) {
		return properties.findByIdAndOwnerId(propertyId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("PROPERTY_NOT_FOUND", "Không tìm thấy cơ sở trọ"));
	}

}
