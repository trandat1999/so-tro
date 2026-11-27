package vn.sotro.contract;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Hợp đồng đang hiệu lực sắp hết hạn, kèm tên người đại diện (chủ trọ được xem). */
public record ExpiringContract(Long contractId, Long roomId, String representativeName, LocalDate plannedEndDate,
		BigDecimal rentPrice) {
}