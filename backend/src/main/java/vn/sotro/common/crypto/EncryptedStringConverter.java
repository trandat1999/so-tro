package vn.sotro.common.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/** Mã hóa một cột chuỗi khi ghi xuống database và giải mã khi đọc lên. Dùng bằng {@code @Convert}. */
@Converter
@Component
public class EncryptedStringConverter implements AttributeConverter<String, String> {

	private final AesGcmCipher cipher;

	public EncryptedStringConverter(AesGcmCipher cipher) {
		this.cipher = cipher;
	}

	@Override
	public String convertToDatabaseColumn(String attribute) {
		return attribute == null ? null : cipher.encrypt(attribute);
	}

	@Override
	public String convertToEntityAttribute(String dbData) {
		return dbData == null ? null : cipher.decrypt(dbData);
	}

}
