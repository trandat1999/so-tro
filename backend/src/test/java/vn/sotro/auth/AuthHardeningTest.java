package vn.sotro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class AuthHardeningTest extends IntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	AuthService authService;

	@Autowired
	RefreshTokenRepository refreshTokens;

	@Autowired
	RefreshTokenCleanup cleanup;

	private ResultActions refresh(String refreshToken) throws Exception {
		return postJson("/api/v1/auth/refresh", body("refreshToken", refreshToken));
	}

	private ResultActions logout(String refreshToken) throws Exception {
		return postJson("/api/v1/auth/logout", body("refreshToken", refreshToken));
	}

	private int activeTokens(long ownerId) {
		return jdbc.queryForObject("select count(*) from refresh_token where owner_id = ? and revoked_at is null",
				Integer.class, ownerId);
	}

	// ---- Đăng xuất ----

	@Test
	void logoutRevokesTheRefreshTokenWithoutAnAccessToken() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		logout(owner.refreshToken()).andExpect(status().isNoContent());

		assertThat(activeTokens(owner.id())).isZero();
		refresh(owner.refreshToken()).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutIsIdempotentAndDoesNotRevealWhetherTheTokenExists() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		String known = logout(owner.refreshToken()).andExpect(status().isNoContent()).andReturn().getResponse()
				.getContentAsString();
		String again = logout(owner.refreshToken()).andExpect(status().isNoContent()).andReturn().getResponse()
				.getContentAsString();
		String unknown = logout("token-khong-ton-tai").andExpect(status().isNoContent()).andReturn().getResponse()
				.getContentAsString();

		assertThat(known).isEqualTo(again).isEqualTo(unknown).isEmpty();
	}

	@Test
	void logoutOnlyEndsThatSession() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		JsonNode secondSession = read(postJson("/api/v1/auth/login", body("phone", owner.phone(),
				"password", PASSWORD)).andExpect(status().isOk()));

		logout(owner.refreshToken()).andExpect(status().isNoContent());

		refresh(secondSession.get("refreshToken").asString()).andExpect(status().isOk());
	}

	@Test
	void logoutRequiresARefreshTokenInTheBody() throws Exception {
		mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void logoutDoesNotLetAnotherOwnerRevokeWithoutTheToken() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");

		// Có access token của B cũng không thu hồi được phiên của A nếu không có refresh token của A.
		mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + b.accessToken())
				.contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"khong-phai-cua-a\"}"))
				.andExpect(status().isNoContent());

		assertThat(activeTokens(a.id())).isEqualTo(1);
	}

	// ---- Phát hiện dùng lại refresh token ----

	@Test
	void reusingARotatedTokenRevokesEverySessionOfThatOwner() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String firstToken = owner.refreshToken();
		String secondToken = read(refresh(firstToken).andExpect(status().isOk())).get("refreshToken").asString();
		// Một thiết bị khác của cùng chủ trọ.
		String otherDevice = read(postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", PASSWORD))
				.andExpect(status().isOk())).get("refreshToken").asString();
		assertThat(activeTokens(owner.id())).isEqualTo(2);

		refresh(firstToken)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"))
				.andExpect(jsonPath("$.message").isNotEmpty());

		assertThat(activeTokens(owner.id())).isZero();
		// Token hợp lệ trước đó (cả thiết bị hiện tại lẫn thiết bị khác) đều không còn dùng được.
		refresh(secondToken).andExpect(status().isUnauthorized());
		refresh(otherDevice).andExpect(status().isUnauthorized());
		// Đăng nhập lại bằng mật khẩu vẫn được.
		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", PASSWORD))
				.andExpect(status().isOk());
	}

	@Test
	void reuseDetectionDoesNotAffectOtherOwners() throws Exception {
		TestOwner thief = registerOwner("Chủ A");
		TestOwner bystander = registerOwner("Chủ B");
		refresh(thief.refreshToken()).andExpect(status().isOk());

		refresh(thief.refreshToken()).andExpect(status().isUnauthorized());

		assertThat(activeTokens(bystander.id())).isEqualTo(1);
		refresh(bystander.refreshToken()).andExpect(status().isOk());
	}

	@Test
	void unknownTokenIsStillJustInvalidAndRevokesNothing() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		refresh("token-khong-ton-tai")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));

		assertThat(activeTokens(owner.id())).isEqualTo(1);
	}

	@Test
	void expiredTokenIsInvalidNotReused() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		jdbc.update("update refresh_token set expires_at = now() - interval '1 day' where owner_id = ?", owner.id());

		refresh(owner.refreshToken())
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
	}

	// ---- Dọn refresh token ----

	private String savedToken(long ownerId, Instant expiresAt, Instant revokedAt) {
		String hash = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
		RefreshToken token = new RefreshToken(ownerId, hash, expiresAt);
		if (revokedAt != null) {
			token.revoke(revokedAt);
		}
		refreshTokens.save(token);
		return hash;
	}

	@Test
	void purgeDeletesExpiredAndLongRevokedTokensOnly() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		Instant now = Instant.now();
		Instant future = now.plus(Duration.ofDays(10));
		String expired = savedToken(owner.id(), now.minus(Duration.ofDays(1)), null);
		String expiredAndRevoked = savedToken(owner.id(), now.minus(Duration.ofDays(5)), now.minus(Duration.ofDays(6)));
		String revokedLongAgo = savedToken(owner.id(), future, now.minus(Duration.ofDays(31)));
		String revokedRecently = savedToken(owner.id(), future, now.minus(Duration.ofDays(29)));
		String active = savedToken(owner.id(), future, null);

		int deleted = authService.purgeStaleRefreshTokens(now);

		assertThat(deleted).isGreaterThanOrEqualTo(3);
		assertThat(refreshTokens.findByTokenHash(expired)).isEmpty();
		assertThat(refreshTokens.findByTokenHash(expiredAndRevoked)).isEmpty();
		assertThat(refreshTokens.findByTokenHash(revokedLongAgo)).isEmpty();
		// Mới thu hồi: giữ lại để còn phát hiện việc dùng lại.
		assertThat(refreshTokens.findByTokenHash(revokedRecently)).isPresent();
		assertThat(refreshTokens.findByTokenHash(active)).isPresent();
		// Token đăng nhập của chính chủ (còn hạn) không bị xóa.
		assertThat(activeTokens(owner.id())).isGreaterThanOrEqualTo(2);
		refresh(owner.refreshToken()).andExpect(status().isOk());
	}

	@Test
	void scheduledJobBodyUsesTheSamePurge() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		String expired = savedToken(owner.id(), Instant.now().minus(Duration.ofDays(2)), null);

		cleanup.purge();

		assertThat(refreshTokens.findByTokenHash(expired)).isEmpty();
	}

	@Test
	void meEndpointStillRequiresAuthentication() throws Exception {
		mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
	}

}
