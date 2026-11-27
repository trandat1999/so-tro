package vn.sotro.auth;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class AuthWebConfig implements WebMvcConfigurer {

	private final CurrentOwnerIdResolver currentOwnerIdResolver;

	AuthWebConfig(CurrentOwnerIdResolver currentOwnerIdResolver) {
		this.currentOwnerIdResolver = currentOwnerIdResolver;
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
		resolvers.add(currentOwnerIdResolver);
	}

}
