package vn.sotro.common.ratelimit;

import java.time.Clock;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.sotro.common.ratelimit.RateLimitInterceptor.Rule;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
class RateLimitConfig implements WebMvcConfigurer {

	private final RateLimitProperties properties;
	private final FixedWindowRateLimiter limiter;

	RateLimitConfig(RateLimitProperties properties, FixedWindowRateLimiter limiter) {
		this.properties = properties;
		this.limiter = limiter;
	}

	@Bean
	static FixedWindowRateLimiter fixedWindowRateLimiter(Clock clock, RateLimitProperties properties) {
		return new FixedWindowRateLimiter(clock, properties.window());
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new RateLimitInterceptor(limiter, List.of(
				new Rule("public-invoice", "GET", "/api/v1/public/", true, properties.publicInvoice()),
				new Rule("login", "POST", "/api/v1/auth/login", false, properties.login()),
				new Rule("register", "POST", "/api/v1/auth/register", false, properties.register()),
				new Rule("refresh", "POST", "/api/v1/auth/refresh", false, properties.refresh()),
				new Rule("forgot-password", "POST", "/api/v1/auth/forgot-password", false, properties.forgotPassword()),
				new Rule("reset-password", "POST", "/api/v1/auth/reset-password", false, properties.resetPassword()),
				new Rule("admin-login", "POST", "/api/v1/admin/login", false, properties.adminLogin()))))
				.addPathPatterns("/api/v1/public/**", "/api/v1/auth/login", "/api/v1/auth/register",
						"/api/v1/auth/refresh", "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password",
						"/api/v1/admin/login");
	}

}
