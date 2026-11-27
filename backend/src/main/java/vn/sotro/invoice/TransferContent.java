package vn.sotro.invoice;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Nội dung chuyển khoản chuẩn hóa để ngân hàng nào cũng nhận: chữ in hoa không dấu, chỉ gồm A-Z, 0-9 và
 * khoảng trắng đơn, tối đa 50 ký tự. Ví dụ phòng P101 kỳ 2026-02: {@code TIEN TRO P101 T02 2026}.
 */
public final class TransferContent {

	public static final int MAX_LENGTH = 50;

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
	private static final Pattern NOT_ALLOWED = Pattern.compile("[^A-Z0-9 ]");
	private static final Pattern SPACES = Pattern.compile("\\s+");

	private TransferContent() {
	}

	/** Nội dung chuyển khoản của hóa đơn phòng {@code roomCode} ở kỳ {@code period} dạng YYYY-MM. */
	public static String forInvoice(String roomCode, String period) {
		String year = period.substring(0, 4);
		String month = period.substring(5, 7);
		String suffix = " T" + month + " " + year;
		String room = normalize(roomCode);
		String prefix = "TIEN TRO ";
		// Mã phòng quá dài thì cắt mã phòng, giữ nguyên kỳ để người nhận biết đúng tháng.
		int roomRoom = MAX_LENGTH - prefix.length() - suffix.length();
		if (room.length() > roomRoom) {
			room = room.substring(0, roomRoom).trim();
		}
		return normalize(prefix + room + suffix);
	}

	/** In hoa, bỏ dấu tiếng Việt (Đ thành D), bỏ ký tự ngoài A-Z 0-9, gộp khoảng trắng, cắt còn 50 ký tự. */
	public static String normalize(String raw) {
		if (raw == null) {
			return "";
		}
		String upper = raw.trim().toUpperCase(Locale.ROOT).replace('Đ', 'D');
		String decomposed = Normalizer.normalize(upper, Normalizer.Form.NFD);
		String plain = COMBINING_MARKS.matcher(decomposed).replaceAll("");
		String cleaned = NOT_ALLOWED.matcher(plain).replaceAll("");
		String collapsed = SPACES.matcher(cleaned).replaceAll(" ").trim();
		return collapsed.length() <= MAX_LENGTH ? collapsed : collapsed.substring(0, MAX_LENGTH).trim();
	}

}
