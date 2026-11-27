package vn.sotro.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmCipherTest {

	private static final String KEY = "khoa-test-dai-it-nhat-32-ky-tu-abcdef";

	private final AesGcmCipher cipher = new AesGcmCipher(new CryptoProperties(KEY));

	@Test
	void roundTripRestoresOriginalText() {
		String encrypted = cipher.encrypt("001234567890");

		assertThat(cipher.decrypt(encrypted)).isEqualTo("001234567890");
	}

	@Test
	void ciphertextDoesNotContainPlaintext() {
		String encrypted = cipher.encrypt("001234567890");

		assertThat(encrypted).doesNotContain("001234567890");
	}

	@Test
	void sameInputEncryptsDifferentlyBecauseIvIsRandom() {
		assertThat(cipher.encrypt("001234567890")).isNotEqualTo(cipher.encrypt("001234567890"));
	}

	@Test
	void unicodeTextRoundTrips() {
		assertThat(cipher.decrypt(cipher.encrypt("Nguyễn Văn Á"))).isEqualTo("Nguyễn Văn Á");
	}

	@Test
	void tamperedCiphertextIsRejected() {
		// Lật một bit trong byte dữ liệu (không phải ký tự Base64 đệm, vì ký tự đó có thể chứa bit thừa).
		byte[] payload = Base64.getDecoder().decode(cipher.encrypt("001234567890"));
		payload[payload.length - 1] ^= 0x01;
		String tampered = Base64.getEncoder().encodeToString(payload);

		assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void wrongKeyCannotDecrypt() {
		String encrypted = cipher.encrypt("001234567890");
		AesGcmCipher otherKey = new AesGcmCipher(new CryptoProperties("khoa-khac-hoan-toan-32-ky-tu-xyz1"));

		assertThatThrownBy(() -> otherKey.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void shortKeyIsRejectedWhenBuildingProperties() {
		assertThatThrownBy(() -> new CryptoProperties("qua-ngan"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 ký tự");
	}

}
