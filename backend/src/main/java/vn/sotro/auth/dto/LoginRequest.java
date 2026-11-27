package vn.sotro.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@NotBlank(message = "Vui lòng nhập số điện thoại")
		String phone,

		@NotBlank(message = "Vui lòng nhập mật khẩu")
		String password
) {
}
