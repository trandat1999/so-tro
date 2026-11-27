package vn.sotro.meter;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Các chỉ số của một dòng chốt điện/nước. Logic thuần, không phụ thuộc database nên dễ kiểm thử.
 *
 * <ul>
 *   <li>Không thay đồng hồ: tiêu thụ = current - previous. Bắt buộc current &gt;= previous.</li>
 *   <li>Thay đồng hồ: tiêu thụ = (oldMeterFinal - previous) + (current - newMeterStart).
 *       Bắt buộc oldMeterFinal &gt;= previous và current &gt;= newMeterStart.</li>
 * </ul>
 */
public record MeterValues(
		BigDecimal previous,
		BigDecimal current,
		boolean replaced,
		BigDecimal oldMeterFinal,
		BigDecimal newMeterStart
) {

	public enum Problem {
		REPLACEMENT_VALUES_REQUIRED("Đã thay đồng hồ: hãy nhập chỉ số cuối của đồng hồ cũ và chỉ số đầu của đồng hồ mới"),
		REPLACEMENT_VALUES_NOT_ALLOWED("Chỉ nhập chỉ số đồng hồ cũ và đồng hồ mới khi đánh dấu \"Thay đồng hồ\""),
		OLD_METER_BELOW_PREVIOUS("Chỉ số cuối của đồng hồ cũ không được nhỏ hơn chỉ số đầu kỳ"),
		NEW_METER_ABOVE_CURRENT("Chỉ số đầu của đồng hồ mới không được lớn hơn chỉ số cuối kỳ"),
		DECREASED_WITHOUT_REPLACEMENT("Chỉ số mới nhỏ hơn chỉ số cũ. Nếu đã thay đồng hồ, hãy đánh dấu \"Thay đồng hồ\"");

		private final String message;

		Problem(String message) {
			this.message = message;
		}

		public String message() {
			return message;
		}
	}

	/** Lỗi cứng: không cho lưu. Tiêu thụ âm sẽ làm sai hóa đơn nên không dùng cơ chế xác nhận. */
	public Optional<Problem> problem() {
		if (replaced) {
			if (oldMeterFinal == null || newMeterStart == null) {
				return Optional.of(Problem.REPLACEMENT_VALUES_REQUIRED);
			}
			if (oldMeterFinal.compareTo(previous) < 0) {
				return Optional.of(Problem.OLD_METER_BELOW_PREVIOUS);
			}
			if (newMeterStart.compareTo(current) > 0) {
				return Optional.of(Problem.NEW_METER_ABOVE_CURRENT);
			}
			return Optional.empty();
		}
		if (oldMeterFinal != null || newMeterStart != null) {
			return Optional.of(Problem.REPLACEMENT_VALUES_NOT_ALLOWED);
		}
		if (current.compareTo(previous) < 0) {
			return Optional.of(Problem.DECREASED_WITHOUT_REPLACEMENT);
		}
		return Optional.empty();
	}

	/** Lượng tiêu thụ. Chỉ gọi khi {@link #problem()} rỗng. */
	public BigDecimal consumption() {
		if (replaced) {
			return oldMeterFinal.subtract(previous).add(current.subtract(newMeterStart));
		}
		return current.subtract(previous);
	}

}
