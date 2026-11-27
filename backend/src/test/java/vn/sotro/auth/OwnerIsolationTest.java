package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import vn.sotro.support.IntegrationTest;

/**
 * Kiểm chứng cô lập dữ liệu giữa các chủ trọ: owner_id chỉ lấy từ JWT đã xác thực,
 * không bao giờ lấy từ tham số hay body của request.
 */
class OwnerIsolationTest extends IntegrationTest {

	@Value("${app.jwt.secret}")
	String jwtSecret;

	@Test
	void eachOwnerSeesOnlyTheirOwnProfile() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");

		assertProfile(a, "Chủ A");
		assertProfile(b, "Chủ B");
	}

	@Test
	void ownerIdInQueryOrBodyIsIgnored() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");

		// Chủ A cố xem dữ liệu chủ B bằng cách gửi owner_id khác trong query và body.
		mvc.perform(get("/api/v1/auth/me")
						.param("ownerId", String.valueOf(b.id()))
						.param("owner_id", String.valueOf(b.id()))
						.header("Authorization", "Bearer " + a.accessToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.writeValueAsString(body("ownerId", b.id()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(a.id()))
				.andExpect(jsonPath("$.name").value("Chủ A"));
	}

	@Test
	void refreshedTokenStaysBoundToTheSameOwner() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");

		String refreshedAccess = read(postJson("/api/v1/auth/refresh", body("refreshToken", a.refreshToken()))
				.andExpect(status().isOk())).get("accessToken").asString();

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + refreshedAccess))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(a.id()));
		assertThat(refreshedAccess).isNotEqualTo(b.accessToken());
	}

	@Test
	void tokenSignedWithAnotherKeyIsRejected() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		String forged = signToken("another-secret-that-is-long-enough-32b", a.id(), Instant.now().plusSeconds(600));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + forged))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void expiredTokenIsRejected() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		String expired = signToken(jwtSecret, a.id(), Instant.now().minusSeconds(3600));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + expired))
				.andExpect(status().isUnauthorized());
	}

	private void assertProfile(TestOwner owner, String expectedName) throws Exception {
		getAs(owner, "/api/v1/auth/me")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(owner.id()))
				.andExpect(jsonPath("$.name").value(expectedName))
				.andExpect(jsonPath("$.phone").value(owner.phone()));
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

}
