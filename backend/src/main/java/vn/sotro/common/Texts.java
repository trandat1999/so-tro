package vn.sotro.common;

/** Tiện ích chuẩn hóa chuỗi nhập từ người dùng. */
public final class Texts {

	private Texts() {
	}

	/** Cắt khoảng trắng hai đầu; chuỗi rỗng hoặc chỉ có khoảng trắng được coi là không nhập (null). */
	public static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
