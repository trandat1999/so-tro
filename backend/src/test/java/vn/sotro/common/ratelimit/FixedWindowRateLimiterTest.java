package vn.sotro.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FixedWindowRateLimiterTest {

	/** Đồng hồ chỉnh tay được để test không phải chờ. */
	private static final class MutableClock extends Clock {

		private Instant now;

		MutableClock(Instant now) {
			this.now = now;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public java.time.ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}

	}

	@Test
	void allowsUpToLimitThenRejectsWithinTheSameWindow() {
		MutableClock clock = new MutableClock(Instant.parse("2026-11-27T10:00:10Z"));
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(clock, Duration.ofMinutes(1));

		for (int i = 0; i < 3; i++) {
			assertThat(limiter.tryAcquire("ip-1", 3).allowed()).isTrue();
		}
		FixedWindowRateLimiter.Decision rejected = limiter.tryAcquire("ip-1", 3);

		assertThat(rejected.allowed()).isFalse();
		// Cửa sổ kết thúc lúc 10:01:00, còn 50 giây.
		assertThat(rejected.retryAfterSeconds()).isEqualTo(50);
	}

	@Test
	void keysAreIndependent() {
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(
				new MutableClock(Instant.parse("2026-11-27T10:00:00Z")), Duration.ofMinutes(1));

		assertThat(limiter.tryAcquire("login:1.1.1.1", 1).allowed()).isTrue();
		assertThat(limiter.tryAcquire("login:1.1.1.1", 1).allowed()).isFalse();
		assertThat(limiter.tryAcquire("login:2.2.2.2", 1).allowed()).isTrue();
		assertThat(limiter.tryAcquire("register:1.1.1.1", 1).allowed()).isTrue();
	}

	@Test
	void counterResetsInTheNextWindow() {
		MutableClock clock = new MutableClock(Instant.parse("2026-11-27T10:00:30Z"));
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(clock, Duration.ofMinutes(1));
		assertThat(limiter.tryAcquire("k", 1).allowed()).isTrue();
		assertThat(limiter.tryAcquire("k", 1).allowed()).isFalse();

		clock.advance(Duration.ofSeconds(31));

		assertThat(limiter.tryAcquire("k", 1).allowed()).isTrue();
		assertThat(limiter.tryAcquire("k", 1).allowed()).isFalse();
	}

	@Test
	void expiredCountersAreSweptSoMemoryDoesNotGrow() {
		MutableClock clock = new MutableClock(Instant.parse("2026-11-27T10:00:00Z"));
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(clock, Duration.ofMinutes(1));
		for (int i = 0; i < 50; i++) {
			limiter.tryAcquire("ip-" + i, 5);
		}
		assertThat(limiter.trackedKeys()).isEqualTo(50);

		clock.advance(Duration.ofMinutes(2));
		limiter.sweep(clock.millis() / Duration.ofMinutes(1).toMillis());

		assertThat(limiter.trackedKeys()).isZero();
	}

	@Test
	void rejectsNonPositiveWindow() {
		assertThatThrownBy(() -> new FixedWindowRateLimiter(Clock.systemUTC(), Duration.ZERO))
				.isInstanceOf(IllegalArgumentException.class);
	}

}
