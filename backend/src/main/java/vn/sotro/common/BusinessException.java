package vn.sotro.common;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ có mã và thông báo tiếng Việt thân thiện, trả về cho người dùng. */
public class BusinessException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	public BusinessException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	/** Không tìm thấy, hoặc tài nguyên thuộc chủ trọ khác (không tiết lộ là có tồn tại hay không). */
	public static BusinessException notFound(String code, String message) {
		return new BusinessException(HttpStatus.NOT_FOUND, code, message);
	}

	/** Xung đột với dữ liệu hiện có (trùng mã, đang được sử dụng...). */
	public static BusinessException conflict(String code, String message) {
		return new BusinessException(HttpStatus.CONFLICT, code, message);
	}

	/** Dữ liệu gửi lên vi phạm quy tắc nghiệp vụ. */
	public static BusinessException badRequest(String code, String message) {
		return new BusinessException(HttpStatus.BAD_REQUEST, code, message);
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

}
