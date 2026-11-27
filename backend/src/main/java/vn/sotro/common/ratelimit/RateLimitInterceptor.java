package vn.sotro.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.sotro.common.BusinessException;
import vn.sotro.common.ratelimit.FixedWindowRateLimiter.Decision;

/**
 * Chặn quá số yêu cầu cho các endpoint không cần đăng nhập (công khai, đăng nhập, đăng ký, làm mới token).
 * Địa chỉ IP lấy từ {@code request.getRemoteAddr()}: khi chạy sau Nginx, Tomcat tự thay bằng IP thật từ
 * X-Forwarded-For nếu proxy đáng tin (xem {@code server.forward-headers-strategy}). Không đọc header này ở đây
 * để người ngoài không giả mạo IP.
 */
public class RateLimitInterceptor implements HandlerInterceptor {

	/** Một luật: yêu cầu có đúng phương thức và đường dẫn thì bị đếm vào nhóm {@code name} với mức {@code limit}. */
	record Rule(String name, String method, String path, boolean prefix, int limit) {

		boolean matches(HttpServletRequest request) {
			if (!method.equals(request.getMethod())) {
				return false;
			}
			String uri = request.getRequestURI();
			return prefix ? uri.startsWith(path) : uri.equals(path);
		}

	}

	private final FixedWindowRateLimiter limiter;
	private final List<Rule> rules;

	RateLimitInterceptor(FixedWindowRateLimiter limiter, List<Rule> rules) {
		this.limiter = limiter;
		this.rules = rules;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		for (Rule rule : rules) {
			if (rule.matches(request)) {
				Decision decision = limiter.tryAcquire(rule.name() + ":" + request.getRemoteAddr(), rule.limit());
				if (!decision.allowed()) {
					response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
					throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
							"Bạn thao tác quá nhanh, vui lòng thử lại sau ít phút");
				}
				return true;
			}
		}
		return true;
	}

}
