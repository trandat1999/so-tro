package vn.sotro.service.dto;

import java.math.BigDecimal;
import vn.sotro.service.ServiceItem;
import vn.sotro.service.ServiceType;

public record ServiceResponse(
		Long id,
		Long propertyId,
		String name,
		ServiceType type,
		String unit,
		BigDecimal unitPrice
) {

	public static ServiceResponse from(ServiceItem item) {
		return new ServiceResponse(item.getId(), item.getPropertyId(), item.getName(), item.getType(),
				item.getUnit(), item.getUnitPrice());
	}

}
