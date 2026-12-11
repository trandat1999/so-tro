package vn.sotro.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.sotro.TestcontainersConfiguration;

/**
 * Nền chung cho integration test: Spring Boot + MockMvc + Postgres thật (Testcontainers),
 * kèm các hàm hỗ trợ đăng ký chủ trọ và gọi API với token.
 * Mọi test dùng chung một database nên dữ liệu mỗi test luôn dùng số điện thoại ngẫu nhiên.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
// Mọi test gọi API từ cùng một địa chỉ IP (127.0.0.1) và đăng ký rất nhiều chủ trọ, nên nâng giới hạn tốc độ lên rất cao.
// Test riêng về rate limit hạ giới hạn xuống bằng @TestPropertySource của chính nó.
// Quên mật khẩu trong test được phép trả mã (expose-code) và khóa sau 2 lần nhập sai cho nhanh.
@TestPropertySource(properties = {
		"app.rate-limit.public-invoice=100000",
		"app.rate-limit.login=100000",
		"app.rate-limit.register=100000",
		"app.rate-limit.refresh=100000",
		"app.rate-limit.forgot-password=100000",
		"app.rate-limit.reset-password=100000",
		"app.rate-limit.admin-login=100000",
		"app.password-reset.expose-code=true",
		"app.password-reset.max-attempts=2",
		"app.admin.phone=0900000001",
		"app.admin.password=admin-mat-khau-123",
		"app.admin.name=Quản trị"})
public abstract class IntegrationTest {

	protected static final String PASSWORD = "matkhau-manh-123";

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected ObjectMapper json;

	/** Chủ trọ đã đăng ký, kèm token để gọi API. */
	public record TestOwner(long id, String name, String phone, String accessToken, String refreshToken) {
	}

	protected TestOwner registerOwner(String name) throws Exception {
		String phone = randomPhone();
		JsonNode tokens = read(postJson("/api/v1/auth/register",
				body("name", name, "phone", phone, "password", PASSWORD, "acceptPrivacy", true))
				.andExpect(status().isCreated()));
		String accessToken = tokens.get("accessToken").asString();
		JsonNode me = read(mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk()));
		return new TestOwner(me.get("id").asLong(), name, phone, accessToken, tokens.get("refreshToken").asString());
	}

	protected ResultActions postJson(String url, Object body) throws Exception {
		return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
	}

	protected ResultActions getAs(TestOwner owner, String url, Object... uriVars) throws Exception {
		return mvc.perform(authorize(get(url, uriVars), owner));
	}

	protected ResultActions postAs(TestOwner owner, String url, Object body, Object... uriVars) throws Exception {
		return mvc.perform(authorize(post(url, uriVars), owner)
				.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
	}

	protected ResultActions putAs(TestOwner owner, String url, Object body, Object... uriVars) throws Exception {
		return mvc.perform(authorize(put(url, uriVars), owner)
				.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
	}

	protected ResultActions deleteAs(TestOwner owner, String url, Object... uriVars) throws Exception {
		return mvc.perform(authorize(delete(url, uriVars), owner));
	}

	protected JsonNode read(ResultActions result) throws Exception {
		return json.readTree(result.andReturn().getResponse().getContentAsString());
	}

	/** Tạo cơ sở (kèm dịch vụ điện, nước mặc định) và trả về id. */
	protected long createProperty(TestOwner owner, String name) throws Exception {
		return read(postAs(owner, "/api/v1/properties", body("name", name)).andExpect(status().isCreated()))
				.get("id").asLong();
	}

	protected long createRoom(TestOwner owner, long propertyId, String code, int floor) throws Exception {
		return read(postAs(owner, "/api/v1/properties/{propertyId}/rooms",
				body("code", code, "floor", floor, "basePrice", 2_000_000), propertyId)
				.andExpect(status().isCreated())).get("id").asLong();
	}

	/** Dựng map JSON từ các cặp key, value (cho phép value null, khác với Map.of). */
	protected static Map<String, Object> body(Object... keyValues) {
		Map<String, Object> map = new LinkedHashMap<>();
		for (int i = 0; i < keyValues.length; i += 2) {
			map.put((String) keyValues[i], keyValues[i + 1]);
		}
		return map;
	}

	/** Số di động Việt Nam ngẫu nhiên (10 số) để tránh trùng giữa các test dùng chung database. */
	protected static String randomPhone() {
		long suffix = ThreadLocalRandom.current().nextLong(10_000_000L, 99_999_999L);
		return "09" + suffix;
	}

	private static MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, TestOwner owner) {
		return request.header("Authorization", "Bearer " + owner.accessToken());
	}

}
