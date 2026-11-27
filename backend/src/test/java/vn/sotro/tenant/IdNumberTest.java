package vn.sotro.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IdNumberTest {

	@Test
	void normalizeRemovesSpacesDotsAndDashes() {
		assertThat(IdNumber.normalize("001 234.567-890")).contains("001234567890");
	}

	@Test
	void acceptsNineDigitOldIdCard() {
		assertThat(IdNumber.normalize("123456789")).contains("123456789");
	}

	@Test
	void rejectsWrongLengthOrLetters() {
		assertThat(IdNumber.normalize("12345")).isEmpty();
		assertThat(IdNumber.normalize("12345678A")).isEmpty();
		assertThat(IdNumber.normalize("1234567890123")).isEmpty();
	}

	@Test
	void maskShowsOnlyLastFourDigits() {
		assertThat(IdNumber.mask("001234567890")).isEqualTo("********7890");
	}

	@Test
	void maskOfNullIsNull() {
		assertThat(IdNumber.mask(null)).isNull();
	}

}
