package vn.sotro.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình JWT (HS256). Secret phải tối thiểu 32 byte, nếu không ứng dụng sẽ không khởi động.
 * Giá trị thật phải đặt qua biến môi trường JWT_SECRET khi deploy.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {

	private static final int MIN_SECRET_BYTES = 32;

	public JwtProperties {
		if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("app.jwt.secret phải có ít nhất 32 byte");
		}
		if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
			throw new IllegalStateException("app.jwt.access-token-ttl phải lớn hơn 0");
		}
		if (refreshTokenTtl == null || refreshTokenTtl.isZero() || refreshTokenTtl.isNegative()) {
			throw new IllegalStateException("app.jwt.refresh-token-ttl phải lớn hơn 0");
		}
	}

}
