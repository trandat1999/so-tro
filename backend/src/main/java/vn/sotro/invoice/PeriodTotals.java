package vn.sotro.invoice;

import java.math.BigDecimal;

/** Tổng tiền hóa đơn của một kỳ: đã lập, đã thu và còn nợ (= đã lập - đã thu). */
public record PeriodTotals(BigDecimal billed, BigDecimal paid) {

	public static final PeriodTotals EMPTY = new PeriodTotals(BigDecimal.ZERO, BigDecimal.ZERO);

	public BigDecimal outstanding() {
		return billed.subtract(paid);
	}

}