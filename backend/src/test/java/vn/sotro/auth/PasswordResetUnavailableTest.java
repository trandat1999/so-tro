package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

/** Bản server tắt expose-code: không cấp mã và không cho biết số điện thoại có tồn tại hay không. */
@TestPropertySource(properties = "app.password-reset.expose-code=false")
class PasswordResetUnavailableTest extends IntegrationTest {

	@Autowired
	private PasswordResetCodeRepository resetCodes;

	@Test
	void forgotPasswordRefusesEveryoneWithTheSameMessage() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		JsonNode known = read(postJson("/api/v1/auth/forgot-password", body("phone", owner.phone()))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("PASSWORD_RESET_UNAVAILABLE")));
		JsonNode unknown = read(postJson("/api/v1/auth/forgot-password", body("phone", randomPhone()))
				.andExpect(status().isServiceUnavailable()));

		assertThat(known.get("message").asString()).isEqualTo(unknown.get("message").asString());
		assertThat(known.toString()).doesNotContain("devCode");
		assertThat(resetCodes.findByOwnerId(owner.id())).isEmpty();

		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", PASSWORD))
				.andExpect(status().isOk());
	}

}
