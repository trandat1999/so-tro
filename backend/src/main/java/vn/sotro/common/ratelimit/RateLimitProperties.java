package vn.sotro.common.ratelimit;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Giới hạn số yêu cầu theo địa chỉ IP trong một cửa sổ thời gian (mặc định 1 phút).
 * Giá trị mặc định ở đây là mức dùng thật; môi trường test ghi đè để không cản các test khác.
 */
@ConfigurationProperties("app.rate-limit")
public record RateLimitProperties(
		@DefaultValue("1m") Duration window,
		@DefaultValue("60") int publicInvoice,
		@DefaultValue("10") int login,
		@DefaultValue("5") int register,
		@DefaultValue("30") int refresh,
		@DefaultValue("3") int forgotPassword,
		@DefaultValue("10") int resetPassword,
		@DefaultValue("5") int adminLogin
) {
}
