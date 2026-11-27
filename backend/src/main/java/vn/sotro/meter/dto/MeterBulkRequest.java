package vn.sotro.meter.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Chốt hàng loạt cho một kỳ. {@code confirmWarnings}: đặt true sau khi chủ trọ đã xem cảnh báo tiêu thụ bất thường.
 * Không gửi previousValue nếu đã có chỉ số kỳ trước (server tự lấy từ kỳ trước).
 */
public record MeterBulkRequest(
		@NotNull(message = "Vui lòng chọn cơ sở")
		Long propertyId,

		@NotBlank(message = "Vui lòng chọn kỳ")
		@Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Kỳ phải có dạng YYYY-MM")
		String period,

		/** Kiểu bọc để thiếu trường thì hiểu là false (Jackson không nhận null cho kiểu nguyên thủy). */
		Boolean confirmWarnings,

		@NotEmpty(message = "Chưa có dòng chỉ số nào để lưu")
		@Size(max = 500, message = "Tối đa 500 dòng mỗi lần lưu")
		List<@Valid Item> items
) {

	public record Item(
			@NotNull(message = "Thiếu phòng")
			Long roomId,

			@NotNull(message = "Thiếu dịch vụ")
			Long serviceId,

			@NotNull(message = "Vui lòng nhập chỉ số hiện tại")
			@DecimalMin(value = "0", message = "Chỉ số không được âm")
			@Digits(integer = 10, fraction = 2, message = "Chỉ số không hợp lệ")
			BigDecimal currentValue,

			/** Chỉ cần khi phòng chưa có chỉ số kỳ trước (khách mới vào ở). */
			@DecimalMin(value = "0", message = "Chỉ số không được âm")
			@Digits(integer = 10, fraction = 2, message = "Chỉ số không hợp lệ")
			BigDecimal previousValue,

			/** Kiểu bọc: thiếu trường thì hiểu là false. */
			Boolean meterReplaced,

			@DecimalMin(value = "0", message = "Chỉ số không được âm")
			@Digits(integer = 10, fraction = 2, message = "Chỉ số không hợp lệ")
			BigDecimal oldMeterFinalValue,

			@DecimalMin(value = "0", message = "Chỉ số không được âm")
			@Digits(integer = 10, fraction = 2, message = "Chỉ số không hợp lệ")
			BigDecimal newMeterStartValue
	) {
	}

}
