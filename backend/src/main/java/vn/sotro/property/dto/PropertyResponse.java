package vn.sotro.property.dto;

import vn.sotro.property.Property;

public record PropertyResponse(
		Long id,
		String name,
		String address,
		String bankName,
		String bankAccount,
		String bankAccountName
) {

	public static PropertyResponse from(Property property) {
		return new PropertyResponse(property.getId(), property.getName(), property.getAddress(),
				property.getBankName(), property.getBankAccount(), property.getBankAccountName());
	}

}
