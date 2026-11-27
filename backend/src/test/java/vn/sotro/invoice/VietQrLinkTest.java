package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class VietQrLinkTest {

	private static final String CONTENT = "TIEN TRO P101 T02 2026";

	@Test
	void buildsQuickLinkWithEncodedQuery() {
		String url = VietQrLink.build("Vietcombank", "0123456789", "NGUYEN VAN A", new BigDecimal("3255000"), CONTENT)
				.orElseThrow();

		assertThat(url).isEqualTo("https://img.vietqr.io/image/970436-0123456789-compact2.png"
				+ "?amount=3255000&addInfo=TIEN%20TRO%20P101%20T02%202026&accountName=NGUYEN%20VAN%20A");
	}

	@Test
	void encodesVietnameseAccountNameAsUtf8() {
		String url = VietQrLink.build("MB", "99999", "Nguyễn Văn A", new BigDecimal("1000"), CONTENT).orElseThrow();

		assertThat(url).contains("accountName=Nguy%E1%BB%85n%20V%C4%83n%20A");
		assertThat(url).startsWith("https://img.vietqr.io/image/970422-99999-compact2.png?amount=1000");
	}

	@Test
	void stripsSpacesFromAccountNumberAndDropsDecimals() {
		String url = VietQrLink.build("BIDV", "1234 5678 90", null, new BigDecimal("2500000.00"), CONTENT)
				.orElseThrow();

		assertThat(url).isEqualTo("https://img.vietqr.io/image/970418-1234567890-compact2.png"
				+ "?amount=2500000&addInfo=TIEN%20TRO%20P101%20T02%202026");
	}

	@Test
	void specialCharactersInNameCannotBreakTheQuery() {
		String url = VietQrLink.build("ACB", "123", "A&B=C+D#E", new BigDecimal("1000"), CONTENT).orElseThrow();

		assertThat(url).contains("accountName=A%26B%3DC%2BD%23E");
		assertThat(url.indexOf('#')).isNegative();
	}

	@Test
	void noLinkWhenAmountIsNotPositiveOrDataMissingOrBankUnknown() {
		assertThat(VietQrLink.build("Vietcombank", "123", "A", BigDecimal.ZERO, CONTENT)).isEmpty();
		assertThat(VietQrLink.build("Vietcombank", "123", "A", new BigDecimal("-5"), CONTENT)).isEmpty();
		assertThat(VietQrLink.build("Vietcombank", "123", "A", null, CONTENT)).isEmpty();
		assertThat(VietQrLink.build("Vietcombank", null, "A", new BigDecimal("1000"), CONTENT)).isEmpty();
		assertThat(VietQrLink.build("Ngân hàng lạ", "123", "A", new BigDecimal("1000"), CONTENT)).isEmpty();
		// Số tài khoản có ký tự lạ thì không đưa vào URL.
		assertThat(VietQrLink.build("Vietcombank", "123/../x", "A", new BigDecimal("1000"), CONTENT)).isEmpty();
	}

}
