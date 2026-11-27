package vn.sotro.common;

import java.util.List;

/**
 * Định dạng lỗi JSON thống nhất cho toàn bộ API.
 * code: mã máy đọc được; message: thông báo tiếng Việt; fieldErrors: lỗi theo từng trường (nếu có).
 */
public record ApiError(String code, String message, List<FieldError> fieldErrors) {

	public record FieldError(String field, String message) {
	}

	public static ApiError of(String code, String message) {
		return new ApiError(code, message, List.of());
	}

}
