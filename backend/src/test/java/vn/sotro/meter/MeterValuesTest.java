package vn.sotro.meter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.sotro.meter.MeterValues.Problem;

class MeterValuesTest {

	private static BigDecimal n(String value) {
		return new BigDecimal(value);
	}

	private static MeterValues plain(String previous, String current) {
		return new MeterValues(n(previous), n(current), false, null, null);
	}

	private static MeterValues replaced(String previous, String current, String oldFinal, String newStart) {
		return new MeterValues(n(previous), n(current), true, n(oldFinal), n(newStart));
	}

	@Test
	void normalConsumptionIsCurrentMinusPrevious() {
		MeterValues values = plain("100", "150");

		assertThat(values.problem()).isEmpty();
		assertThat(values.consumption()).isEqualByComparingTo("50");
	}

	@Test
	void zeroConsumptionIsAllowed() {
		MeterValues values = plain("100", "100");

		assertThat(values.problem()).isEmpty();
		assertThat(values.consumption()).isEqualByComparingTo("0");
	}

	@Test
	void decreasingReadingWithoutReplacementIsRejected() {
		assertThat(plain("150", "120").problem()).contains(Problem.DECREASED_WITHOUT_REPLACEMENT);
	}

	@Test
	void replacementConsumptionCombinesOldAndNewMeter() {
		// Đồng hồ cũ: 100 -> 180 (80). Đồng hồ mới: 0 -> 20 (20). Tổng 100.
		MeterValues values = replaced("100", "20", "180", "0");

		assertThat(values.problem()).isEmpty();
		assertThat(values.consumption()).isEqualByComparingTo("100");
	}

	@Test
	void replacementMayShowLowerCurrentThanPreviousBecauseMeterIsNew() {
		assertThat(replaced("100", "5", "120", "0").problem()).isEmpty();
	}

	@Test
	void replacementRequiresBothMeterValues() {
		MeterValues missing = new MeterValues(n("100"), n("20"), true, null, n("0"));

		assertThat(missing.problem()).contains(Problem.REPLACEMENT_VALUES_REQUIRED);
	}

	@Test
	void oldMeterFinalCannotBeBelowPrevious() {
		assertThat(replaced("100", "20", "90", "0").problem()).contains(Problem.OLD_METER_BELOW_PREVIOUS);
	}

	@Test
	void newMeterStartCannotBeAboveCurrent() {
		assertThat(replaced("100", "20", "150", "30").problem()).contains(Problem.NEW_METER_ABOVE_CURRENT);
	}

	@Test
	void replacementValuesNeedTheReplacementFlag() {
		MeterValues stray = new MeterValues(n("100"), n("150"), false, n("120"), null);

		assertThat(stray.problem()).contains(Problem.REPLACEMENT_VALUES_NOT_ALLOWED);
	}

	@Test
	void problemHasVietnameseMessage() {
		Optional<Problem> problem = plain("150", "120").problem();

		assertThat(problem.orElseThrow().message()).contains("đánh dấu");
	}

}
