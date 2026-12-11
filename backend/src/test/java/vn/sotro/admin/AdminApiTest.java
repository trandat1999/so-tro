package vn.sotro.admin;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class AdminApiTest extends vn.sotro.support.IntegrationTest {

	private static final String ADMIN_PHONE = "0900000001";
	private static final String ADMIN_PASSWORD = "admin-mat-khau-123";

	@Test
	void ownerTokenCannotOpenAdminAndAdminTokenCannotOpenOwnerApi() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		mvc.perform(get("/api/v1/admin/summary").header("Authorization", "Bearer " + owner.accessToken()))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/v1/admin/summary")).andExpect(status().isUnauthorized());

		String adminToken = adminToken();
		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/v1/properties").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void summaryAndOwnerListIncludeALandlordWithoutTenantSecrets() throws Exception {
		TestOwner owner = registerOwner("Chủ nhà A");
		postAs(owner, "/api/v1/properties", body("name", "Dãy A", "address", "Tiên Sơn",
				"bankName", "Vietcombank", "bankAccount", "0123456789", "bankAccountName", "CHU NHA"))
				.andExpect(status().isCreated());
		long roomId = createRoom(owner, read(getAs(owner, "/api/v1/properties")).get("content").get(0).get("id").asLong(),
				"P1", 1);
		long tenantId = read(postAs(owner, "/api/v1/tenants", body("fullName", "Nguyễn Văn An", "phone", randomPhone(),
				"idNumber", "001234567890", "idNumberBasisConfirmed", true)).andExpect(status().isCreated()))
				.get("id").asLong();
		postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", "2026-12-01", "rentPrice", 2_000_000,
				"deposit", 0, "billingDay", 5, "tenantIds", List.of(tenantId), "representativeTenantId", tenantId))
				.andExpect(status().isCreated());
		long propertyId = read(getAs(owner, "/api/v1/properties")).get("content").get(0).get("id").asLong();
		postAs(owner, "/api/v1/invoices/generate",
				body("propertyId", propertyId, "period", "2026-12", "allowMissingMeters", true))
				.andExpect(status().isOk());

		String token = adminToken();
		mvc.perform(get("/api/v1/admin/summary").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.period").value("2026-12"))
				.andExpect(jsonPath("$.months.length()").value(6))
				.andExpect(jsonPath("$.ownerCount").isNumber());

		String list = mvc.perform(get("/api/v1/admin/owners").param("q", owner.phone())
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].phone").value(owner.phone()))
				.andExpect(jsonPath("$.content[0].billedTotal").value(2_000_000))
				.andReturn().getResponse().getContentAsString();
		org.assertj.core.api.Assertions.assertThat(list).doesNotContain("001234567890").doesNotContain("0123456789");

		mvc.perform(get("/api/v1/admin/owners/{id}", owner.id()).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.owner.name").value("Chủ nhà A"))
				.andExpect(jsonPath("$.properties[0].bankAccountMasked").value("****6789"))
				.andExpect(jsonPath("$.properties[0].occupiedRoomCount").value(1));
	}

	@Test
	void adminResetsPasswordAndCanDisableLogin() throws Exception {
		TestOwner owner = registerOwner("Chủ cần hỗ trợ");
		String token = adminToken();

		mvc.perform(post("/api/v1/admin/owners/{id}/password", owner.id())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body("newPassword", "mat-khau-moi-123"))))
				.andExpect(status().isNoContent());

		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", PASSWORD))
				.andExpect(status().isUnauthorized());
		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", "mat-khau-moi-123"))
				.andExpect(status().isOk());

		mvc.perform(post("/api/v1/admin/owners/{id}/disable", owner.id())
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.owner.disabledAt").isNotEmpty());

		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", "mat-khau-moi-123"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

		JsonNode rejected = read(postJson("/api/v1/auth/login",
				body("phone", owner.phone(), "password", "mat-khau-moi-123")));
		String fresh = rejected.get("accessToken") == null ? "" : rejected.get("accessToken").asText("");
		// Login is rejected, so there is no new token. Use the token from before disable.
		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + owner.accessToken()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
		org.assertj.core.api.Assertions.assertThat(fresh).isEmpty();

		mvc.perform(post("/api/v1/admin/owners/{id}/enable", owner.id())
				.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.owner.disabledAt").value(nullValue()));
		postJson("/api/v1/auth/login", body("phone", owner.phone(), "password", "mat-khau-moi-123"))
				.andExpect(status().isOk());
	}

	private String adminToken() throws Exception {
		JsonNode tokens = read(postJson("/api/v1/admin/login",
				body("phone", ADMIN_PHONE, "password", ADMIN_PASSWORD)).andExpect(status().isOk()));
		return tokens.get("accessToken").asString();
	}

}
