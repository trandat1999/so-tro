package vn.sotro.admin;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.admin.dto.AdminOwnerDetail;
import vn.sotro.admin.dto.AdminOwnerSummary;
import vn.sotro.admin.dto.AdminSummaryResponse;
import vn.sotro.admin.dto.ResetOwnerPasswordRequest;
import vn.sotro.auth.dto.LoginRequest;
import vn.sotro.auth.dto.RefreshRequest;
import vn.sotro.auth.dto.TokenResponse;
import vn.sotro.common.PageResponse;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

	private final AdminAuthService auth;
	private final AdminReportService reports;
	private final AdminOwnerService owners;

	public AdminController(AdminAuthService auth, AdminReportService reports, AdminOwnerService owners) {
		this.auth = auth;
		this.reports = reports;
		this.owners = owners;
	}

	@PostMapping("/login")
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return auth.login(request);
	}

	@PostMapping("/refresh")
	TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return auth.refresh(request.refreshToken());
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@Valid @RequestBody RefreshRequest request) {
		auth.logout(request.refreshToken());
	}

	@GetMapping("/me")
	AdminProfile me(@CurrentAdminId Long adminId) {
		return auth.current(adminId);
	}

	@GetMapping("/summary")
	AdminSummaryResponse summary() {
		return reports.summary();
	}

	@GetMapping("/owners")
	PageResponse<AdminOwnerSummary> owners(@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return reports.owners(q, page, size);
	}

	@GetMapping("/owners/{ownerId}")
	AdminOwnerDetail owner(@PathVariable long ownerId) {
		return reports.owner(ownerId);
	}

	@PostMapping("/owners/{ownerId}/password")
	ResponseEntity<Void> resetPassword(@PathVariable long ownerId,
			@Valid @RequestBody ResetOwnerPasswordRequest request) {
		owners.resetPassword(ownerId, request);
		return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
	}

	@PostMapping("/owners/{ownerId}/disable")
	AdminOwnerDetail disable(@PathVariable long ownerId) {
		return owners.disable(ownerId);
	}

	@PostMapping("/owners/{ownerId}/enable")
	AdminOwnerDetail enable(@PathVariable long ownerId) {
		return owners.enable(ownerId);
	}

}
