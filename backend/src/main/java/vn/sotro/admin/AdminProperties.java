package vn.sotro.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Tài khoản quản trị tạo một lần lúc khởi động, nếu chưa có.
 * Để trống số điện thoại hoặc mật khẩu thì không tạo, và trang quản trị không đăng nhập được.
 */
@ConfigurationProperties("app.admin")
public record AdminProperties(
		@DefaultValue("Quản trị") String name,
		@DefaultValue("") String phone,
		@DefaultValue("") String password
) {
}
