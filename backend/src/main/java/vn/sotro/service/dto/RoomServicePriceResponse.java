package vn.sotro.service.dto;

import java.math.BigDecimal;
import vn.sotro.service.ServiceType;

/** Giá một dịch vụ trên một phòng: giá nhà, giá đang dùng, và có đang ghi đè hay không. */
public record RoomServicePriceResponse(
		Long serviceId,
		String name,
		ServiceType type,
		String unit,
		BigDecimal defaultPrice,
		BigDecimal unitPrice,
		boolean overridden
) {
}
