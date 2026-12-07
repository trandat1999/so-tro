package vn.sotro.service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import vn.sotro.common.VndAmount;

/**
 * Thay toàn bộ đơn giá riêng của một phòng. Dịch vụ không có trong danh sách sẽ về giá của nhà.
 * Giá gửi lên bằng giá nhà thì không lưu dòng ghi đè.
 */
public record RoomServicePriceUpdateRequest(
		@NotNull(message = "Vui lòng gửi danh sách giá")
		List<@Valid Price> prices
) {

	public record Price(
			@NotNull(message = "Vui lòng chọn dịch vụ")
			Long serviceId,

			@VndAmount(message = "Đơn giá phải là số nguyên không âm")
			BigDecimal unitPrice
	) {
	}

}
