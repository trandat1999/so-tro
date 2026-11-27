package vn.sotro.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Giới hạn số lần gọi theo cửa sổ cố định, lưu trong bộ nhớ (một VPS, một tiến trình nên đủ dùng ở MVP).
 * Mỗi khóa (ví dụ "login:1.2.3.4") có bộ đếm riêng; sang cửa sổ mới thì bộ đếm về 0.
 * Các bộ đếm của cửa sổ đã qua được dọn định kỳ để bộ nhớ không phình ra.
 */
public class FixedWindowRateLimiter {

	private static final int SWEEP_EVERY_CALLS = 1_000;

	private final Clock clock;
	private final long windowMillis;
	private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();
	private final AtomicLong calls = new AtomicLong();

	public FixedWindowRateLimiter(Clock clock, Duration window) {
		if (window.isZero() || window.isNegative()) {
			throw new IllegalArgumentException("Cửa sổ giới hạn phải lớn hơn 0");
		}
		this.clock = clock;
		this.windowMillis = window.toMillis();
	}

	/** Kết quả một lần kiểm tra. {@code retryAfterSeconds} chỉ có ý nghĩa khi bị từ chối. */
	public record Decision(boolean allowed, long retryAfterSeconds) {
	}

	/** Ghi nhận một lần gọi của {@code key} và cho biết còn trong giới hạn {@code limit} lần mỗi cửa sổ hay không. */
	public Decision tryAcquire(String key, int limit) {
		long now = clock.millis();
		long window = Math.floorDiv(now, windowMillis);
		if (calls.incrementAndGet() % SWEEP_EVERY_CALLS == 0) {
			sweep(window);
		}
		Counter counter = counters.compute(key, (k, existing) ->
				existing == null || existing.window != window ? new Counter(window, 1) : existing.increment());
		if (counter.count <= limit) {
			return new Decision(true, 0);
		}
		long windowEnd = (window + 1) * windowMillis;
		return new Decision(false, Math.max(1, (windowEnd - now + 999) / 1000));
	}

	/** Số khóa đang được theo dõi (dùng cho test). */
	int trackedKeys() {
		return counters.size();
	}

	void sweep(long currentWindow) {
		counters.values().removeIf(counter -> counter.window < currentWindow);
	}

	private record Counter(long window, int count) {

		Counter increment() {
			// Tránh tràn số khi bị tấn công liên tục: đã vượt giới hạn thì không cần đếm thêm.
			return new Counter(window, count == Integer.MAX_VALUE ? count : count + 1);
		}

	}

}
