package vn.sotro.invoice;

import java.security.SecureRandom;
import java.util.Base64;

/** Mã công khai của hóa đơn: 192 bit ngẫu nhiên, không đoán được và không dùng id tuần tự. */
public final class PublicToken {

	private static final SecureRandom RANDOM = new SecureRandom();

	private PublicToken() {
	}

	public static String generate() {
		byte[] bytes = new byte[24];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
