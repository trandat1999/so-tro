package vn.sotro.tenant;

import java.util.Optional;
import java.util.regex.Pattern;

/** Chuẩn hóa và che số CCCD/CMND. Số đầy đủ không bao giờ được trả về trong API. */
public final class IdNumber {

	private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-]");
	private static final Pattern VALID = Pattern.compile("^(\\d{9}|\\d{12})$");

	private IdNumber() {
	}

	/** Trả về số đã chuẩn hóa (chỉ còn chữ số), hoặc rỗng nếu không đúng định dạng. */
	public static Optional<String> normalize(String raw) {
		String cleaned = SEPARATORS.matcher(raw.trim()).replaceAll("");
		return VALID.matcher(cleaned).matches() ? Optional.of(cleaned) : Optional.empty();
	}

	/** Chỉ hiện 4 số cuối, ví dụ ******1234. */
	public static String mask(String idNumber) {
		if (idNumber == null) {
			return null;
		}
		String lastFour = idNumber.substring(Math.max(0, idNumber.length() - 4));
		return "*".repeat(idNumber.length() - lastFour.length()) + lastFour;
	}

}
