package vn.sotro.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;
import vn.sotro.common.ApiError;

/** Chặn access token của chủ trọ đã bị khóa, không đợi token hết hạn. */
@Component
public class DisabledOwnerFilter extends OncePerRequestFilter {

	private final OwnerRepository owners;
	private final ObjectMapper objectMapper;

	public DisabledOwnerFilter(OwnerRepository owners, ObjectMapper objectMapper) {
		this.owners = owners;
		this.objectMapper = objectMapper;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof JwtAuthenticationToken jwtAuthentication
				&& !"ADMIN".equals(jwtAuthentication.getToken().getClaimAsString("role"))) {
			Long ownerId = ownerId(jwtAuthentication.getToken().getSubject());
			if (ownerId != null && owners.isLoginDisabled(ownerId)) {
				response.setStatus(HttpServletResponse.SC_FORBIDDEN);
				response.setContentType(MediaType.APPLICATION_JSON_VALUE);
				response.setCharacterEncoding(StandardCharsets.UTF_8.name());
				objectMapper.writeValue(response.getOutputStream(),
						ApiError.of(OwnerAccess.DISABLED_CODE, OwnerAccess.DISABLED_MESSAGE));
				return;
			}
		}
		chain.doFilter(request, response);
	}

	private static Long ownerId(String subject) {
		try {
			return Long.valueOf(subject);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

}
