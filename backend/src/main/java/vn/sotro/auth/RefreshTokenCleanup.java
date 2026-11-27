package vn.sotro.auth;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Mỗi ngày lúc 03:30 (giờ Việt Nam) xóa refresh token đã hết hạn hoặc đã thu hồi quá 30 ngày. */
@Component
class RefreshTokenCleanup {

	private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanup.class);

	private final AuthService authService;
	private final Clock clock;

	RefreshTokenCleanup(AuthService authService, Clock clock) {
		this.authService = authService;
		this.clock = clock;
	}

	@Scheduled(cron = "0 30 3 * * *", zone = "Asia/Ho_Chi_Minh")
	void purge() {
		int deleted = authService.purgeStaleRefreshTokens(clock.instant());
		log.info("Đã dọn {} refresh token hết hạn hoặc đã thu hồi lâu", deleted);
	}

}
