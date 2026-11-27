package vn.sotro.meter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class UsageAnomalyTest {

	private static BigDecimal n(String value) {
		return new BigDecimal(value);
	}

	@Test
	void noHistoryIsNeverUnusual() {
		assertThat(UsageAnomaly.isUnusual(n("500"), List.of())).isFalse();
	}

	@Test
	void zeroAverageIsNeverUnusual() {
		// Phòng để trống nhiều kỳ: không có mốc so sánh đáng tin.
		assertThat(UsageAnomaly.isUnusual(n("40"), List.of(n("0"), n("0"), n("0")))).isFalse();
	}

	@Test
	void exactlyThreeTimesAverageIsNotUnusual() {
		assertThat(UsageAnomaly.isUnusual(n("30"), List.of(n("10"), n("10"), n("10")))).isFalse();
	}

	@Test
	void justAboveThreeTimesAverageIsUnusual() {
		assertThat(UsageAnomaly.isUnusual(n("30.01"), List.of(n("10"), n("10"), n("10")))).isTrue();
	}

	@Test
	void averageUsesAllAvailableHistory() {
		// Trung bình (10 + 20) / 2 = 15, ngưỡng 45.
		assertThat(UsageAnomaly.isUnusual(n("44"), List.of(n("10"), n("20")))).isFalse();
		assertThat(UsageAnomaly.isUnusual(n("46"), List.of(n("10"), n("20")))).isTrue();
	}

	@Test
	void lowConsumptionIsNotFlagged() {
		assertThat(UsageAnomaly.isUnusual(n("0"), List.of(n("50"), n("50"), n("50")))).isFalse();
	}

}
