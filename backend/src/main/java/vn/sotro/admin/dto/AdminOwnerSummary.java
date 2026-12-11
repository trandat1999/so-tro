package vn.sotro.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminOwnerSummary(
		long id,
		String name,
		String phone,
		Instant createdAt,
		Instant disabledAt,
		Instant privacyAcceptedAt,
		String privacyPolicyVersion,
		Instant lastSessionAt,
		long propertyCount,
		long roomCount,
		long occupiedRoomCount,
		long activeContractCount,
		long tenantCount,
		BigDecimal billedTotal,
		BigDecimal paidTotal,
		BigDecimal outstandingTotal
) {
}
