package vn.sotro.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Quên mật khẩu. {@code exposeCode} chỉ được bật khi chạy thử trên máy: API trả mã 6 số trong phản hồi.
 * Trên server công khai phải tắt, nếu không ai biết số điện thoại cũng đặt lại được mật khẩu.
 */
@ConfigurationProperties("app.password-reset")
public record PasswordResetProperties(
		@DefaultValue("10m") Duration ttl,
		@DefaultValue("5") int maxAttempts,
		@DefaultValue("false") boolean exposeCode
) {

	public PasswordResetProperties {
		if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.compareTo(Duration.ofHours(1)) > 0) {
			throw new IllegalStateException("app.password-reset.ttl phải lớn hơn 0 và không quá 1 giờ");
		}
		if (maxAttempts < 1 || maxAttempts > 10) {
			throw new IllegalStateException("app.password-reset.max-attempts phải từ 1 đến 10");
		}
	}

}
