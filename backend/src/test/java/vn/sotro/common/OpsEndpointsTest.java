package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.sotro.support.IntegrationTest;

/** Health check và tài liệu API (mặc định, Swagger UI tắt). */
class OpsEndpointsTest extends IntegrationTest {

	@Test
	void healthIsUpWithoutAuthenticationAndShowsNoDetails() throws Exception {
		String body = mvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andReturn().getResponse().getContentAsString();

		// Không lộ chi tiết (database, ổ đĩa...) ra ngoài.
		assertThat(body).doesNotContain("components").doesNotContain("db").doesNotContain("diskSpace");
	}

	@Test
	void otherActuatorEndpointsAreDenied() throws Exception {
		for (String path : new String[] { "/actuator", "/actuator/env", "/actuator/beans", "/actuator/metrics",
				"/actuator/heapdump", "/actuator/mappings", "/actuator/info", "/actuator/loggers" }) {
			int status = mvc.perform(get(path)).andReturn().getResponse().getStatus();
			assertThat(status).as(path).isIn(401, 403);
		}
		// Có access token hợp lệ cũng không mở được.
		TestOwner owner = registerOwner("Chủ trọ");
		int withToken = getAs(owner, "/actuator/env").andReturn().getResponse().getStatus();
		assertThat(withToken).isIn(401, 403);
	}

	@Test
	void openApiDocsAreServedAsJsonWithoutSecrets() throws Exception {
		String body = mvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.info.title").value("Sổ Trọ API"))
				.andExpect(jsonPath("$.paths['/api/v1/invoices']").exists())
				.andExpect(jsonPath("$.paths['/api/v1/public/invoices/{token}']").exists())
				.andExpect(jsonPath("$.paths['/api/v1/dashboard/summary']").exists())
				.andExpect(jsonPath("$.paths['/api/v1/tenants/export']").exists())
				.andExpect(jsonPath("$.paths['/api/v1/auth/logout']").exists())
				.andReturn().getResponse().getContentAsString();

		assertThat(body).doesNotContain("dev-only-secret").doesNotContain("dev-only-crypto")
				.doesNotContain("sotro_dev_password");
	}

	@Test
	void swaggerUiIsNotServedByDefault() throws Exception {
		for (String path : new String[] { "/swagger-ui.html", "/swagger-ui/index.html" }) {
			int status = mvc.perform(get(path)).andReturn().getResponse().getStatus();
			assertThat(status).as(path).isIn(401, 403, 404);
		}
	}

}
