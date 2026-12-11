package vn.sotro.admin.dto;

/** Tài khoản ngân hàng chỉ hiện 4 số cuối. Không trả số đầy đủ. */
public record AdminPropertySummary(
		long id,
		String name,
		String address,
		String bankName,
		String bankAccountMasked,
		long roomCount,
		long occupiedRoomCount
) {
}
