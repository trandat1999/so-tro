package vn.sotro.admin;

import java.time.Clock;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.admin.dto.AdminOwnerDetail;
import vn.sotro.admin.dto.ResetOwnerPasswordRequest;
import vn.sotro.auth.Owner;
import vn.sotro.auth.OwnerRepository;
import vn.sotro.auth.PasswordResetCodeRepository;
import vn.sotro.auth.RefreshTokenRepository;
import vn.sotro.common.BusinessException;

@Service
public class AdminOwnerService {

	private final OwnerRepository owners;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordResetCodeRepository resetCodes;
	private final PasswordEncoder passwordEncoder;
	private final AdminReportService reports;
	private final Clock clock;

	public AdminOwnerService(OwnerRepository owners, RefreshTokenRepository refreshTokens,
			PasswordResetCodeRepository resetCodes, PasswordEncoder passwordEncoder, AdminReportService reports,
			Clock clock) {
		this.owners = owners;
		this.refreshTokens = refreshTokens;
		this.resetCodes = resetCodes;
		this.passwordEncoder = passwordEncoder;
		this.reports = reports;
		this.clock = clock;
	}

	@Transactional
	public void resetPassword(long ownerId, ResetOwnerPasswordRequest request) {
		Owner owner = requireOwner(ownerId);
		owner.changePasswordHash(passwordEncoder.encode(request.newPassword()));
		refreshTokens.deleteByOwnerId(ownerId);
		resetCodes.deleteByOwnerId(ownerId);
	}

	@Transactional
	public AdminOwnerDetail disable(long ownerId) {
		Owner owner = requireOwner(ownerId);
		if (owner.getDisabledAt() == null) {
			owner.disable(clock.instant());
		}
		owners.saveAndFlush(owner);
		refreshTokens.deleteByOwnerId(ownerId);
		resetCodes.deleteByOwnerId(ownerId);
		return reports.owner(ownerId);
	}

	@Transactional
	public AdminOwnerDetail enable(long ownerId) {
		Owner owner = requireOwner(ownerId);
		owner.enable();
		owners.saveAndFlush(owner);
		return reports.owner(ownerId);
	}

	private Owner requireOwner(long ownerId) {
		return owners.findById(ownerId)
				.orElseThrow(() -> BusinessException.notFound("OWNER_NOT_FOUND", "Không tìm thấy chủ trọ"));
	}

}
