package vn.sotro.property.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dùng cho cả tạo mới và cập nhật cơ sở. Thông tin ngân hàng không bắt buộc ngay từ đầu. */
public record PropertyRequest(
		@NotBlank(message = "Vui lòng nhập tên cơ sở")
		@Size(max = 100, message = "Tên cơ sở không được quá 100 ký tự")
		String name,

		@Size(max = 255, message = "Địa chỉ không được quá 255 ký tự")
		String address,

		@Size(max = 100, message = "Tên ngân hàng không được quá 100 ký tự")
		String bankName,

		@Size(max = 30, message = "Số tài khoản không được quá 30 ký tự")
		String bankAccount,

		@Size(max = 100, message = "Tên chủ tài khoản không được quá 100 ký tự")
		String bankAccountName
) {
}
