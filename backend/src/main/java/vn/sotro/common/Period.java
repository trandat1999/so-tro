package vn.sotro.common;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Kỳ tính tiền dạng {@code YYYY-MM}. Ngày "hôm nay" tính theo múi giờ Việt Nam để đúng với thói quen chủ trọ.
 */
public final class Period {

	public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final Pattern FORMAT = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

	private Period() {
	}

	public static boolean isValidFormat(String raw) {
		return raw != null && FORMAT.matcher(raw).matches();
	}

	public static Optional<YearMonth> parse(String raw) {
		if (!isValidFormat(raw)) {
			return Optional.empty();
		}
		return Optional.of(YearMonth.parse(raw));
	}

	public static YearMonth current(Clock clock) {
		return YearMonth.now(clock.withZone(BUSINESS_ZONE));
	}

}
