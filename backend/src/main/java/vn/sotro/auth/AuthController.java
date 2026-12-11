package vn.sotro.auth;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.dto.ChangePasswordRequest;
import vn.sotro.auth.dto.ForgotPasswordRequest;
import vn.sotro.auth.dto.ForgotPasswordResponse;
import vn.sotro.auth.dto.LoginRequest;
import vn.sotro.auth.dto.OwnerResponse;
import vn.sotro.auth.dto.RefreshRequest;
import vn.sotro.auth.dto.RegisterRequest;
import vn.sotro.auth.dto.ResetPasswordRequest;
import vn.sotro.auth.dto.TokenResponse;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
	}

	@PostMapping("/login")
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return authService.refresh(request.refreshToken());
	}

	/** Thu hồi refresh token. Không cần access token (refresh token chính là thông tin xác thực). */
	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@Valid @RequestBody RefreshRequest request) {
		authService.logout(request.refreshToken());
	}

	@GetMapping("/me")
	OwnerResponse me(@CurrentOwnerId Long ownerId) {
		return authService.currentOwner(ownerId);
	}

	@PostMapping("/change-password")
	ResponseEntity<TokenResponse> changePassword(@CurrentOwnerId Long ownerId,
			@Valid @RequestBody ChangePasswordRequest request) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(authService.changePassword(ownerId, request));
	}

	@PostMapping("/forgot-password")
	ResponseEntity<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.forgotPassword(request));
	}

	@PostMapping("/reset-password")
	ResponseEntity<TokenResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.resetPassword(request));
	}

}
