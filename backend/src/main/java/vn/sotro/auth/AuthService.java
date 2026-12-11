package vn.sotro.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.admin.AdminAccountRepository;
import vn.sotro.auth.dto.ChangePasswordRequest;
import vn.sotro.auth.dto.ForgotPasswordRequest;
import vn.sotro.auth.dto.ForgotPasswordResponse;
import vn.sotro.auth.dto.LoginRequest;
import vn.sotro.auth.dto.OwnerResponse;
import vn.sotro.auth.dto.RegisterRequest;
import vn.sotro.auth.dto.ResetPasswordRequest;
import vn.sotro.auth.dto.TokenResponse;
import vn.sotro.common.ApiError;
import vn.sotro.common.BusinessException;

@Service
public class AuthService {

	private static final String INVALID_CREDENTIALS_MESSAGE = "Số điện thoại hoặc mật khẩu không đúng";
	private static final String FORGOT_MESSAGE = "Nếu số điện thoại này đã đăng ký, hãy dùng mã 6 số để đặt mật khẩu mới";
	private static final String INVALID_RESET_MESSAGE = "Mã xác nhận không đúng hoặc đã hết hạn";
	private static final String RESET_UNAVAILABLE_MESSAGE =
			"Chưa gửi được mã xác nhận. Vui lòng liên hệ người quản lý phần mềm.";
	private static final int REFRESH_TOKEN_BYTES = 32;
	private static final int RESET_CODE_BOUND = 1_000_000;
	/** Giữ token đã thu hồi thêm một thời gian để còn phát hiện việc dùng lại, rồi mới xóa hẳn. */
	static final Duration REVOKED_TOKEN_RETENTION = Duration.ofDays(30);

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final OwnerRepository owners;
	private final AdminAccountRepository adminAccounts;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordResetCodeRepository resetCodes;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final JwtProperties properties;
	private final PasswordResetProperties resetProperties;
	private final Clock clock;
	private final SecureRandom secureRandom = new SecureRandom();
	/** Hash giả để so sánh mật khẩu khi số điện thoại không tồn tại, tránh lộ thông tin qua thời gian phản hồi. */
	private final String dummyPasswordHash;
	/** Hash giả để so sánh mã đặt lại mật khẩu khi không có mã, cùng lý do với mật khẩu. */
	private final String dummyCodeHash;

	public AuthService(OwnerRepository owners, AdminAccountRepository adminAccounts,
			RefreshTokenRepository refreshTokens, PasswordResetCodeRepository resetCodes, PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService, JwtProperties properties, PasswordResetProperties resetProperties,
			Clock clock) {
		this.owners = owners;
		this.adminAccounts = adminAccounts;
		this.refreshTokens = refreshTokens;
		this.resetCodes = resetCodes;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.properties = properties;
		this.resetProperties = resetProperties;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
		this.dummyCodeHash = passwordEncoder.encode("000000");
	}

	@Transactional
	public TokenResponse register(RegisterRequest request) {
		String phone = normalizePhoneOrThrow(request.phone());
		if (owners.existsByPhone(phone) || adminAccounts.existsByPhone(phone)) {
			throw new BusinessException(HttpStatus.CONFLICT, "PHONE_ALREADY_REGISTERED",
					"Số điện thoại này đã được đăng ký");
		}
		Owner owner = new Owner(request.name().trim(), phone, passwordEncoder.encode(request.password()));
		owner.acceptPrivacyPolicy(clock.instant(), PrivacyPolicy.VERSION);
		try {
			owner = owners.saveAndFlush(owner);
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
		if (owner.get().getDisabledAt() != null) {
			throw new BusinessException(HttpStatus.FORBIDDEN, OwnerAccess.DISABLED_CODE, OwnerAccess.DISABLED_MESSAGE);
		}
		return issueTokens(owner.get().getId());
	}

	/**
	 * Xoay vòng refresh token: token cũ bị thu hồi ngay, cấp cặp token mới.
	 * Token đã thu hồi hoặc đã xoay vòng mà bị gửi lại nghĩa là có thể đã bị đánh cắp: thu hồi mọi phiên của chủ trọ
	 * đó và trả 401 {@code REFRESH_TOKEN_REUSED}. Việc thu hồi phải được lưu dù đang ném lỗi, nên không rollback
	 * khi gặp {@link BusinessException}.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public TokenResponse refresh(String rawRefreshToken) {
		Instant now = clock.instant();
		RefreshToken stored = refreshTokens.lockByTokenHash(sha256Hex(rawRefreshToken))
				.orElseThrow(AuthService::invalidRefreshToken);
		if (stored.isRevoked()) {
			refreshTokens.revokeAllActive(stored.getOwnerId(), now);
			log.warn("Phát hiện refresh token đã thu hồi bị dùng lại, đã thu hồi mọi phiên của chủ trọ id={}",
					stored.getOwnerId());
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REUSED",
					"Phiên đăng nhập không còn an toàn, vui lòng đăng nhập lại");
		}
		if (!stored.isUsable(now)) {
			throw invalidRefreshToken();
		}
		stored.revoke(now);
		return issueTokens(stored.getOwnerId());
	}

	/**
	 * Đăng xuất: thu hồi refresh token được gửi lên. Idempotent và không tiết lộ token có tồn tại hay không
	 * (token lạ, đã thu hồi hay hết hạn đều xử lý im lặng như nhau).
	 */
	@Transactional
	public void logout(String rawRefreshToken) {
		refreshTokens.lockByTokenHash(sha256Hex(rawRefreshToken))
				.filter(token -> !token.isRevoked())
				.ifPresent(token -> token.revoke(clock.instant()));
	}

	/** Xóa refresh token đã hết hạn hoặc đã thu hồi quá {@link #REVOKED_TOKEN_RETENTION}. Trả về số dòng đã xóa. */
	@Transactional
	public int purgeStaleRefreshTokens(Instant now) {
		return refreshTokens.deleteStale(now, now.minus(REVOKED_TOKEN_RETENTION));
	}

	private static BusinessException invalidRefreshToken() {
		return new BusinessException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID",
				"Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại");
	}

	private static BusinessException invalidResetCode() {
		return fieldError("INVALID_RESET_CODE", "code", INVALID_RESET_MESSAGE);
	}

	private static BusinessException fieldError(String code, String field, String message) {
		return new BusinessException(HttpStatus.BAD_REQUEST, code, message,
				List.of(new ApiError.FieldError(field, message)));
	}

	/**
	 * Đổi mật khẩu khi đang đăng nhập. Xóa mọi phiên (refresh token) rồi cấp phiên mới cho thiết bị này,
	 * nên điện thoại khác phải đăng nhập lại. Mật khẩu hiện tại sai trả 400, không trả 401, để không bị đăng xuất.
	 */
	@Transactional
	public TokenResponse changePassword(Long ownerId, ChangePasswordRequest request) {
		Owner owner = owners.findById(ownerId)
				.orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "OWNER_NOT_FOUND",
						"Tài khoản không tồn tại"));
		if (!passwordEncoder.matches(request.currentPassword(), owner.getPasswordHash())) {
			throw fieldError("INVALID_CURRENT_PASSWORD", "currentPassword", "Mật khẩu hiện tại không đúng");
		}
		if (passwordEncoder.matches(request.newPassword(), owner.getPasswordHash())) {
			throw fieldError("PASSWORD_UNCHANGED", "newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại");
		}
		owner.changePasswordHash(passwordEncoder.encode(request.newPassword()));
		refreshTokens.deleteByOwnerId(ownerId);
		return issueTokens(ownerId);
	}

	/**
	 * Cấp mã đặt lại mật khẩu. Khi chưa bật cách gửi mã ({@code expose-code}), trả cùng một lỗi cho mọi số
	 * và không tra cứu tài khoản. Khi đang chạy thử, số chưa đăng ký vẫn trả cùng câu thông báo, không kèm mã.
	 */
	@Transactional
	public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
		if (!resetProperties.exposeCode()) {
			throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_RESET_UNAVAILABLE",
					RESET_UNAVAILABLE_MESSAGE);
		}
		String phone = normalizePhoneOrThrow(request.phone());
		Optional<Owner> owner = owners.findByPhone(phone);
		if (owner.isEmpty()) {
			passwordEncoder.encode(newResetCode());
			return new ForgotPasswordResponse(FORGOT_MESSAGE, null);
		}
		String code = newResetCode();
		resetCodes.deleteByOwnerId(owner.get().getId());
		resetCodes.save(new PasswordResetCode(owner.get().getId(), passwordEncoder.encode(code),
				clock.instant().plus(resetProperties.ttl())));
		return new ForgotPasswordResponse(FORGOT_MESSAGE, code);
	}

	/**
	 * Đặt mật khẩu mới bằng mã 6 số. Sai mã, hết hạn, hết lượt hoặc số chưa đăng ký đều cùng một thông báo.
	 * Lượt nhập sai phải được lưu dù đang trả lỗi.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public TokenResponse resetPassword(ResetPasswordRequest request) {
		String phone = normalizePhoneOrThrow(request.phone());
		Optional<Owner> owner = owners.findByPhone(phone);
		if (owner.isEmpty()) {
			passwordEncoder.matches(request.code(), dummyCodeHash);
			throw invalidResetCode();
		}
		PasswordResetCode stored = resetCodes.lockByOwnerId(owner.get().getId()).orElse(null);
		if (stored == null || stored.isExpired(clock.instant())) {
			passwordEncoder.matches(request.code(), dummyCodeHash);
			if (stored != null) {
				resetCodes.delete(stored);
			}
			throw invalidResetCode();
		}
		if (!passwordEncoder.matches(request.code(), stored.getCodeHash())) {
			stored.recordFailedAttempt();
			if (stored.tooManyAttempts(resetProperties.maxAttempts())) {
				resetCodes.delete(stored);
			}
			throw invalidResetCode();
		}
		owner.get().changePasswordHash(passwordEncoder.encode(request.newPassword()));
		resetCodes.delete(stored);
		refreshTokens.deleteByOwnerId(owner.get().getId());
		return issueTokens(owner.get().getId());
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

	private String newResetCode() {
		return "%06d".formatted(secureRandom.nextInt(RESET_CODE_BOUND));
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
