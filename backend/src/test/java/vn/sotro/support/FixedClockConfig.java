package vn.sotro.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Đồng hồ cố định ở giây thứ 15 của phút hiện tại, dùng cho các integration test về rate limit
 * để loạt yêu cầu liên tiếp không bao giờ cắt ngang ranh giới phút (:59 -> :00) gây kết quả chập chờn.
 * Vẫn gần thời gian thực (lệch tối đa 45 giây) nên JWT phát hành trong test luôn hợp lệ.
 */
@TestConfiguration
public class FixedClockConfig {

	@Bean
	@Primary
	Clock fixedRateLimitClock() {
		Instant anchor = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(15);
		return Clock.fixed(anchor, ZoneOffset.UTC);
	}

}
