package vn.sotro.tenant.dto;

import vn.sotro.tenant.IdNumber;
import vn.sotro.tenant.Tenant;

/** Thông tin khách thuê trả về cho chủ trọ. CCCD chỉ hiện 4 số cuối. */
public record TenantResponse(
		Long id,
		String fullName,
		String phone,
		String idNumberMasked,
		String hometown,
		Integer birthYear,
		String note
) {

	public static TenantResponse from(Tenant tenant) {
		return new TenantResponse(tenant.getId(), tenant.getFullName(), tenant.getPhone(),
				IdNumber.mask(tenant.getIdNumber()), tenant.getHometown(), tenant.getBirthYear(), tenant.getNote());
	}

}
