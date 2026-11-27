package vn.sotro.room.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import vn.sotro.common.VndAmount;
import vn.sotro.room.RoomStatus;

/** Dùng cho cả tạo mới và cập nhật phòng. {@code status} bỏ trống nghĩa là giữ nguyên (hoặc "trống" khi tạo mới). */
public record RoomRequest(
		@NotBlank(message = "Vui lòng nhập mã phòng")
		@Size(max = 20, message = "Mã phòng không được quá 20 ký tự")
		String code,

		@NotNull(message = "Vui lòng nhập tầng")
		@Min(value = 1, message = "Tầng phải từ 1 trở lên")
		@Max(value = 100, message = "Tầng không hợp lệ")
		Integer floor,

		@DecimalMin(value = "0.01", message = "Diện tích phải lớn hơn 0")
		@Digits(integer = 4, fraction = 2, message = "Diện tích không hợp lệ")
		BigDecimal area,

		@VndAmount(message = "Giá thuê phải là số nguyên không âm")
		BigDecimal basePrice,

		RoomStatus status,

		@Size(max = 500, message = "Ghi chú không được quá 500 ký tự")
		String note
) {
}
