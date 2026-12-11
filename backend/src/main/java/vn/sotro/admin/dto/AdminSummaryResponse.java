package vn.sotro.admin.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Số liệu toàn hệ thống. Tiền là tổng hóa đơn chủ trọ đã lập, không phải phí sử dụng phần mềm.
 */
public record AdminSummaryResponse(
		long ownerCount,
		long ownersJoinedThisMonth,
		long disabledOwnerCount,
		long propertyCount,
		AdminRoomCounts rooms,
		long activeContractCount,
		long tenantCount,
		String period,
		BigDecimal billedTotal,
		BigDecimal paidTotal,
		BigDecimal outstandingTotal,
		List<AdminMonthTotal> months
) {
}
