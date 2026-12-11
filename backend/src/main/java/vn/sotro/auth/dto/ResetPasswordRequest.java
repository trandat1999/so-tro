package vn.sotro.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
		@NotBlank(message = "Vui lòng nhập số điện thoại")
		String phone,

		@NotBlank(message = "Vui lòng nhập mã xác nhận")
		@Pattern(regexp = "\\d{6}", message = "Mã xác nhận gồm 6 chữ số")
		String code,

		@NotBlank(message = "Vui lòng nhập mật khẩu mới")
		@Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự")
		String newPassword
) {
}
