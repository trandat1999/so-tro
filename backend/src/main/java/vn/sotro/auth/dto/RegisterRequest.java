package vn.sotro.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "Vui lòng nhập họ tên")
		@Size(max = 100, message = "Họ tên không được quá 100 ký tự")
		String name,

		@NotBlank(message = "Vui lòng nhập số điện thoại")
		String phone,

		// BCrypt chỉ xử lý 72 byte đầu, nên giới hạn 72 ký tự.
		@NotBlank(message = "Vui lòng nhập mật khẩu")
		@Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự")
		String password,

		@AssertTrue(message = "Bạn cần đồng ý Điều khoản sử dụng và Chính sách quyền riêng tư trước khi đăng ký")
		boolean acceptPrivacy
) {
}
