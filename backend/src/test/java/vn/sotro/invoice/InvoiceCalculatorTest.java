package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import vn.sotro.invoice.InvoiceCalculator.BillableService;
import vn.sotro.invoice.InvoiceCalculator.Draft;
import vn.sotro.invoice.InvoiceCalculator.DraftLine;
import vn.sotro.invoice.InvoiceCalculator.Input;
import vn.sotro.service.ServiceItem;
import vn.sotro.service.ServiceType;

class InvoiceCalculatorTest {

	private static final ServiceItem ELECTRIC = new ServiceItem(1L, 1L, "Tiền điện", ServiceType.ELECTRIC, "kWh",
			BigDecimal.valueOf(3_500));
	private static final ServiceItem WATER = new ServiceItem(1L, 1L, "Tiền nước", ServiceType.WATER, "m³",
			BigDecimal.valueOf(20_000));
	private static final ServiceItem TRASH = new ServiceItem(1L, 1L, "Phí rác", ServiceType.FIXED, "phòng",
			BigDecimal.valueOf(20_000));
	private static final ServiceItem CLEANING = new ServiceItem(1L, 1L, "Vệ sinh", ServiceType.PER_PERSON, "người",
			BigDecimal.valueOf(10_000));

	private static BigDecimal n(String value) {
		return new BigDecimal(value);
	}

	private static Input input(YearMonth month, String rent, LocalDate start, LocalDate end, int tenants,
			String debt, List<ServiceItem> services, Map<ServiceType, BigDecimal> consumption) {
		List<BillableService> priced = services.stream()
				.map(service -> new BillableService(service.getType(), service.getName(), service.getUnit(),
						service.getUnitPrice()))
				.toList();
		return new Input(month, n(rent), start, end, tenants, n(debt), priced, consumption);
	}

	private static DraftLine line(Draft draft, LineType type) {
		return draft.lines().stream().filter(l -> l.type() == type).findFirst().orElseThrow();
	}

	@Test
	void fullMonthCombinesRentMetersFixedAndPerPersonLines() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3000000", LocalDate.of(2026, 1, 1),
				null, 2, "0", List.of(ELECTRIC, WATER, TRASH, CLEANING),
				Map.of(ServiceType.ELECTRIC, n("50"), ServiceType.WATER, n("3"))));

		assertThat(draft.lines()).hasSize(5);
		assertThat(line(draft, LineType.RENT).amount()).isEqualByComparingTo("3000000");
		assertThat(line(draft, LineType.ELECTRIC).amount()).isEqualByComparingTo("175000");
		assertThat(line(draft, LineType.WATER).amount()).isEqualByComparingTo("60000");
		assertThat(line(draft, LineType.FIXED).amount()).isEqualByComparingTo("20000");
		assertThat(line(draft, LineType.PER_PERSON).amount()).isEqualByComparingTo("20000");
		assertThat(draft.total()).isEqualByComparingTo("3275000");
		assertThat(draft.missingMeters()).isEmpty();
		assertThat(draft.billedTo()).isEqualTo(LocalDate.of(2027, 3, 31));
	}

	@Test
	void moveInMidMonthProratesRentAndSaysSo() {
		// Vào ở 15/2/2027 (tháng 28 ngày): 14 ngày. 2.800.000 × 14 / 28 = 1.400.000
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 2), "2800000", LocalDate.of(2027, 2, 15),
				null, 1, "0", List.of(), Map.of()));

		DraftLine rent = line(draft, LineType.RENT);
		assertThat(rent.amount()).isEqualByComparingTo("1400000");
		assertThat(rent.description()).contains("(ở 14/28 ngày)");
		assertThat(draft.billedTo()).isEqualTo(LocalDate.of(2027, 2, 28));
	}

	@Test
	void moveOutMidMonthBillsUntilEndDate() {
		// Ở đến 20/3/2027 (tháng 31 ngày): 20 ngày. 3.100.000 × 20 / 31 = 2.000.000
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3100000", LocalDate.of(2026, 1, 1),
				LocalDate.of(2027, 3, 20), 1, "0", List.of(), Map.of()));

		assertThat(line(draft, LineType.RENT).amount()).isEqualByComparingTo("2000000");
		assertThat(draft.billedTo()).isEqualTo(LocalDate.of(2027, 3, 20));
	}

	@Test
	void leapFebruaryFullStayUsesFullRent() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2028, 2), "2900000", LocalDate.of(2027, 12, 1),
				null, 1, "0", List.of(), Map.of()));

		DraftLine rent = line(draft, LineType.RENT);
		assertThat(rent.amount()).isEqualByComparingTo("2900000");
		assertThat(rent.description()).doesNotContain("ngày");
	}

	@Test
	void contractOutsideTheMonthHasNoRentLine() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3000000", LocalDate.of(2027, 4, 1),
				null, 1, "0", List.of(), Map.of()));

		assertThat(draft.lines()).noneMatch(l -> l.type() == LineType.RENT);
		assertThat(draft.total()).isEqualByComparingTo("0");
	}

	@Test
	void missingElectricIsReportedAndLeavesNoLine() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3000000", LocalDate.of(2026, 1, 1),
				null, 1, "0", List.of(ELECTRIC, WATER), Map.of(ServiceType.WATER, n("3"))));

		assertThat(draft.missingMeters()).containsExactly("Tiền điện");
		assertThat(draft.lines()).noneMatch(l -> l.type() == LineType.ELECTRIC);
		assertThat(draft.total()).isEqualByComparingTo("3060000");
	}

	@Test
	void electricAmountRoundsHalfUpToTheDong() {
		// 10,333 kWh × 3.500 = 36.165,5 -> làm tròn nửa lên thành 36.166
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "0", LocalDate.of(2026, 1, 1),
				null, 1, "0", List.of(ELECTRIC), Map.of(ServiceType.ELECTRIC, n("10.333"))));

		assertThat(line(draft, LineType.ELECTRIC).amount()).isEqualByComparingTo("36166");
	}

	@Test
	void previousDebtBecomesItsOwnLine() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3000000", LocalDate.of(2026, 1, 1),
				null, 1, "500000", List.of(), Map.of()));

		assertThat(line(draft, LineType.DEBT).amount()).isEqualByComparingTo("500000");
		assertThat(draft.total()).isEqualByComparingTo("3500000");
	}

	@Test
	void noDebtMeansNoDebtLine() {
		Draft draft = InvoiceCalculator.calculate(input(YearMonth.of(2027, 3), "3000000", LocalDate.of(2026, 1, 1),
				null, 1, "0", List.of(), Map.of()));

		assertThat(draft.lines()).noneMatch(l -> l.type() == LineType.DEBT);
	}

}
