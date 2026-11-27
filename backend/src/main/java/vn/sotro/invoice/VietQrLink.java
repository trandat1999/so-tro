package vn.sotro.invoice;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.web.util.UriUtils;

/**
 * Link ảnh QR chuyển khoản theo VietQR Quick Link (không cần đăng ký):
 * {@code https://img.vietqr.io/image/<BANK_ID>-<ACCOUNT_NO>-compact2.png?amount=&addInfo=&accountName=}.
 * {@code BANK_ID} là mã BIN. Số tiền, nội dung và tên chủ tài khoản được mã hóa URL (UTF-8).
 */
public final class VietQrLink {

	static final String BASE_URL = "https://img.vietqr.io/image/";

	private static final Pattern ACCOUNT_NUMBER = Pattern.compile("^[A-Za-z0-9]{1,30}$");

	private VietQrLink() {
	}

	/**
	 * Tạo link khi đủ điều kiện: ngân hàng nhận ra được, số tài khoản hợp lệ (chữ và số, bỏ khoảng trắng),
	 * số tiền lớn hơn 0. Nếu không, trả rỗng.
	 */
	public static Optional<String> build(String bankName, String accountNumber, String accountName, BigDecimal amount,
			String transferContent) {
		if (accountNumber == null || amount == null || amount.signum() <= 0) {
			return Optional.empty();
		}
		String account = accountNumber.replaceAll("\\s+", "");
		if (!ACCOUNT_NUMBER.matcher(account).matches()) {
			return Optional.empty();
		}
		return VietQrBanks.binFor(bankName).map(bin -> {
			StringBuilder url = new StringBuilder(BASE_URL).append(bin).append('-').append(account)
					.append("-compact2.png?amount=").append(amount.toBigInteger())
					.append("&addInfo=").append(encode(transferContent));
			if (accountName != null && !accountName.isBlank()) {
				url.append("&accountName=").append(encode(accountName.trim()));
			}
			return url.toString();
		});
	}

	private static String encode(String value) {
		// "+" được UriUtils giữ nguyên nhưng máy chủ sẽ hiểu là khoảng trắng, nên mã hóa tường minh.
		return UriUtils.encodeQueryParam(value, StandardCharsets.UTF_8).replace("+", "%2B");
	}

}
