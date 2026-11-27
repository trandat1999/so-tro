package vn.sotro.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import vn.sotro.invoice.dto.RoomDebtResponse;
import vn.sotro.room.RoomStatus;

/** Tổng quan của một cơ sở trong một kỳ. */
public record DashboardSummaryResponse(
		String period,
		RoomCounts rooms,
		BigDecimal billedTotal,
		BigDecimal paidTotal,
		BigDecimal outstandingTotal,
		List<RoomDebtResponse> debtRooms,
		List<ExpiringContractResponse> expiringContracts
) {

	/** Số phòng theo trạng thái. */
	public record RoomCounts(int empty, int occupied, int maintenance) {

		public static RoomCounts of(Collection<RoomStatus> statuses) {
			int empty = 0;
			int occupied = 0;
			int maintenance = 0;
			for (RoomStatus status : statuses) {
				switch (status) {
					case EMPTY -> empty++;
					case OCCUPIED -> occupied++;
					case MAINTENANCE -> maintenance++;
				}
			}
			return new RoomCounts(empty, occupied, maintenance);
		}

	}

	/** Hợp đồng đang hiệu lực sắp hết hạn trong 30 ngày. */
	public record ExpiringContractResponse(Long contractId, Long roomId, String roomCode, String representativeName,
			LocalDate plannedEndDate, BigDecimal rentPrice) {
	}

}
