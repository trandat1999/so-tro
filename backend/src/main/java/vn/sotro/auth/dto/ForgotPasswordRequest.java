package vn.sotro.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordRequest(
		@NotBlank(message = "Vui lòng nhập số điện thoại")
		String phone
) {
}
