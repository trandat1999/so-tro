package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import vn.sotro.support.IntegrationTest;

/** Khi bật {@code springdoc.swagger-ui.enabled} (env SWAGGER_UI_ENABLED) thì Swagger UI mở ra không cần đăng nhập. */
@TestPropertySource(properties = "springdoc.swagger-ui.enabled=true")
class SwaggerUiEnabledTest extends IntegrationTest {

	@Test
	void swaggerUiIsReachableWhenEnabled() throws Exception {
		int status = mvc.perform(get("/swagger-ui/index.html")).andReturn().getResponse().getStatus();
		int shortcut = mvc.perform(get("/swagger-ui.html")).andReturn().getResponse().getStatus();

		assertThat(status).isEqualTo(200);
		// /swagger-ui.html chuyển hướng sang trang chính của UI.
		assertThat(shortcut).isIn(200, 302);
	}

	@Test
	void actuatorOtherThanHealthStaysDeniedEvenWhenSwaggerIsEnabled() throws Exception {
		int status = mvc.perform(get("/actuator/env")).andReturn().getResponse().getStatus();

		assertThat(status).isIn(401, 403);
	}

}
