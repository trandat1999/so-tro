package vn.sotro.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.auth.dto.LoginRequest;
import vn.sotro.auth.dto.OwnerResponse;
import vn.sotro.auth.dto.RegisterRequest;
import vn.sotro.auth.dto.TokenResponse;
import vn.sotro.common.BusinessException;

@Service
public class AuthService {

	private static final String INVALID_CREDENTIALS_MESSAGE = "Số điện thoại hoặc mật khẩu không đúng";
	private static final int REFRESH_TOKEN_BYTES = 32;

	private final OwnerRepository owners;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final JwtProperties properties;
	private final Clock clock;
	private final SecureRandom secureRandom = new SecureRandom();
	/** Hash giả để so sánh mật khẩu khi số điện thoại không tồn tại, tránh lộ thông tin qua thời gian phản hồi. */
	private final String dummyPasswordHash;

	public AuthService(OwnerRepository owners, RefreshTokenRepository refreshTokens,
			PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService,
			JwtProperties properties, Clock clock) {
		this.owners = owners;
		this.refreshTokens = refreshTokens;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.properties = properties;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
	}

	@Transactional
	public TokenResponse register(RegisterRequest request) {
		String phone = normalizePhoneOrThrow(request.phone());
		if (owners.existsByPhone(phone)) {
			throw new BusinessException(HttpStatus.CONFLICT, "PHONE_ALREADY_REGISTERED",
					"Số điện thoại này đã được đăng ký");
		}
		Owner owner;
		try {
			owner = owners.saveAndFlush(new Owner(request.name().trim(), phone,
					passwordEncoder.encode(request.password())));
		} catch (DataIntegrityViolationException ex) {
			// Hai yêu cầu đăng ký cùng số điện thoại lọt qua kiểm tra ở trên: ràng buộc unique chặn lại.
			throw new BusinessException(HttpStatus.CONFLICT, "PHONE_ALREADY_REGISTERED",
					"Số điện thoại này đã được đăng ký");
		}
		return issueTokens(owner.getId());
	}

	@Transactional
	public TokenResponse login(LoginRequest request) {
		Optional<Owner> owner = PhoneNumber.normalize(request.phone()).flatMap(owners::findByPhone);
		String hashToCheck = owner.map(Owner::getPasswordHash).orElse(dummyPasswordHash);
		boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);
		if (owner.isEmpty() || !passwordMatches) {
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", INVALID_CREDENTIALS_MESSAGE);
		}
		return issueTokens(owner.get().getId());
	}

	/** Xoay vòng refresh token: token cũ bị thu hồi ngay, cấp cặp token mới. */
	@Transactional
	public TokenResponse refresh(String rawRefreshToken) {
		Instant now = clock.instant();
		RefreshToken stored = refreshTokens.findByTokenHash(sha256Hex(rawRefreshToken))
				.filter(token -> token.isUsable(now))
				.orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID",
						"Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại"));
		stored.revoke(now);
		return issueTokens(stored.getOwnerId());
	}

	@Transactional(readOnly = true)
	public OwnerResponse currentOwner(Long ownerId) {
		Owner owner = owners.findById(ownerId)
				.orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "OWNER_NOT_FOUND",
						"Tài khoản không tồn tại"));
		return new OwnerResponse(owner.getId(), owner.getName(), owner.getPhone());
	}

	private TokenResponse issueTokens(Long ownerId) {
		String accessToken = jwtTokenService.createAccessToken(ownerId);
		String rawRefreshToken = newRawRefreshToken();
		Instant expiresAt = clock.instant().plus(properties.refreshTokenTtl());
		refreshTokens.save(new RefreshToken(ownerId, sha256Hex(rawRefreshToken), expiresAt));
		return new TokenResponse(accessToken, rawRefreshToken, "Bearer",
				properties.accessTokenTtl().toSeconds());
	}

	private String normalizePhoneOrThrow(String rawPhone) {
		return PhoneNumber.normalize(rawPhone).orElseThrow(() -> new BusinessException(
				HttpStatus.BAD_REQUEST, "INVALID_PHONE",
				"Số điện thoại không đúng định dạng, ví dụ 0912345678"));
	}

	private String newRawRefreshToken() {
		byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	static String sha256Hex(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("Thuật toán SHA-256 không khả dụng", ex);
		}
	}

}
