package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PeriodTest {

	@Test
	void acceptsOnlyYearDashTwoDigitMonth() {
		assertThat(Period.isValidFormat("2026-11")).isTrue();
		assertThat(Period.isValidFormat("2026-1")).isFalse();
		assertThat(Period.isValidFormat("2026-13")).isFalse();
		assertThat(Period.isValidFormat("11-2026")).isFalse();
		assertThat(Period.isValidFormat(null)).isFalse();
	}

	@Test
	void parseReturnsYearMonth() {
		assertThat(Period.parse("2026-02")).contains(YearMonth.of(2026, 2));
		assertThat(Period.parse("2026-02-01")).isEmpty();
	}

	@Test
	void currentPeriodUsesVietnamTimeZone() {
		// 20:00 UTC ngày 30/11 là 03:00 ngày 1/12 tại Việt Nam: kỳ hiện tại là 2026-12.
		Clock clock = Clock.fixed(Instant.parse("2026-11-30T20:00:00Z"), ZoneOffset.UTC);

		assertThat(Period.current(clock)).isEqualTo(YearMonth.of(2026, 12));
	}

	@Test
	void requireNotFutureDefaultsRejectsBadFormatAndFuture() {
		Clock clock = Clock.fixed(Instant.parse("2026-11-27T05:00:00Z"), ZoneOffset.UTC);

		assertThat(Period.requireNotFuture(null, clock, true)).isEqualTo(YearMonth.of(2026, 11));
		assertThat(Period.requireNotFuture("2026-11", clock, true)).isEqualTo(YearMonth.of(2026, 11));
		assertThatThrownBy(() -> Period.requireNotFuture("2026-12", clock, true))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo("PERIOD_IN_FUTURE"));
		assertThatThrownBy(() -> Period.requireNotFuture("abc", clock, true))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_PERIOD"));
		assertThatThrownBy(() -> Period.requireNotFuture(null, clock, false))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_PERIOD"));
	}

}