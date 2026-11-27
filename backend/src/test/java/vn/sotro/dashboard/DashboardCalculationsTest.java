package vn.sotro.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.sotro.dashboard.dto.DashboardSummaryResponse.RoomCounts;
import vn.sotro.invoice.PeriodTotals;
import vn.sotro.room.RoomStatus;

class DashboardCalculationsTest {

	@Test
	void expiryWindowCoversTodayThroughThirtyDaysLater() {
		ExpiryWindow window = ExpiryWindow.startingAt(LocalDate.of(2026, 11, 27));

		assertThat(window.from()).isEqualTo(LocalDate.of(2026, 11, 27));
		assertThat(window.to()).isEqualTo(LocalDate.of(2026, 12, 27));
	}

	@Test
	void expiryWindowHandlesYearEndAndLeapYear() {
		assertThat(ExpiryWindow.startingAt(LocalDate.of(2026, 12, 15)).to()).isEqualTo(LocalDate.of(2027, 1, 14));
		// 2028 là năm nhuận: 1/2 + 30 ngày = 2/3.
		assertThat(ExpiryWindow.startingAt(LocalDate.of(2028, 2, 1)).to()).isEqualTo(LocalDate.of(2028, 3, 2));
		assertThat(ExpiryWindow.startingAt(LocalDate.of(2027, 2, 1)).to()).isEqualTo(LocalDate.of(2027, 3, 3));
	}

	@Test
	void roomCountsGroupByStatus() {
		RoomCounts counts = RoomCounts.of(List.of(RoomStatus.EMPTY, RoomStatus.OCCUPIED, RoomStatus.OCCUPIED,
				RoomStatus.MAINTENANCE, RoomStatus.EMPTY, RoomStatus.OCCUPIED));

		assertThat(counts).isEqualTo(new RoomCounts(2, 3, 1));
		assertThat(RoomCounts.of(List.of())).isEqualTo(new RoomCounts(0, 0, 0));
	}

	@Test
	void outstandingIsBilledMinusPaid() {
		PeriodTotals totals = new PeriodTotals(new BigDecimal("6500000"), new BigDecimal("2000000"));

		assertThat(totals.outstanding()).isEqualByComparingTo("4500000");
		assertThat(PeriodTotals.EMPTY.outstanding()).isEqualByComparingTo("0");
	}

}
