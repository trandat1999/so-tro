package vn.sotro.common.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Mã hóa AES-256-GCM. Đầu ra là Base64 của (IV 12 byte || ciphertext || tag).
 * Mỗi lần mã hóa dùng IV ngẫu nhiên nên cùng một giá trị cho ra kết quả khác nhau.
 */
@Component
public class AesGcmCipher {

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	private final SecretKeySpec key;
	private final SecureRandom random = new SecureRandom();

	public AesGcmCipher(CryptoProperties properties) {
		try {
			byte[] keyBytes = MessageDigest.getInstance("SHA-256")
					.digest(properties.key().getBytes(StandardCharsets.UTF_8));
			this.key = new SecretKeySpec(keyBytes, "AES");
		} catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Không khởi tạo được khóa mã hóa", ex);
		}
	}

	public String encrypt(String plaintext) {
		byte[] iv = new byte[IV_BYTES];
		random.nextBytes(iv);
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
			byte[] payload = ByteBuffer.allocate(iv.length + ciphertext.length).put(iv).put(ciphertext).array();
			return Base64.getEncoder().encodeToString(payload);
		} catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Mã hóa thất bại", ex);
		}
	}

	public String decrypt(String encoded) {
		try {
			byte[] payload = Base64.getDecoder().decode(encoded);
			ByteBuffer buffer = ByteBuffer.wrap(payload);
			byte[] iv = new byte[IV_BYTES];
			buffer.get(iv);
			byte[] ciphertext = new byte[buffer.remaining()];
			buffer.get(ciphertext);
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
		} catch (GeneralSecurityException | IllegalArgumentException ex) {
			// Không ghi giá trị giải mã hoặc chi tiết khóa vào thông báo lỗi.
			throw new IllegalStateException("Giải mã thất bại: dữ liệu bị hỏng hoặc sai khóa", ex);
		}
	}

}
