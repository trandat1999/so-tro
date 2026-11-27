package vn.sotro.contract.dto;

public record ContractTenantResponse(
		Long tenantId,
		String fullName,
		String phone,
		boolean representative
) {
}
