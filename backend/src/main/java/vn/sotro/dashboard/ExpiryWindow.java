package vn.sotro.dashboard;

import java.time.LocalDate;

/** Khoảng ngày "sắp hết hạn": từ hôm nay đến hôm nay + 30 ngày, tính cả hai đầu. */
record ExpiryWindow(LocalDate from, LocalDate to) {

	static final int DAYS = 30;

	static ExpiryWindow startingAt(LocalDate today) {
		return new ExpiryWindow(today, today.plusDays(DAYS));
	}

}
