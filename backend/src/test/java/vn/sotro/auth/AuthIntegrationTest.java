package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class AuthIntegrationTest extends IntegrationTest {

	@Autowired
	OwnerRepository owners;

	@Test
	void registerCreatesOwnerAndReturnsTokens() throws Exception {
		String responseBody = register("Nguyễn Văn A", randomPhone(), PASSWORD)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(900))
				.andReturn().getResponse().getContentAsString();

		assertThat(responseBody).doesNotContain(PASSWORD);
	}

	@Test
	void registerStoresPrivacyConsentAndRejectsWhenMissing() throws Exception {
		String phone = randomPhone();
		postJson("/api/v1/auth/register", body("name", "Chủ trọ", "phone", phone, "password", PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
		postJson("/api/v1/auth/register",
				body("name", "Chủ trọ", "phone", phone, "password", PASSWORD, "acceptPrivacy", false))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("acceptPrivacy")));

		register("Chủ trọ", phone, PASSWORD).andExpect(status().isCreated());

		Owner saved = owners.findByPhone(phone).orElseThrow();
		assertThat(saved.getPrivacyAcceptedAt()).isNotNull();
		assertThat(saved.getPrivacyPolicyVersion()).isEqualTo(PrivacyPolicy.VERSION);
	}

	@Test
	void registerRejectsDuplicatePhoneEvenWhenFormattedDifferently() throws Exception {
		String phone = randomPhone();
		register("Chủ trọ 1", phone, PASSWORD).andExpect(status().isCreated());

		register("Chủ trọ 2", "+84" + phone.substring(1), PASSWORD)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PHONE_ALREADY_REGISTERED"));
	}

	@Test
	void registerRejectsInvalidPhone() throws Exception {
		register("Chủ trọ", "12345", PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PHONE"));
	}

	@Test
	void registerReturnsFieldErrorsForInvalidInput() throws Exception {
		register("", "", "ngan")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')].message")
						.value(hasItem("Mật khẩu phải từ 8 đến 72 ký tự")));
	}

	@Test
	void loginSucceedsWithCorrectCredentials() throws Exception {
		String phone = randomPhone();
		register("Chủ trọ", phone, PASSWORD).andExpect(status().isCreated());

		login(phone, PASSWORD)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty());
	}

	@Test
	void loginFailsWithWrongPasswordAndUnknownPhoneWithSameMessage() throws Exception {
		String phone = randomPhone();
		register("Chủ trọ", phone, PASSWORD).andExpect(status().isCreated());

		JsonNode wrongPassword = read(login(phone, "sai-mat-khau-999")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS")));
		JsonNode unknownPhone = read(login(randomPhone(), PASSWORD).andExpect(status().isUnauthorized()));

		// Không tiết lộ số điện thoại có tồn tại hay không.
		assertThat(wrongPassword.get("message").asString()).isEqualTo(unknownPhone.get("message").asString());
	}

	@Test
	void meRequiresToken() throws Exception {
		mvc.perform(get("/api/v1/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void meRejectsMalformedToken() throws Exception {
		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer khong-phai-jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void meReturnsOwnProfileWithoutSensitiveData() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ Lan");

		JsonNode me = read(getAs(owner, "/api/v1/auth/me")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Chủ trọ Lan"))
				.andExpect(jsonPath("$.phone").value(owner.phone())));

		assertThat(me.has("passwordHash")).isFalse();
		assertThat(me.has("password")).isFalse();
	}

	@Test
	void refreshRotatesTokenAndRejectsTheOldOne() throws Exception {
		String oldRefresh = registerOwner("Chủ trọ").refreshToken();

		JsonNode renewed = read(refresh(oldRefresh)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty()));
		assertThat(renewed.get("refreshToken").asString()).isNotEqualTo(oldRefresh);

		// Token đã xoay vòng mà gửi lại bị coi là bị đánh cắp (chi tiết ở AuthHardeningTest).
		refresh(oldRefresh)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));
	}

	@Test
	void refreshRejectsUnknownToken() throws Exception {
		refresh("token-khong-ton-tai")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
	}

	private ResultActions register(String name, String phone, String password) throws Exception {
		return postJson("/api/v1/auth/register",
				body("name", name, "phone", phone, "password", password, "acceptPrivacy", true));
	}

	private ResultActions login(String phone, String password) throws Exception {
		return postJson("/api/v1/auth/login", body("phone", phone, "password", password));
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return postJson("/api/v1/auth/refresh", body("refreshToken", refreshToken));
	}

}
