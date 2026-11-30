package vn.sotro.invoice.dto;

import vn.sotro.invoice.VietQrBanks;

/**
 * Một ngân hàng hỗ trợ QR. {@code name} là chuỗi chuẩn cần lưu vào tên ngân hàng của cơ sở (luôn tra ra được mã BIN);
 * {@code fullName} chỉ để hiển thị.
 */
public record BankResponse(String name, String fullName) {

	public static BankResponse from(VietQrBanks.Bank bank) {
		return new BankResponse(bank.name(), bank.fullName());
	}

}
