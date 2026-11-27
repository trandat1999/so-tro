package vn.sotro.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Tham số phân trang an toàn: chỉ nhận page và size (có giới hạn tối đa).
 * Thứ tự sắp xếp do từng truy vấn quy định, client không được tự chọn.
 */
public final class PageParams {

	public static final int DEFAULT_SIZE = 50;
	public static final int MAX_SIZE = 200;

	private PageParams() {
	}

	public static Pageable of(int page, int size) {
		int safePage = Math.max(page, 0);
		int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
		return PageRequest.of(safePage, safeSize);
	}

}
