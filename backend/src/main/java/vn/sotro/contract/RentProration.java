package vn.sotro.contract;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Tiền thuê theo ngày ở thực tế trong một tháng.
 *
 * <p>Quy ước (ghi trong docs/decisions.md):
 * <ul>
 *   <li>Số ngày ở trong tháng = từ max(ngày bắt đầu, ngày 1) đến min(ngày trả, ngày cuối tháng), tính cả hai đầu.</li>
 *   <li>Tiền = giá thuê tháng × số ngày ở / số ngày của tháng đó.</li>
 *   <li>Làm tròn đến {@link #ROUNDING_UNIT} đồng (nửa lên). Ở đủ cả tháng thì trả đúng giá thuê.</li>
 * </ul>
 */
public final class RentProration {

	public static final BigDecimal ROUNDING_UNIT = BigDecimal.valueOf(1_000);

	private RentProration() {
	}

	/** Số ngày thực ở trong {@code month}. {@code contractEnd} = null nghĩa là vẫn đang thuê. */
	public static long occupiedDays(YearMonth month, LocalDate contractStart, LocalDate contractEnd) {
		LocalDate from = maxDate(contractStart, month.atDay(1));
		LocalDate to = contractEnd == null ? month.atEndOfMonth() : minDate(contractEnd, month.atEndOfMonth());
		if (to.isBefore(from)) {
			return 0;
		}
		return ChronoUnit.DAYS.between(from, to) + 1;
	}

	public static BigDecimal rentFor(BigDecimal monthlyRent, YearMonth month, LocalDate contractStart,
			LocalDate contractEnd) {
		long days = occupiedDays(month, contractStart, contractEnd);
		if (days == 0) {
			return BigDecimal.ZERO;
		}
		int daysInMonth = month.lengthOfMonth();
		if (days == daysInMonth) {
			return monthlyRent;
		}
		BigDecimal raw = monthlyRent.multiply(BigDecimal.valueOf(days))
				.divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP);
		return roundToUnit(raw);
	}

	/** Tiền thuê của tháng trả phòng, tính từ đầu tháng (hoặc ngày bắt đầu) đến ngày trả. */
	public static BigDecimal finalMonthRent(BigDecimal monthlyRent, LocalDate startDate, LocalDate endDate) {
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException("Ngày kết thúc không được trước ngày bắt đầu");
		}
		return rentFor(monthlyRent, YearMonth.from(endDate), startDate, endDate);
	}

	private static BigDecimal roundToUnit(BigDecimal amount) {
		return amount.divide(ROUNDING_UNIT, 0, RoundingMode.HALF_UP).multiply(ROUNDING_UNIT);
	}

	private static LocalDate maxDate(LocalDate a, LocalDate b) {
		return a.isAfter(b) ? a : b;
	}

	private static LocalDate minDate(LocalDate a, LocalDate b) {
		return a.isBefore(b) ? a : b;
	}

}
