package vn.sotro.invoice;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.invoice.dto.PublicInvoiceResponse;
import vn.sotro.invoice.dto.PublicInvoiceResponse.Bank;
import vn.sotro.invoice.dto.PublicInvoiceResponse.Line;
import vn.sotro.invoice.dto.PublicInvoiceResponse.PaymentItem;
import vn.sotro.payment.PaymentRepository;
import vn.sotro.property.Property;
import vn.sotro.property.PropertyService;
import vn.sotro.room.Room;
import vn.sotro.room.RoomService;

/**
 * Hóa đơn công khai theo {@code public_token}. Đây là chỗ DUY NHẤT đọc dữ liệu không qua chủ trọ đăng nhập:
 * quyền truy cập là biết token ngẫu nhiên 192 bit. Chủ trọ dùng để tra cứu phòng, cơ sở, thanh toán là chủ của
 * chính hóa đơn đó, nên không thể lộ dữ liệu của chủ khác.
 */
@Service
@Transactional(readOnly = true)
public class PublicInvoiceService {

	private final InvoiceRepository invoices;
	private final RoomService rooms;
	private final PropertyService properties;
	private final PaymentRepository payments;

	public PublicInvoiceService(InvoiceRepository invoices, RoomService rooms, PropertyService properties,
			PaymentRepository payments) {
		this.invoices = invoices;
		this.rooms = rooms;
		this.properties = properties;
		this.payments = payments;
	}

	public PublicInvoiceResponse get(String token) {
		Invoice invoice = invoices.findByPublicToken(token)
				.orElseThrow(() -> BusinessException.notFound("INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn"));
		Long ownerId = invoice.getOwnerId();
		Room room = rooms.requireOwned(ownerId, invoice.getRoomId());
		Property property = properties.requireOwned(ownerId, room.getPropertyId());
		String carriedToPeriod = invoice.carriedToPeriod(
				invoices.findNextPeriod(ownerId, invoice.getContractId(), invoice.getPeriod()));
		boolean carriedOver = carriedToPeriod != null;

		String transferContent = TransferContent.forInvoice(room.getCode(), invoice.getPeriod());
		Bank bank = bankOf(property);
		// Chỉ tạo QR khi còn tiền phải thu và nợ chưa chuyển sang hóa đơn kỳ sau (thu ở hóa đơn kỳ sau).
		Optional<String> qr = bank == null || carriedOver ? Optional.empty()
				: VietQrLink.build(bank.bankName(), bank.bankAccount(), bank.bankAccountName(),
						invoice.outstanding(), transferContent);

		List<Line> lines = invoice.getLines().stream()
				.map(l -> new Line(l.getType(), l.getDescription(), l.getQuantity(), l.getUnitPrice(), l.getAmount()))
				.toList();
		List<PaymentItem> paymentItems = payments
				.findByOwnerIdAndInvoiceIdOrderByPaidAtAscIdAsc(ownerId, invoice.getId()).stream()
				.map(p -> new PaymentItem(p.getPaidAt(), p.getMethod(), p.getAmount()))
				.toList();
		return new PublicInvoiceResponse(room.getCode(), property.getName(), invoice.getPeriod(),
				invoice.getBilledTo(), invoice.getDueDate(), invoice.getStatus(), invoice.getTotalAmount(),
				invoice.getPaidAmount(), invoice.outstanding(), lines, paymentItems, bank, transferContent,
				qr.orElse(null), carriedOver, carriedToPeriod);
	}

	/** Thông tin ngân hàng, hoặc null nếu chủ trọ chưa nhập tên ngân hàng và số tài khoản. */
	private static Bank bankOf(Property property) {
		if (property.getBankName() == null || property.getBankAccount() == null) {
			return null;
		}
		return new Bank(property.getBankName(), property.getBankAccount(), property.getBankAccountName());
	}

}
