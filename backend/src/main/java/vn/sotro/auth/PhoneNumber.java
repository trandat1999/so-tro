package vn.sotro.auth;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa số điện thoại Việt Nam về dạng 0xxxxxxxxx (10 số, bỏ khoảng trắng, dấu chấm, gạch ngang).
 * Đổi tiền tố +84 thành 0 để một người chỉ có một tài khoản dù nhập kiểu nào.
 */
public final class PhoneNumber {

	private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-()]");
	private static final Pattern VN_MOBILE_OR_LANDLINE = Pattern.compile("^0\\d{9}$");

	private PhoneNumber() {
	}

	/** Trả về số đã chuẩn hóa, hoặc rỗng nếu không đúng định dạng. */
	public static Optional<String> normalize(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String cleaned = SEPARATORS.matcher(raw.trim()).replaceAll("");
		if (cleaned.startsWith("+84")) {
			cleaned = "0" + cleaned.substring(3);
		}
		return VN_MOBILE_OR_LANDLINE.matcher(cleaned).matches() ? Optional.of(cleaned) : Optional.empty();
	}

}
