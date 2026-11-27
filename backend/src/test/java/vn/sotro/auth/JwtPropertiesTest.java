package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

	private static final String LONG_SECRET = "0123456789abcdef0123456789abcdef";

	@Test
	void acceptsSecretOfAtLeast32Bytes() {
		assertThatCode(() -> new JwtProperties(LONG_SECRET, Duration.ofMinutes(15), Duration.ofDays(30)))
				.doesNotThrowAnyException();
	}

	@Test
	void rejectsShortSecret() {
		assertThatThrownBy(() -> new JwtProperties("too-short", Duration.ofMinutes(15), Duration.ofDays(30)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 byte");
	}

	@Test
	void rejectsNonPositiveTtl() {
		assertThatThrownBy(() -> new JwtProperties(LONG_SECRET, Duration.ZERO, Duration.ofDays(30)))
				.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> new JwtProperties(LONG_SECRET, Duration.ofMinutes(15), Duration.ofSeconds(-1)))
				.isInstanceOf(IllegalStateException.class);
	}

}
