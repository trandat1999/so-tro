package vn.sotro.payment;

public enum PaymentMethod {

	/** Tiền mặt. */
	CASH,

	/** Chuyển khoản ngân hàng. */
	TRANSFER,

	/** Trừ tiền cọc vào hóa đơn cuối khi trả phòng. Do hệ thống ghi, chủ trọ không tự ghi và không xóa được. */
	DEPOSIT

}
