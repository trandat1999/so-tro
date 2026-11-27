package vn.sotro.contract.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.sotro.contract.Contract;
import vn.sotro.contract.ContractStatus;

public record ContractResponse(
		Long id,
		Long roomId,
		String roomCode,
		ContractStatus status,
		LocalDate startDate,
		LocalDate endDate,
		LocalDate plannedEndDate,
		BigDecimal rentPrice,
		BigDecimal deposit,
		int billingDay,
		Instant endedAt,
		List<ContractTenantResponse> tenants
) {

	public static ContractResponse of(Contract contract, String roomCode, List<ContractTenantResponse> tenants) {
		return new ContractResponse(contract.getId(), contract.getRoomId(), roomCode, contract.getStatus(),
				contract.getStartDate(), contract.getEndDate(), contract.getPlannedEndDate(), contract.getRentPrice(), contract.getDeposit(),
				contract.getBillingDay(), contract.getEndedAt(), tenants);
	}

}
