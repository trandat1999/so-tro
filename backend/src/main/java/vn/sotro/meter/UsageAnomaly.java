package vn.sotro.meter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Cảnh báo tiêu thụ bất thường: lớn hơn {@link #FACTOR} lần mức trung bình của các kỳ gần đây.
 * Chỉ là cảnh báo: chủ trọ có thể xác nhận để vẫn lưu (ví dụ có khách mới đông người vào ở).
 */
public final class UsageAnomaly {

	public static final BigDecimal FACTOR = BigDecimal.valueOf(3);

	private UsageAnomaly() {
	}

	/** Trung bình của danh sách tiêu thụ, hoặc rỗng nếu chưa có lịch sử. */
	public static BigDecimal average(List<BigDecimal> history) {
		if (history.isEmpty()) {
			return null;
		}
		BigDecimal sum = history.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
		return sum.divide(BigDecimal.valueOf(history.size()), 4, RoundingMode.HALF_UP);
	}

	/**
	 * Không có lịch sử, hoặc trung bình bằng 0 (phòng để trống nhiều kỳ) thì không cảnh báo,
	 * vì khi đó không có mốc so sánh đáng tin cậy.
	 */
	public static boolean isUnusual(BigDecimal consumption, List<BigDecimal> history) {
		BigDecimal average = average(history);
		if (average == null || average.signum() <= 0) {
			return false;
		}
		return consumption.compareTo(average.multiply(FACTOR)) > 0;
	}

}
