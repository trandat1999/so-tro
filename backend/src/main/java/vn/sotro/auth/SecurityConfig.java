package vn.sotro.auth;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;
import vn.sotro.common.ApiError;

@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
			@Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerUiEnabled) throws Exception {
		AuthenticationEntryPoint entryPoint = (request, response, ex) -> writeError(response, objectMapper,
				401, ApiError.of("UNAUTHORIZED", "Vui lòng đăng nhập để tiếp tục"));
		AccessDeniedHandler deniedHandler = (request, response, ex) -> writeError(response, objectMapper,
				403, ApiError.of("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này"));

		http
				// API không dùng cookie/session, xác thực bằng Bearer token nên không cần CSRF.
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> {
					auth.requestMatchers(HttpMethod.POST,
							"/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh",
							"/api/v1/auth/logout").permitAll();
					// Trang hóa đơn công khai cho khách thuê: chỉ đọc, có rate limit, quyền là biết token.
					auth.requestMatchers(HttpMethod.GET, "/api/v1/public/**").permitAll();
					// Tài liệu OpenAPI dạng JSON (không chứa bí mật). Swagger UI chỉ mở khi được bật bằng cấu hình.
					auth.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**").permitAll();
					if (swaggerUiEnabled) {
						auth.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**").permitAll();
					}
					// Chỉ mở health check cho Docker/Nginx. Mọi endpoint actuator khác bị từ chối.
					auth.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll();
					auth.requestMatchers("/actuator", "/actuator/**").denyAll();
					auth.requestMatchers("/error").permitAll();
					auth.anyRequest().authenticated();
				})
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(Customizer.withDefaults())
						.authenticationEntryPoint(entryPoint))
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(entryPoint)
						.accessDeniedHandler(deniedHandler));
		return http.build();
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		SecretKeySpec key = new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(JwtTokenService.ISSUER));
		return decoder;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	private static void writeError(HttpServletResponse response, ObjectMapper objectMapper, int status,
			ApiError body) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getOutputStream(), body);
	}

}
