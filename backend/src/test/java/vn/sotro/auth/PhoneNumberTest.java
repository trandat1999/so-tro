package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

	@ParameterizedTest
	@CsvSource({
			"0912345678, 0912345678",
			"+84912345678, 0912345678",
			"091 234 5678, 0912345678",
			"091-234-5678, 0912345678",
			"091.234.5678, 0912345678",
			"  0912345678  , 0912345678",
			"+84 91 234 5678, 0912345678"
	})
	void normalizesCommonFormats(String raw, String expected) {
		assertThat(PhoneNumber.normalize(raw)).contains(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = {"12345", "09123456789", "+1 555 123 4567", "abcdefghij", "+8491234567"})
	void rejectsInvalidNumbers(String raw) {
		assertThat(PhoneNumber.normalize(raw)).isEmpty();
	}

	@Test
	void rejectsNull() {
		assertThat(PhoneNumber.normalize(null)).isEmpty();
	}

	@ParameterizedTest
	@NullAndEmptySource
	void rejectsBlankInput(String raw) {
		assertThat(PhoneNumber.normalize(raw)).isEmpty();
	}

}
