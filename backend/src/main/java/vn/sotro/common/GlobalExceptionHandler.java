package vn.sotro.common;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Chuyển mọi lỗi về cùng một định dạng {@link ApiError}. Không ghi dữ liệu nhạy cảm vào log. */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(BusinessException.class)
	ResponseEntity<ApiError> handleBusiness(BusinessException ex) {
		return ResponseEntity.status(ex.getStatus())
				.body(new ApiError(ex.getCode(), ex.getMessage(), ex.getFieldErrors()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
		List<ApiError.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
				.map(e -> new ApiError.FieldError(e.getField(), e.getDefaultMessage()))
				.toList();
		ApiError body = new ApiError("VALIDATION_ERROR", "Dữ liệu nhập chưa hợp lệ", fieldErrors);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(ApiError.of("MALFORMED_REQUEST", "Nội dung yêu cầu không đúng định dạng"));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(ApiError.of("INVALID_PARAMETER", "Tham số \"" + ex.getName() + "\" không hợp lệ"));
	}

	/** Lưới an toàn cho xung đột ghi đồng thời (ràng buộc unique, khóa ngoại) mà service chưa kiểm tra trước. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex) {
		log.warn("Vi phạm ràng buộc dữ liệu: {}", ex.getClass().getSimpleName());
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(ApiError.of("DATA_CONFLICT", "Dữ liệu bị trùng hoặc đang được sử dụng ở nơi khác"));
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> handleUnexpected(Exception ex) {
		// Lỗi do Spring chuẩn bị sẵn (ví dụ 404 không tìm thấy route): giữ nguyên mã trạng thái.
		if (ex instanceof ErrorResponse springError) {
			HttpStatusCode status = springError.getStatusCode();
			return ResponseEntity.status(status).body(ApiError.of("HTTP_" + status.value(), "Yêu cầu không hợp lệ"));
		}
		log.error("Lỗi không mong muốn: {}", ex.getClass().getSimpleName());
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(ApiError.of("INTERNAL_ERROR", "Có lỗi xảy ra, vui lòng thử lại sau"));
	}

}
