package vn.sotro.admin.dto;

import java.math.BigDecimal;

public record AdminMonthTotal(String period, BigDecimal billedTotal, BigDecimal paidTotal,
		BigDecimal outstandingTotal) {
}
