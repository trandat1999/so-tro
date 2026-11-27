package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import vn.sotro.support.FixedClockConfig;
import vn.sotro.support.IntegrationTest;

/**
 * Giới hạn hạ xuống 3 yêu cầu mỗi cửa sổ (context riêng, không kế thừa cấu hình nới rộng của lớp cha)
 * và dùng đồng hồ cố định để không bao giờ bị ngắt giữa chừng ở ranh giới phút.
 */
@Import(FixedClockConfig.class)
@TestPropertySource(inheritProperties = false, properties = "app.rate-limit.public-invoice=3")
class PublicInvoiceRateLimitTest extends IntegrationTest {

	private ResultActions publicGetFrom(String ip, String token) throws Exception {
		return mvc.perform(get("/api/v1/public/invoices/{token}", token).with(request -> {
			request.setRemoteAddr(ip);
			return request;
		}));
	}

	@Test
	void blocksTheFourthRequestFromTheSameIpWithTooManyRequests() throws Exception {
		for (int i = 0; i < 3; i++) {
			publicGetFrom("10.1.0.1", "khong-ton-tai").andExpect(status().isNotFound());
		}

		var response = publicGetFrom("10.1.0.1", "khong-ton-tai")
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"))
				.andExpect(jsonPath("$.message").isNotEmpty())
				.andReturn().getResponse();
		assertThat(Long.parseLong(response.getHeader("Retry-After"))).isBetween(1L, 60L);
	}

	@Test
	void otherIpsAreNotAffected() throws Exception {
		for (int i = 0; i < 4; i++) {
			publicGetFrom("10.2.0.1", "x");
		}

		publicGetFrom("10.2.0.1", "x").andExpect(status().isTooManyRequests());
		publicGetFrom("10.2.0.2", "x").andExpect(status().isNotFound());
	}

	@Test
	void forwardedForHeaderFromClientIsNotTrustedByTheApplication() throws Exception {
		for (int i = 0; i < 3; i++) {
			publicGetFrom("10.3.0.1", "x");
		}

		// Đổi X-Forwarded-For không giúp né giới hạn (IP lấy từ kết nối, Tomcat chỉ tin proxy nội bộ).
		mvc.perform(get("/api/v1/public/invoices/{token}", "x").header("X-Forwarded-For", "8.8.8.8")
				.with(request -> {
					request.setRemoteAddr("10.3.0.1");
					return request;
				})).andExpect(status().isTooManyRequests());
	}

}
