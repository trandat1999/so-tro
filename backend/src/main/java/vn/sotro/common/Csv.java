package vn.sotro.common;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Ghi CSV an toàn cho Excel.
 * <ul>
 *   <li>Ô chứa dấu phân cách, dấu nháy kép hoặc xuống dòng được bọc trong dấu nháy kép, nháy kép bên trong được nhân đôi.</li>
 *   <li>Chống chèn công thức (CSV injection): ô bắt đầu bằng {@code = + - @} được thêm một dấu nháy đơn đứng đầu,
 *       để Excel hiểu là chữ chứ không phải công thức.</li>
 *   <li>Mỗi dòng kết thúc bằng CRLF.</li>
 * </ul>
 */
public final class Csv {

	/** Byte order mark UTF-8, giúp Excel nhận đúng tiếng Việt có dấu. */
	public static final String UTF8_BOM = "\uFEFF";

	private static final String LINE_END = "\r\n";

	private Csv() {
	}

	/** Một ô: null thành rỗng, chống chèn công thức, rồi thêm dấu nháy kép nếu cần. */
	public static String cell(String value, char delimiter) {
		if (value == null || value.isEmpty()) {
			return "";
		}
		String safe = startsLikeFormula(value) ? "'" + value : value;
		boolean needsQuotes = safe.indexOf(delimiter) >= 0 || safe.indexOf('"') >= 0
				|| safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
		return needsQuotes ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
	}

	public static String row(List<String> cells, char delimiter) {
		return cells.stream().map(cell -> cell(cell, delimiter))
				.collect(Collectors.joining(String.valueOf(delimiter))) + LINE_END;
	}

	private static boolean startsLikeFormula(String value) {
		char first = value.charAt(0);
		return first == '=' || first == '+' || first == '-' || first == '@';
	}

}
