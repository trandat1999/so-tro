package vn.sotro.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.auth.JwtProperties;
import vn.sotro.auth.JwtTokenService;
import vn.sotro.auth.PhoneNumber;
import vn.sotro.auth.dto.LoginRequest;
import vn.sotro.auth.dto.TokenResponse;
import vn.sotro.common.BusinessException;

@Service
public class AdminAuthService {

	private static final Logger log = LoggerFactory.getLogger(AdminAuthService.class);
	private static final String INVALID_CREDENTIALS = "Số điện thoại hoặc mật khẩu không đúng";
	private static final int REFRESH_TOKEN_BYTES = 32;
	static final Duration REVOKED_TOKEN_RETENTION = Duration.ofDays(30);

	private final AdminAccountRepository accounts;
	private final AdminRefreshTokenRepository refreshTokens;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final JwtProperties properties;
	private final Clock clock;
	private final SecureRandom secureRandom = new SecureRandom();
	private final String dummyPasswordHash;

	public AdminAuthService(AdminAccountRepository accounts, AdminRefreshTokenRepository refreshTokens,
			PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService, JwtProperties properties, Clock clock) {
		this.accounts = accounts;
		this.refreshTokens = refreshTokens;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.properties = properties;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-admin-password-for-timing");
	}

	@Transactional
	public TokenResponse login(LoginRequest request) {
		var account = PhoneNumber.normalize(request.phone()).flatMap(accounts::findByPhone);
		String hashToCheck = account.map(AdminAccount::getPasswordHash).orElse(dummyPasswordHash);
		boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);
		if (account.isEmpty() || !passwordMatches) {
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", INVALID_CREDENTIALS);
		}
		return issueTokens(account.get().getId());
	}

	@Transactional(noRollbackFor = BusinessException.class)
	public TokenResponse refresh(String rawRefreshToken) {
		Instant now = clock.instant();
		AdminRefreshToken stored = refreshTokens.lockByTokenHash(sha256Hex(rawRefreshToken))
				.orElseThrow(AdminAuthService::invalidRefreshToken);
		if (stored.isRevoked()) {
			refreshTokens.revokeAllActive(stored.getAdminId(), now);
			log.warn("Phát hiện refresh token quản trị đã thu hồi bị dùng lại, đã thu hồi mọi phiên admin id={}",
					stored.getAdminId());
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REUSED",
					"Phiên đăng nhập không còn an toàn, vui lòng đăng nhập lại");
		}
		if (!stored.isUsable(now)) {
			throw invalidRefreshToken();
		}
		stored.revoke(now);
		return issueTokens(stored.getAdminId());
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		refreshTokens.lockByTokenHash(sha256Hex(rawRefreshToken))
				.filter(token -> !token.isRevoked())
				.ifPresent(token -> token.revoke(clock.instant()));
	}

	@Transactional(readOnly = true)
	public AdminProfile current(Long adminId) {
		AdminAccount account = accounts.findById(adminId)
				.orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "ADMIN_NOT_FOUND",
						"Tài khoản quản trị không tồn tại"));
		return new AdminProfile(account.getName(), account.getPhone());
	}

	@Transactional
	public int purgeStaleRefreshTokens(Instant now) {
		return refreshTokens.deleteStale(now, now.minus(REVOKED_TOKEN_RETENTION));
	}

	private TokenResponse issueTokens(Long adminId) {
		String accessToken = jwtTokenService.createAdminAccessToken(adminId);
		String rawRefreshToken = newRawRefreshToken();
		Instant expiresAt = clock.instant().plus(properties.refreshTokenTtl());
		refreshTokens.save(new AdminRefreshToken(adminId, sha256Hex(rawRefreshToken), expiresAt));
		return new TokenResponse(accessToken, rawRefreshToken, "Bearer", properties.accessTokenTtl().toSeconds());
	}

	private String newRawRefreshToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static BusinessException invalidRefreshToken() {
		return new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID",
				"Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại");
	}

	private static String sha256Hex(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("Thuật toán SHA-256 không khả dụng", ex);
		}
	}

}
