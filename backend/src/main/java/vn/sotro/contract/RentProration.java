package vn.sotro.contract;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Tính tiền thuê cho phần ngày ở trong tháng kết thúc hợp đồng.
 *
 * <p>Quy ước (ghi trong docs/decisions.md):
 * <ul>
 *   <li>Số ngày ở = từ max(ngày bắt đầu, ngày 1 của tháng) đến ngày kết thúc, tính cả hai đầu.</li>
 *   <li>Tiền = giá thuê tháng × số ngày ở / số ngày của tháng đó.</li>
 *   <li>Làm tròn đến {@link #ROUNDING_UNIT} đồng (làm tròn nửa lên). Nếu ở đủ cả tháng thì trả đúng giá thuê.</li>
 * </ul>
 */
public final class RentProration {

	public static final BigDecimal ROUNDING_UNIT = BigDecimal.valueOf(1_000);

	private RentProration() {
	}

	public static BigDecimal finalMonthRent(BigDecimal monthlyRent, LocalDate startDate, LocalDate endDate) {
		if (endDate.isBefore(startDate)) {
			throw new IllegalArgumentException("Ngày kết thúc không được trước ngày bắt đầu");
		}
		YearMonth month = YearMonth.from(endDate);
		LocalDate monthStart = month.atDay(1);
		LocalDate occupiedFrom = startDate.isAfter(monthStart) ? startDate : monthStart;
		long occupiedDays = ChronoUnit.DAYS.between(occupiedFrom, endDate) + 1;
		int daysInMonth = month.lengthOfMonth();

		if (occupiedDays == daysInMonth) {
			return monthlyRent;
		}
		BigDecimal raw = monthlyRent.multiply(BigDecimal.valueOf(occupiedDays))
				.divide(BigDecimal.valueOf(daysInMonth), 2, RoundingMode.HALF_UP);
		return raw.divide(ROUNDING_UNIT, 0, RoundingMode.HALF_UP).multiply(ROUNDING_UNIT);
	}

}
