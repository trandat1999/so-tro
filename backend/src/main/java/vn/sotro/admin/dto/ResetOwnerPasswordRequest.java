package vn.sotro.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetOwnerPasswordRequest(
		@NotBlank(message = "Vui lòng nhập mật khẩu mới")
		@Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự")
		String newPassword
) {
}
