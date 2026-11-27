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

	/**
	 * Kỳ do người dùng chọn: bỏ trống thì lấy tháng hiện tại. Sai định dạng hoặc ở tương lai thì báo lỗi 400
	 * (INVALID_PERIOD, PERIOD_IN_FUTURE).
	 */
	public static YearMonth requireNotFuture(String raw, Clock clock, boolean defaultToCurrent) {
		if (raw == null && defaultToCurrent) {
			return current(clock);
		}
		YearMonth month = parse(raw)
				.orElseThrow(() -> BusinessException.badRequest("INVALID_PERIOD", "Kỳ phải có dạng YYYY-MM"));
		if (month.isAfter(current(clock))) {
			throw BusinessException.badRequest("PERIOD_IN_FUTURE", "Không thể chọn kỳ trong tương lai");
		}
		return month;
	}

	public static YearMonth current(Clock clock) {
		return YearMonth.now(clock.withZone(BUSINESS_ZONE));
	}

}
