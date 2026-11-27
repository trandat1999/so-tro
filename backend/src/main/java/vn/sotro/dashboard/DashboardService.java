package vn.sotro.dashboard;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.Period;
import vn.sotro.contract.ContractService;
import vn.sotro.dashboard.dto.DashboardSummaryResponse;
import vn.sotro.dashboard.dto.DashboardSummaryResponse.ExpiringContractResponse;
import vn.sotro.dashboard.dto.DashboardSummaryResponse.RoomCounts;
import vn.sotro.invoice.InvoiceService;
import vn.sotro.invoice.PeriodTotals;
import vn.sotro.property.PropertyService;
import vn.sotro.room.Room;
import vn.sotro.room.RoomService;

/**
 * Tổng quan của một cơ sở. Công nợ phòng dùng đúng quy tắc của {@link InvoiceService#debts}
 * (hóa đơn mới nhất mỗi hợp đồng), không tính lại ở đây.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

	private final PropertyService properties;
	private final RoomService rooms;
	private final InvoiceService invoices;
	private final ContractService contracts;
	private final Clock clock;

	public DashboardService(PropertyService properties, RoomService rooms, InvoiceService invoices,
			ContractService contracts, Clock clock) {
		this.properties = properties;
		this.rooms = rooms;
		this.invoices = invoices;
		this.contracts = contracts;
		this.clock = clock;
	}

	public DashboardSummaryResponse summary(Long ownerId, Long propertyId, String periodRaw) {
		properties.requireOwned(ownerId, propertyId);
		YearMonth period = Period.requireNotFuture(periodRaw, clock, true);
		List<Room> roomList = rooms.listAll(ownerId, propertyId);
		List<Long> roomIds = roomList.stream().map(Room::getId).toList();
		Map<Long, Room> roomById = roomList.stream().collect(Collectors.toMap(Room::getId, Function.identity()));

		PeriodTotals totals = invoices.periodTotals(ownerId, roomIds, period.toString());
		LocalDate today = LocalDate.now(clock.withZone(Period.BUSINESS_ZONE));
		ExpiryWindow window = ExpiryWindow.startingAt(today);
		List<ExpiringContractResponse> expiring = contracts
				.findExpiring(ownerId, roomIds, window.from(), window.to()).stream()
				.map(c -> new ExpiringContractResponse(c.contractId(), c.roomId(),
						roomById.get(c.roomId()).getCode(), c.representativeName(), c.plannedEndDate(),
						c.rentPrice()))
				.toList();

		return new DashboardSummaryResponse(period.toString(),
				RoomCounts.of(roomList.stream().map(Room::getStatus).toList()),
				totals.billed(), totals.paid(), totals.outstanding(),
				invoices.debts(ownerId, propertyId), expiring);
	}

}
