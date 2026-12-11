package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class PasswordResetIntegrationTest extends IntegrationTest {

	private static final String NEW_PASSWORD = "matkhau-moi-456";

	@Autowired
	private PasswordResetCodeRepository resetCodes;

	@Test
	void changePasswordReplacesSessionAndKeepsOtherOwnersUntouched() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ A");
		TestOwner other = registerOwner("Chủ trọ B");
		String oldRefresh = owner.refreshToken();

		JsonNode tokens = read(postAs(owner, "/api/v1/auth/change-password",
				body("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty()));
		assertThat(tokens.get("refreshToken").asString()).isNotEqualTo(oldRefresh);
		assertThat(tokens.toString()).doesNotContain(NEW_PASSWORD);

		login(owner.phone(), NEW_PASSWORD).andExpect(status().isOk());
		login(owner.phone(), PASSWORD).andExpect(status().isUnauthorized());
		login(other.phone(), PASSWORD).andExpect(status().isOk());

		// Token cũ bị xóa, không bị coi là dùng lại (nếu không sẽ thu hồi luôn phiên vừa cấp).
		postJson("/api/v1/auth/refresh", body("refreshToken", oldRefresh))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		postJson("/api/v1/auth/refresh", body("refreshToken", tokens.get("refreshToken").asString()))
				.andExpect(status().isOk());
	}

	@Test
	void changePasswordRejectsWrongCurrentPasswordWithoutChangingIt() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, "/api/v1/auth/change-password",
				body("currentPassword", "sai-mat-khau", "newPassword", NEW_PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("currentPassword"));

		login(owner.phone(), PASSWORD).andExpect(status().isOk());
	}

	@Test
	void changePasswordRejectsSamePasswordAndTooShortPassword() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, "/api/v1/auth/change-password",
				body("currentPassword", PASSWORD, "newPassword", PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));

		postAs(owner, "/api/v1/auth/change-password",
				body("currentPassword", PASSWORD, "newPassword", "ngan"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void changePasswordRequiresLogin() throws Exception {
		postJson("/api/v1/auth/change-password", body("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void forgotPasswordDoesNotRevealWhetherThePhoneExists() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		JsonNode known = read(forgot(owner.phone()).andExpect(status().isOk()));
		JsonNode unknown = read(forgot(randomPhone()).andExpect(status().isOk()));

		assertThat(known.get("message").asString()).isEqualTo(unknown.get("message").asString());
		assertThat(devCode(known)).hasSize(6);
		assertThat(devCode(unknown)).isNull();
		assertThat(known.toString()).doesNotContain(PASSWORD);
	}

	@Test
	void resetPasswordWithCodeLogsInAndInvalidatesOldSession() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String code = devCode(read(forgot("+84" + owner.phone().substring(1)).andExpect(status().isOk())));

		JsonNode tokens = read(reset(owner.phone(), code, NEW_PASSWORD)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty()));
		assertThat(tokens.toString()).doesNotContain(NEW_PASSWORD);

		login(owner.phone(), NEW_PASSWORD).andExpect(status().isOk());
		login(owner.phone(), PASSWORD).andExpect(status().isUnauthorized());
		postJson("/api/v1/auth/refresh", body("refreshToken", owner.refreshToken()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
		// Dùng lại mã vừa dùng thì không được.
		reset(owner.phone(), code, "matkhau-khac-789")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_RESET_CODE"));
	}

	@Test
	void wrongCodeDoesNotChangePasswordUntilAttemptsRunOut() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String code = devCode(read(forgot(owner.phone()).andExpect(status().isOk())));
		String wrong = "000000".equals(code) ? "111111" : "000000";

		reset(owner.phone(), wrong, NEW_PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_RESET_CODE"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("code"));
		login(owner.phone(), PASSWORD).andExpect(status().isOk());

		// Còn một lượt: mã đúng vẫn dùng được.
		reset(owner.phone(), code, NEW_PASSWORD).andExpect(status().isOk());
		login(owner.phone(), NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void tooManyWrongCodesBurnsTheCode() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String code = devCode(read(forgot(owner.phone()).andExpect(status().isOk())));
		String wrong = "000000".equals(code) ? "111111" : "000000";

		reset(owner.phone(), wrong, NEW_PASSWORD).andExpect(status().isBadRequest());
		reset(owner.phone(), wrong, NEW_PASSWORD).andExpect(status().isBadRequest());
		reset(owner.phone(), code, NEW_PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_RESET_CODE"));

		login(owner.phone(), PASSWORD).andExpect(status().isOk());
	}

	@Test
	void expiredCodeIsRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String code = devCode(read(forgot(owner.phone()).andExpect(status().isOk())));
		PasswordResetCode stored = resetCodes.findByOwnerId(owner.id()).orElseThrow();
		stored.expire(Instant.EPOCH);
		resetCodes.saveAndFlush(stored);

		reset(owner.phone(), code, NEW_PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_RESET_CODE"));
		login(owner.phone(), PASSWORD).andExpect(status().isOk());
	}

	@Test
	void unknownPhoneAndMalformedCodeLookLikeAWrongCode() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String code = devCode(read(forgot(owner.phone()).andExpect(status().isOk())));
		String wrong = "000000".equals(code) ? "111111" : "000000";

		JsonNode unknown = read(reset(randomPhone(), "123456", NEW_PASSWORD).andExpect(status().isBadRequest()));
		JsonNode wrongNode = read(reset(owner.phone(), wrong, NEW_PASSWORD).andExpect(status().isBadRequest()));
		assertThat(unknown.get("message").asString()).isEqualTo(wrongNode.get("message").asString());

		postJson("/api/v1/auth/reset-password",
				body("phone", owner.phone(), "code", "12", "newPassword", NEW_PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	private ResultActions forgot(String phone) throws Exception {
		return postJson("/api/v1/auth/forgot-password", body("phone", phone));
	}

	private ResultActions reset(String phone, String code, String newPassword) throws Exception {
		return postJson("/api/v1/auth/reset-password",
				body("phone", phone, "code", code, "newPassword", newPassword));
	}

	private ResultActions login(String phone, String password) throws Exception {
		return postJson("/api/v1/auth/login", body("phone", phone, "password", password));
	}

	private static String devCode(JsonNode node) {
		JsonNode code = node.get("devCode");
		if (code == null || code.isNull()) {
			return null;
		}
		return code.asString();
	}

}
