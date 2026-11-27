package vn.sotro.common.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Khóa mã hóa cột nhạy cảm (CCCD). Chuỗi bất kỳ tối thiểu 32 ký tự, khóa AES-256 được suy ra bằng SHA-256.
 * Khi deploy phải đặt CRYPTO_KEY thật; đổi khóa sau khi đã có dữ liệu sẽ làm mất khả năng đọc CCCD cũ.
 */
@ConfigurationProperties(prefix = "app.crypto")
public record CryptoProperties(String key) {

	private static final int MIN_KEY_LENGTH = 32;

	public CryptoProperties {
		if (key == null || key.length() < MIN_KEY_LENGTH) {
			throw new IllegalStateException("app.crypto.key phải có ít nhất 32 ký tự");
		}
	}

}
