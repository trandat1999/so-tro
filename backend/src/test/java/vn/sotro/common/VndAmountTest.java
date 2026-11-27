package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VndAmountTest {

	private static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
	private static final Validator VALIDATOR = FACTORY.getValidator();

	record Holder(@VndAmount BigDecimal amount) {
	}

	@AfterAll
	static void close() {
		FACTORY.close();
	}

	@ParameterizedTest
	@ValueSource(strings = {"0", "1", "3500", "1500000", "999999999999"})
	void acceptsNonNegativeWholeAmounts(String value) {
		assertThat(VALIDATOR.validate(new Holder(new BigDecimal(value)))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {"-1", "1500.5", "0.01", "1000000000000"})
	void rejectsNegativeFractionalOrTooLargeAmounts(String value) {
		assertThat(VALIDATOR.validate(new Holder(new BigDecimal(value)))).hasSize(1);
	}

	@Test
	void rejectsNull() {
		assertThat(VALIDATOR.validate(new Holder(null))).hasSize(1);
	}

}
