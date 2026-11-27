package vn.sotro.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RentProrationTest {

	private static BigDecimal money(long value) {
		return BigDecimal.valueOf(value);
	}

	@Test
	void stayingWholeMonthReturnsFullRent() {
		// Ở cả tháng 3/2027 (31 ngày): trả đúng giá thuê, không cần làm tròn.
		BigDecimal rent = RentProration.finalMonthRent(money(3_100_000),
				LocalDate.of(2026, 1, 5), LocalDate.of(2027, 3, 31));

		assertThat(rent).isEqualByComparingTo(money(3_100_000));
	}

	@Test
	void stayingFromFirstToLastDayOfMonthReturnsFullRent() {
		BigDecimal rent = RentProration.finalMonthRent(money(3_100_000),
				LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 31));

		assertThat(rent).isEqualByComparingTo(money(3_100_000));
	}

	@Test
	void leavingMidMonthProratesByDaysAndRoundsToThousand() {
		// 15/31 * 3.000.000 = 1.451.612,9 -> làm tròn đến 1.000đ = 1.452.000
		BigDecimal rent = RentProration.finalMonthRent(money(3_000_000),
				LocalDate.of(2026, 12, 20), LocalDate.of(2027, 3, 15));

		assertThat(rent).isEqualByComparingTo(money(1_452_000));
	}

	@Test
	void movingInAndOutOfSameMonthCountsBothEndsInclusive() {
		// Vào 10/3, ra 20/3: 11 ngày ở. 11/31 * 3.000.000 = 1.064.516,13 -> 1.065.000
		BigDecimal rent = RentProration.finalMonthRent(money(3_000_000),
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 20));

		assertThat(rent).isEqualByComparingTo(money(1_065_000));
	}

	@Test
	void singleDayStayUsesOneDayOfMonth() {
		// 1/31 * 3.100.000 = 100.000 đúng
		BigDecimal rent = RentProration.finalMonthRent(money(3_100_000),
				LocalDate.of(2027, 3, 7), LocalDate.of(2027, 3, 7));

		assertThat(rent).isEqualByComparingTo(money(100_000));
	}

	@Test
	void februaryInNonLeapYearUsesTwentyEightDays() {
		// 14/28 * 2.800.000 = 1.400.000
		BigDecimal rent = RentProration.finalMonthRent(money(2_800_000),
				LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 14));

		assertThat(rent).isEqualByComparingTo(money(1_400_000));
	}

	@Test
	void februaryInLeapYearUsesTwentyNineDays() {
		// Năm 2028 là năm nhuận. Ở 20 ngày trong 29 ngày: 20/29 * 2.900.000 = 2.000.000
		BigDecimal rent = RentProration.finalMonthRent(money(2_900_000),
				LocalDate.of(2028, 2, 10), LocalDate.of(2028, 2, 29));

		assertThat(rent).isEqualByComparingTo(money(2_000_000));
	}

	@Test
	void leapDayCountsAsADayInLeapFebruary() {
		// Ở đến 29/2/2028 (năm nhuận) thì tính 29 ngày ở tháng 2 nếu vào từ đầu tháng.
		BigDecimal rent = RentProration.finalMonthRent(money(2_900_000),
				LocalDate.of(2028, 1, 1), LocalDate.of(2028, 2, 29));

		assertThat(rent).isEqualByComparingTo(money(2_900_000));
	}

	@Test
	void halfThousandRoundsUp() {
		// 1 ngày trong tháng 30 ngày: 45.000 / 30 = 1.500 -> làm tròn nửa lên thành 2.000
		BigDecimal rent = RentProration.finalMonthRent(money(45_000),
				LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 1));

		assertThat(rent).isEqualByComparingTo(money(2_000));
	}

	@Test
	void endBeforeStartIsRejected() {
		assertThatThrownBy(() -> RentProration.finalMonthRent(money(3_000_000),
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 9)))
				.isInstanceOf(IllegalArgumentException.class);
	}

}
