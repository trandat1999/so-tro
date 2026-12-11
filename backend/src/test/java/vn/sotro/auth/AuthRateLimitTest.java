package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import vn.sotro.support.FixedClockConfig;
import vn.sotro.support.IntegrationTest;

/**
 * Hạ giới hạn để kiểm tra nhanh (context riêng, không kế thừa cấu hình nới rộng của lớp cha):
 * đăng nhập 3, đăng ký 2, làm mới token 2 lần mỗi cửa sổ, dùng đồng hồ cố định tránh ranh giới phút.
 */
@Import(FixedClockConfig.class)
@TestPropertySource(inheritProperties = false, properties = {
		"app.rate-limit.login=3",
		"app.rate-limit.register=2",
		"app.rate-limit.refresh=2",
		"app.rate-limit.forgot-password=3",
		"app.password-reset.expose-code=true"})
class AuthRateLimitTest extends IntegrationTest {

	private ResultActions postFrom(String ip, String url, Object body) throws Exception {
		return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)).with(request -> {
					request.setRemoteAddr(ip);
					return request;
				}));
	}

	@Test
	void loginIsLimitedPerIpEvenForWrongPasswords() throws Exception {
		String phone = randomPhone();
		postFrom("10.10.0.1", "/api/v1/auth/register",
				body("name", "Chủ trọ", "phone", phone, "password", PASSWORD, "acceptPrivacy", true))
				.andExpect(status().isCreated());

		for (int i = 0; i < 3; i++) {
			postFrom("10.10.0.1", "/api/v1/auth/login", body("phone", phone, "password", "sai-mat-khau"))
					.andExpect(status().isUnauthorized());
		}
		// Lần thứ 4 bị chặn, kể cả khi nhập đúng mật khẩu.
		MockHttpServletResponse blocked = postFrom("10.10.0.1", "/api/v1/auth/login",
				body("phone", phone, "password", PASSWORD))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"))
				.andReturn().getResponse();

		assertThat(blocked.getHeader("Retry-After")).isNotBlank();
		// IP khác không bị ảnh hưởng.
		postFrom("10.10.0.2", "/api/v1/auth/login", body("phone", phone, "password", PASSWORD))
				.andExpect(status().isOk());
	}

	@Test
	void registerIsLimitedPerIpAndBlockedRequestCreatesNoAccount() throws Exception {
		for (int i = 0; i < 2; i++) {
			postFrom("10.20.0.1", "/api/v1/auth/register",
					body("name", "Chủ trọ", "phone", randomPhone(), "password", PASSWORD, "acceptPrivacy", true))
					.andExpect(status().isCreated());
		}
		String blockedPhone = randomPhone();

		postFrom("10.20.0.1", "/api/v1/auth/register",
				body("name", "Chủ trọ", "phone", blockedPhone, "password", PASSWORD, "acceptPrivacy", true))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"));

		postFrom("10.20.0.2", "/api/v1/auth/login", body("phone", blockedPhone, "password", PASSWORD))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void refreshIsLimitedPerIp() throws Exception {
		for (int i = 0; i < 2; i++) {
			postFrom("10.30.0.1", "/api/v1/auth/refresh", body("refreshToken", "token-khong-ton-tai"))
					.andExpect(status().isUnauthorized());
		}

		postFrom("10.30.0.1", "/api/v1/auth/refresh", body("refreshToken", "token-khong-ton-tai"))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"));
	}

	@Test
	void limitsOfDifferentEndpointsAreIndependent() throws Exception {
		for (int i = 0; i < 2; i++) {
			postFrom("10.40.0.1", "/api/v1/auth/refresh", body("refreshToken", "x"));
		}
		postFrom("10.40.0.1", "/api/v1/auth/refresh", body("refreshToken", "x")).andExpect(status().isTooManyRequests());

		// Đăng nhập từ cùng IP vẫn chưa bị chặn.
		postFrom("10.40.0.1", "/api/v1/auth/login", body("phone", "0900000000", "password", "x"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void forgotPasswordIsLimitedPerIp() throws Exception {
		for (int i = 0; i < 3; i++) {
			postFrom("10.60.0.1", "/api/v1/auth/forgot-password", body("phone", "0912345678"))
					.andExpect(status().isOk());
		}
		postFrom("10.60.0.1", "/api/v1/auth/forgot-password", body("phone", "0912345678"))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"));
	}

	@Test
	void logoutIsNotRateLimitedLikeLogin() throws Exception {
		for (int i = 0; i < 6; i++) {
			postFrom("10.50.0.1", "/api/v1/auth/logout", body("refreshToken", "x")).andExpect(status().isNoContent());
		}
	}

}
