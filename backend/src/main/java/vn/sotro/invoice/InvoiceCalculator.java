package vn.sotro.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import vn.sotro.contract.RentProration;
import vn.sotro.service.ServiceType;

/**
 * Tính các dòng hóa đơn của một hợp đồng trong một kỳ. Hàm thuần, không đụng database nên kiểm thử đơn vị được.
 *
 * <ul>
 *   <li>Tiền phòng: theo ngày ở thực tế trong tháng (xem {@link RentProration}).</li>
 *   <li>Điện, nước: tiêu thụ × đơn giá đang dùng của phòng, làm tròn đến đồng (nửa lên). Thiếu chỉ số thì không có dòng và được ghi vào missing.</li>
 *   <li>Dịch vụ cố định: một lần mỗi phòng. Theo đầu người: đơn giá × số người trong hợp đồng.</li>
 *   <li>Công nợ kỳ trước: một dòng riêng nếu còn thiếu.</li>
 * </ul>
 */
public final class InvoiceCalculator {

	private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MM/yyyy");

	private InvoiceCalculator() {
	}

	/** Dịch vụ đã gắn đơn giá dùng để tính hóa đơn (giá nhà hoặc giá riêng của phòng). */
	public record BillableService(ServiceType type, String name, String unit, BigDecimal unitPrice) {
	}

	/**
	 * @param consumptionByType tiêu thụ của phòng trong kỳ theo loại dịch vụ (mỗi cơ sở có tối đa một điện, một nước).
	 * @param previousDebt số tiền còn thiếu của các kỳ trước (0 nếu không có).
	 */
	public record Input(
			YearMonth month,
			BigDecimal monthlyRent,
			LocalDate contractStart,
			LocalDate contractEnd,
			int tenantCount,
			BigDecimal previousDebt,
			List<BillableService> services,
			Map<ServiceType, BigDecimal> consumptionByType
	) {
	}

	public record DraftLine(LineType type, String description, String unit, BigDecimal quantity,
			BigDecimal unitPrice, BigDecimal amount) {
	}

	/** missingMeters: tên dịch vụ điện/nước chưa có chỉ số. billedTo: ngày cuối được tính tiền trong kỳ. */
	public record Draft(List<DraftLine> lines, BigDecimal total, List<String> missingMeters, LocalDate billedTo) {
	}

	public static Draft calculate(Input in) {
		List<DraftLine> lines = new ArrayList<>();
		List<String> missing = new ArrayList<>();
		YearMonth month = in.month();
		int daysInMonth = month.lengthOfMonth();

		long occupied = RentProration.occupiedDays(month, in.contractStart(), in.contractEnd());
		if (occupied > 0) {
			BigDecimal rent = RentProration.rentFor(in.monthlyRent(), month, in.contractStart(), in.contractEnd());
			String description = "Tiền phòng tháng " + month.format(MONTH_LABEL)
					+ (occupied == daysInMonth ? "" : " (ở " + occupied + "/" + daysInMonth + " ngày)");
			lines.add(new DraftLine(LineType.RENT, description, null, BigDecimal.ONE, rent, rent));
		}

		for (BillableService service : in.services()) {
			switch (service.type()) {
				case ELECTRIC, WATER -> {
					BigDecimal consumption = in.consumptionByType().get(service.type());
					if (consumption == null) {
						missing.add(service.name());
					} else {
						lines.add(line(LineType.valueOf(service.type().name()), service.name(),
								service.unit(), consumption, service.unitPrice()));
					}
				}
				case FIXED -> lines.add(line(LineType.FIXED, service.name(), service.unit(),
						BigDecimal.ONE, service.unitPrice()));
				case PER_PERSON -> lines.add(line(LineType.PER_PERSON, service.name(), service.unit(),
						BigDecimal.valueOf(in.tenantCount()), service.unitPrice()));
			}
		}

		if (in.previousDebt() != null && in.previousDebt().signum() > 0) {
			lines.add(new DraftLine(LineType.DEBT, "Công nợ kỳ trước", null, BigDecimal.ONE,
					in.previousDebt(), in.previousDebt()));
		}

		BigDecimal total = lines.stream().map(DraftLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
		LocalDate monthEnd = month.atEndOfMonth();
		LocalDate billedTo = in.contractEnd() != null && !in.contractEnd().isAfter(monthEnd)
				? in.contractEnd() : monthEnd;
		return new Draft(List.copyOf(lines), total, List.copyOf(missing), billedTo);
	}

	private static DraftLine line(LineType type, String description, String unit, BigDecimal quantity,
			BigDecimal unitPrice) {
		BigDecimal amount = quantity.multiply(unitPrice).setScale(0, RoundingMode.HALF_UP);
		return new DraftLine(type, description, unit, quantity, unitPrice, amount);
	}

}
