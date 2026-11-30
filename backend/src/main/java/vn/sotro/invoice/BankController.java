package vn.sotro.invoice;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.invoice.dto.BankResponse;

/**
 * Danh sách ngân hàng hỗ trợ mã QR chuyển khoản, để chủ trọ chọn thay vì gõ tay. Dữ liệu tĩnh, dùng chung cho mọi
 * chủ trọ (không có dữ liệu riêng nên không cần owner_id), nhưng vẫn yêu cầu đăng nhập như mọi endpoint không công khai.
 */
@RestController
@RequestMapping("/api/v1/banks")
public class BankController {

	@GetMapping
	List<BankResponse> list() {
		return VietQrBanks.supportedBanks().stream().map(BankResponse::from).toList();
	}

}
