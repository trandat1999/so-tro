package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.sotro.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

	private static final String PASSWORD = "matkhau-manh-123";

	@Autowired
	MockMvc mvc;

	@Autowired
	ObjectMapper json;

	@Test
	void registerCreatesOwnerAndReturnsTokens() throws Exception {
		String phone = randomPhone();

		MvcResult result = register("Nguyễn Văn A", phone, PASSWORD)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(900))
				.andReturn();

		assertThat(result.getResponse().getContentAsString()).doesNotContain(PASSWORD);
	}

	@Test
	void registerRejectsDuplicatePhoneEvenWhenFormattedDifferently() throws Exception {
		String phone = randomPhone();
		register("Chủ trọ 1", phone, PASSWORD).andExpect(status().isCreated());

		String internationalFormat = "+84" + phone.substring(1);
		register("Chủ trọ 2", internationalFormat, PASSWORD)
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
		mvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.writeValueAsString(Map.of("name", "", "phone", "", "password", "ngan")))
				)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')].message")
						.value(org.hamcrest.Matchers.hasItem("Mật khẩu phải từ 8 đến 72 ký tự")));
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

		String wrongPassword = login(phone, "sai-mat-khau-999")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
				.andReturn().getResponse().getContentAsString();

		String unknownPhone = login(randomPhone(), PASSWORD)
				.andExpect(status().isUnauthorized())
				.andReturn().getResponse().getContentAsString();

		// Không tiết lộ số điện thoại có tồn tại hay không.
		assertThat(json.readTree(wrongPassword).get("message").asString())
				.isEqualTo(json.readTree(unknownPhone).get("message").asString());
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
		String phone = randomPhone();
		String accessToken = accessTokenOf(register("Chủ trọ Lan", phone, PASSWORD));

		MvcResult result = mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Chủ trọ Lan"))
				.andExpect(jsonPath("$.phone").value(phone))
				.andReturn();

		JsonNode body = json.readTree(result.getResponse().getContentAsString());
		assertThat(body.has("passwordHash")).isFalse();
		assertThat(body.has("password")).isFalse();
	}

	@Test
	void refreshRotatesTokenAndRejectsTheOldOne() throws Exception {
		String phone = randomPhone();
		JsonNode tokens = json.readTree(register("Chủ trọ", phone, PASSWORD).andReturn().getResponse().getContentAsString());
		String oldRefresh = tokens.get("refreshToken").asString();

		MvcResult refreshed = refresh(oldRefresh)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andReturn();
		JsonNode newTokens = json.readTree(refreshed.getResponse().getContentAsString());
		assertThat(newTokens.get("refreshToken").asString()).isNotEqualTo(oldRefresh);

		refresh(oldRefresh)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
	}

	@Test
	void refreshRejectsUnknownToken() throws Exception {
		refresh("token-khong-ton-tai")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
	}

	private org.springframework.test.web.servlet.ResultActions register(String name, String phone, String password)
			throws Exception {
		return mvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(Map.of("name", name, "phone", phone, "password", password))));
	}

	private org.springframework.test.web.servlet.ResultActions login(String phone, String password) throws Exception {
		return mvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(Map.of("phone", phone, "password", password))));
	}

	private org.springframework.test.web.servlet.ResultActions refresh(String refreshToken) throws Exception {
		return mvc.perform(post("/api/v1/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(Map.of("refreshToken", refreshToken))));
	}

	private String accessTokenOf(org.springframework.test.web.servlet.ResultActions registerResult) throws Exception {
		return json.readTree(registerResult.andReturn().getResponse().getContentAsString())
				.get("accessToken").asString();
	}

	/** Số di động Việt Nam ngẫu nhiên, đủ 10 số, tránh trùng giữa các test dùng chung một database. */
	static String randomPhone() {
		long suffix = ThreadLocalRandom.current().nextLong(10_000_000L, 99_999_999L);
		return "09" + suffix;
	}

}
