package vn.sotro.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.sotro.property.PropertyCreatedEvent;

/** Cơ sở mới được tạo sẵn dịch vụ điện và nước để chủ trọ chỉ cần chỉnh đơn giá. */
@Component
class DefaultServicesListener {

	private final ServiceItemService serviceItemService;

	DefaultServicesListener(ServiceItemService serviceItemService) {
		this.serviceItemService = serviceItemService;
	}

	@EventListener
	void onPropertyCreated(PropertyCreatedEvent event) {
		serviceItemService.createDefaults(event.ownerId(), event.propertyId());
	}

}
