package vn.sotro.common;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Mô tả chung của tài liệu API. Không chứa bí mật hay địa chỉ nội bộ nào. */
@Configuration
class OpenApiConfig {

	private static final String BEARER = "bearerAuth";

	@Bean
	OpenAPI sotroOpenApi() {
		return new OpenAPI()
				.info(new Info().title("Sổ Trọ API").version("v1")
						.description("API quản lý nhà trọ. Hầu hết endpoint cần Bearer access token; "
								+ "riêng /api/v1/auth/** và /api/v1/public/** không cần đăng nhập."))
				.components(new Components().addSecuritySchemes(BEARER,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList(BEARER));
	}

}
