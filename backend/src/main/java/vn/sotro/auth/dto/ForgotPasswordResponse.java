package vn.sotro.auth.dto;

/**
 * {@code devCode} chỉ có khi chạy thử trên máy ({@code app.password-reset.expose-code=true}) và số điện thoại đã đăng ký.
 * Trên server trường này luôn null. Không dùng để biết số điện thoại có tồn tại hay không ở bản production.
 */
public record ForgotPasswordResponse(String message, String devCode) {
}
