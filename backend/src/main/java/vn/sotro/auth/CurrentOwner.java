package vn.sotro.auth;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lấy owner id của người đang đăng nhập từ JWT. Đây là nguồn duy nhất của owner_id,
 * không bao giờ lấy từ request body hay query.
 */
public final class CurrentOwner {

	private CurrentOwner() {
	}

	public static Long idOf(Jwt jwt) {
		if ("ADMIN".equals(jwt.getClaimAsString("role"))) {
			throw new AuthenticationCredentialsNotFoundException("Không phải tài khoản chủ trọ");
		}
		return Long.valueOf(jwt.getSubject());
	}

}
