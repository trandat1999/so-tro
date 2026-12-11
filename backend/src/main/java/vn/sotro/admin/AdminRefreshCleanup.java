package vn.sotro.admin;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dọn refresh token của tài khoản quản trị, cùng lịch với token của chủ trọ. */
@Component
class AdminRefreshCleanup {

	private static final Logger log = LoggerFactory.getLogger(AdminRefreshCleanup.class);

	private final AdminAuthService authService;
	private final Clock clock;

	AdminRefreshCleanup(AdminAuthService authService, Clock clock) {
		this.authService = authService;
		this.clock = clock;
	}

	@Scheduled(cron = "0 30 3 * * *", zone = "Asia/Ho_Chi_Minh")
	void purge() {
		int deleted = authService.purgeStaleRefreshTokens(clock.instant());
		log.info("Đã dọn {} refresh token quản trị hết hạn hoặc đã thu hồi lâu", deleted);
	}

}
