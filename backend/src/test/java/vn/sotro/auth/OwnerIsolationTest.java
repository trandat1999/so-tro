package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.sotro.TestcontainersConfiguration;

/**
 * Kiểm chứng cô lập dữ liệu giữa các chủ trọ: owner_id chỉ lấy từ JWT đã xác thực,
 * không bao giờ lấy từ tham số hay body của request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OwnerIsolationTest {

	private static final String PASSWORD = "matkhau-manh-123";

	@Autowired
	MockMvc mvc;

	@Autowired
	ObjectMapper json;

	@Value("${app.jwt.secret}")
	String jwtSecret;

	@Test
	void eachOwnerSeesOnlyTheirOwnProfile() throws Exception {
		RegisteredOwner a = registerOwner("Chủ A");
		RegisteredOwner b = registerOwner("Chủ B");

		assertProfile(a.accessToken(), a.id(), "Chủ A", a.phone());
		assertProfile(b.accessToken(), b.id(), "Chủ B", b.phone());
	}

	@Test
	void ownerIdInQueryOrBodyIsIgnored() throws Exception {
		RegisteredOwner a = registerOwner("Chủ A");
		RegisteredOwner b = registerOwner("Chủ B");

		// Chủ A cố xem dữ liệu chủ B bằng cách gửi owner_id khác trong query và body.
		mvc.perform(get("/api/v1/auth/me")
						.param("ownerId", String.valueOf(b.id()))
						.param("owner_id", String.valueOf(b.id()))
						.header("Authorization", "Bearer " + a.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.writeValueAsString(Map.of("ownerId", b.id()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(a.id()))
				.andExpect(jsonPath("$.name").value("Chủ A"));
	}

	@Test
	void refreshedTokenStaysBoundToTheSameOwner() throws Exception {
		RegisteredOwner a = registerOwner("Chủ A");
		RegisteredOwner b = registerOwner("Chủ B");

		String refreshResponse = mvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.writeValueAsString(Map.of("refreshToken", a.refreshToken()))))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String refreshedAccess = json.readTree(refreshResponse).get("accessToken").asString();

		assertProfile(refreshedAccess, a.id(), "Chủ A", a.phone());
		assertThat(refreshedAccess).isNotEqualTo(b.accessToken());
	}

	@Test
	void tokenSignedWithAnotherKeyIsRejected() throws Exception {
		RegisteredOwner a = registerOwner("Chủ A");
		String forged = signToken("another-secret-that-is-long-enough-32b", a.id(), Instant.now().plusSeconds(600));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + forged))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void expiredTokenIsRejected() throws Exception {
		RegisteredOwner a = registerOwner("Chủ A");
		String expired = signToken(jwtSecret, a.id(), Instant.now().minusSeconds(3600));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + expired))
				.andExpect(status().isUnauthorized());
	}

	private void assertProfile(String accessToken, long expectedId, String expectedName, String expectedPhone)
			throws Exception {
		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(expectedId))
				.andExpect(jsonPath("$.name").value(expectedName))
				.andExpect(jsonPath("$.phone").value(expectedPhone));
	}

	private RegisteredOwner registerOwner(String name) throws Exception {
		String phone = AuthIntegrationTest.randomPhone();
		String registerResponse = mvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.writeValueAsString(Map.of("name", name, "phone", phone, "password", PASSWORD))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		JsonNode tokens = json.readTree(registerResponse);
		String accessToken = tokens.get("accessToken").asString();

		// Lấy id từ hồ sơ hiện tại để kiểm tra đúng chủ trọ, không đoán trước.
		String meResponse = mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		long id = json.readTree(meResponse).get("id").asLong();
		return new RegisteredOwner(id, phone, accessToken, tokens.get("refreshToken").asString());
	}

	private String signToken(String secret, long ownerId, Instant expiresAt) {
		NimbusJwtEncoder encoder = new NimbusJwtEncoder(
				new ImmutableSecret<>(secret.getBytes(StandardCharsets.UTF_8)));
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(JwtTokenService.ISSUER)
				.subject(String.valueOf(ownerId))
				.issuedAt(expiresAt.minusSeconds(900))
				.expiresAt(expiresAt)
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	private record RegisteredOwner(long id, String phone, String accessToken, String refreshToken) {
	}

}
