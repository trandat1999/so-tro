package vn.sotro.invoice;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.ApiError.FieldError;
import vn.sotro.common.BusinessException;
import vn.sotro.common.Period;
import vn.sotro.common.PageResponse;
import vn.sotro.contract.Contract;
import vn.sotro.contract.ContractBillingPort;
import vn.sotro.contract.ContractBillingPort.SettlementFigures;
import vn.sotro.contract.ContractRepository;
import vn.sotro.contract.ContractTenantRepository;
import vn.sotro.invoice.InvoiceCalculator.Draft;
import vn.sotro.invoice.InvoiceCalculator.Input;
import vn.sotro.invoice.dto.GenerateInvoicesResponse;
import vn.sotro.invoice.dto.InvoiceDetailResponse;
import vn.sotro.invoice.dto.InvoiceSummaryResponse;
import vn.sotro.invoice.dto.RoomDebtResponse;
import vn.sotro.meter.MeterReading;
import vn.sotro.meter.MeterReadingRepository;
import vn.sotro.property.PropertyService;
import vn.sotro.room.Room;
import vn.sotro.room.RoomService;
import vn.sotro.invoice.InvoiceCalculator.BillableService;
import vn.sotro.service.RoomServicePriceService;
import vn.sotro.service.ServiceItem;
import vn.sotro.service.ServiceItemService;
import vn.sotro.service.ServiceType;

/**
 * Sinh hóa đơn theo kỳ cho cả cơ sở, và tính hóa đơn cuối khi trả phòng.
 *
 * <p>Quy tắc chính:
 * <ul>
 *   <li>Mỗi hợp đồng đang hiệu lực hoặc đã kết thúc trong kỳ có một hóa đơn cho kỳ đó (unique contract_id + period).</li>
 *   <li>Chạy lại không tạo trùng. Hóa đơn chưa có thanh toán thì tính lại theo chỉ số mới nhất.
 *       Hóa đơn đã có thanh toán thì giữ nguyên và báo lại.</li>
 *   <li>Thiếu chỉ số điện nước: mặc định không tạo gì và trả danh sách phòng thiếu. Nếu chủ trọ chọn "tạo tạm" thì
 *       hóa đơn không có dòng điện/nước đó, kèm cảnh báo.</li>
 *   <li>Công nợ kỳ trước: tổng số còn thiếu của hóa đơn các kỳ trước, thành một dòng riêng.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class InvoiceService implements ContractBillingPort {

	private final InvoiceRepository invoices;
	private final ContractRepository contracts;
	private final ContractTenantRepository links;
	private final PropertyService properties;
	private final RoomService rooms;
	private final ServiceItemService services;
	private final RoomServicePriceService roomPrices;
	private final MeterReadingRepository readings;
	private final Clock clock;

	public InvoiceService(InvoiceRepository invoices, ContractRepository contracts, ContractTenantRepository links,
			PropertyService properties, RoomService rooms, ServiceItemService services,
			RoomServicePriceService roomPrices, MeterReadingRepository readings, Clock clock) {
		this.invoices = invoices;
		this.contracts = contracts;
		this.links = links;
		this.properties = properties;
		this.rooms = rooms;
		this.services = services;
		this.roomPrices = roomPrices;
		this.readings = readings;
		this.clock = clock;
	}

	@Transactional
	public GenerateInvoicesResponse generate(Long ownerId, Long propertyId, String periodRaw, boolean allowMissingMeters) {
		YearMonth month = requirePeriod(periodRaw);
		properties.requireOwned(ownerId, propertyId);
		List<Room> roomList = rooms.listAll(ownerId, propertyId);
		Map<Long, Room> roomById = roomList.stream().collect(Collectors.toMap(Room::getId, r -> r));
		List<Long> roomIds = roomList.stream().map(Room::getId).toList();
		List<ServiceItem> serviceList = services.findAllByProperty(ownerId, propertyId);
		Map<Long, Map<Long, BigDecimal>> priceByRoom = roomPrices.byRoom(ownerId, roomIds);
		List<Contract> overlapping = roomIds.isEmpty() ? List.of()
				: contracts.findByOwnerIdAndRoomIdIn(ownerId, roomIds).stream()
						.filter(c -> overlaps(c, month)).toList();
		List<Long> contractIds = overlapping.stream().map(Contract::getId).toList();

		Map<Long, Map<ServiceType, BigDecimal>> consumptionByRoom = consumptionByRoom(ownerId, month, roomIds,
				serviceList);
		Map<Long, Long> tenantCounts = tenantCounts(contractIds);
		Map<Long, List<Invoice>> invoicesByContract = invoices.findByOwnerIdAndContractIdIn(ownerId, contractIds)
				.stream().collect(Collectors.groupingBy(Invoice::getContractId));
		Map<Long, Invoice> currentByContract = new HashMap<>();
		invoicesByContract.forEach((contractId, list) -> list.stream()
				.filter(i -> i.getPeriod().equals(month.toString())).findFirst()
				.ifPresent(i -> currentByContract.put(contractId, i)));

		// Hợp đồng đã có hóa đơn kỳ sau: công nợ đã chuyển sang kỳ đó, không được lập lại kỳ cũ.
		List<String> skippedLaterPeriod = new ArrayList<>();
		List<Contract> active = new ArrayList<>();
		for (Contract contract : overlapping) {
			if (hasLaterInvoice(invoicesByContract.getOrDefault(contract.getId(), List.of()), month)) {
				skippedLaterPeriod.add("Phòng " + roomById.get(contract.getRoomId()).getCode()
						+ ": đã có hóa đơn kỳ sau nên không lập lại kỳ " + month);
			} else {
				active.add(contract);
			}
		}

		List<Planned> planned = new ArrayList<>();
		for (Contract contract : active) {
			Room room = roomById.get(contract.getRoomId());
			Draft draft = calculate(contract, month, contract.getEndDate(), serviceList,
					priceByRoom.getOrDefault(room.getId(), Map.of()),
					consumptionByRoom.getOrDefault(room.getId(), Map.of()),
					tenantCounts.getOrDefault(contract.getId(), 0L),
					previousDebt(invoicesByContract.getOrDefault(contract.getId(), List.of()), month));
			planned.add(new Planned(contract, room, draft));
		}

		List<Planned> withMissing = planned.stream().filter(p -> !p.draft().missingMeters().isEmpty()).toList();
		if (!withMissing.isEmpty() && !allowMissingMeters) {
			List<FieldError> fieldErrors = new ArrayList<>();
			for (int i = 0; i < withMissing.size(); i++) {
				Planned p = withMissing.get(i);
				fieldErrors.add(new FieldError("rooms[" + i + "]", missingMessage(p)));
			}
			throw new BusinessException(HttpStatus.CONFLICT, "MISSING_METER_READINGS",
					"Có " + withMissing.size() + " phòng chưa có chỉ số điện nước kỳ " + month
							+ ". Hãy chốt chỉ số trước, hoặc chọn tạo hóa đơn tạm không có dòng điện nước",
					fieldErrors);
		}

		int created = 0;
		int updated = 0;
		List<String> skippedPaid = new ArrayList<>();
		List<String> meterWarnings = new ArrayList<>();
		for (Planned p : planned) {
			if (!p.draft().missingMeters().isEmpty()) {
				meterWarnings.add(missingMessage(p));
			}
			Invoice existing = currentByContract.get(p.contract().getId());
			LocalDate dueDate = dueDate(month, p.contract());
			if (existing == null) {
				invoices.save(new Invoice(ownerId, p.contract().getId(), p.room().getId(), month.toString(), dueDate,
						p.draft()));
				created++;
			} else if (existing.getPaidAmount().signum() > 0) {
				skippedPaid.add("Phòng " + p.room().getCode() + ": đã có thanh toán nên không tính lại hóa đơn");
			} else {
				existing.replaceDraft(p.draft(), dueDate);
				updated++;
			}
		}
		return new GenerateInvoicesResponse(created, updated, skippedPaid, skippedLaterPeriod, meterWarnings);
	}

	@Override
	public SettlementFigures previewEnd(Long ownerId, Long contractId, LocalDate endDate) {
		return settle(ownerId, contractId, endDate, false, true);
	}

	@Override
	@Transactional
	public SettlementFigures finalizeEnd(Long ownerId, Long contractId, LocalDate endDate,
			boolean allowMissingMeters) {
		return settle(ownerId, contractId, endDate, true, allowMissingMeters);
	}

	@Override
	public boolean hasInvoices(Long ownerId, Long contractId) {
		return invoices.existsByOwnerIdAndContractId(ownerId, contractId);
	}

	public PageResponse<InvoiceSummaryResponse> list(Long ownerId, Long propertyId, String period,
			InvoiceStatus status, boolean openOnly, Long roomId, Pageable pageable) {
		properties.requireOwned(ownerId, propertyId);
		List<Long> roomIds = rooms.listAll(ownerId, propertyId).stream().map(Room::getId).toList();
		if (roomId != null) {
			// Phòng phải thuộc chủ trọ và nằm trong cơ sở đang xem, nếu không coi như không tồn tại.
			if (!roomIds.contains(roomId)) {
				throw BusinessException.notFound("ROOM_NOT_FOUND", "Không tìm thấy phòng");
			}
			roomIds = List.of(roomId);
		}
		if (roomIds.isEmpty()) {
			return new PageResponse<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0);
		}
		List<Long> scopedRoomIds = roomIds;
		Specification<Invoice> spec = (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), ownerId));
			predicates.add(root.get("roomId").in(scopedRoomIds));
			if (openOnly) {
				predicates.add(root.get("status").in(InvoiceStatus.UNPAID, InvoiceStatus.PARTIAL));
			}
			if (period != null) {
				predicates.add(cb.equal(root.get("period"), period));
			}
			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
		Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
				Sort.by(Sort.Direction.DESC, "period").and(Sort.by(Sort.Direction.DESC, "id")));
		Page<Invoice> page = invoices.findAll(spec, sorted);
		Map<Long, Room> roomById = rooms.findOwnedByIds(ownerId,
				page.getContent().stream().map(Invoice::getRoomId).distinct().toList());
		Map<Long, List<String>> periodsByContract = periodsByContract(ownerId, page.getContent());
		return new PageResponse<>(
				page.getContent().stream()
						.map(i -> InvoiceSummaryResponse.from(i, roomById.get(i.getRoomId()).getCode(),
								nextPeriod(periodsByContract, i)))
						.toList(),
				page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
	}

	/** Mọi kỳ có hóa đơn của các hợp đồng trong trang, lấy bằng MỘT truy vấn (tránh N+1). */
	private Map<Long, List<String>> periodsByContract(Long ownerId, List<Invoice> pageContent) {
		List<Long> contractIds = pageContent.stream().map(Invoice::getContractId).distinct().toList();
		if (contractIds.isEmpty()) {
			return Map.of();
		}
		return invoices.findPeriodsByContractIds(ownerId, contractIds).stream()
				.collect(Collectors.groupingBy(InvoiceRepository.ContractPeriod::getContractId,
						Collectors.mapping(InvoiceRepository.ContractPeriod::getPeriod, Collectors.toList())));
	}

	/** Kỳ sớm nhất sau kỳ của hóa đơn trong cùng hợp đồng, null nếu chưa có. */
	private static String nextPeriod(Map<Long, List<String>> periodsByContract, Invoice invoice) {
		return periodsByContract.getOrDefault(invoice.getContractId(), List.of()).stream()
				.filter(period -> period.compareTo(invoice.getPeriod()) > 0)
				.min(Comparator.naturalOrder())
				.orElse(null);
	}

	/**
	 * Công nợ theo phòng: số còn thiếu của hóa đơn mới nhất mỗi hợp đồng (đã gồm nợ kỳ trước),
	 * sắp theo số nợ giảm dần. Chỉ liệt kê phòng đang nợ.
	 */
	public List<RoomDebtResponse> debts(Long ownerId, Long propertyId) {
		properties.requireOwned(ownerId, propertyId);
		List<Room> roomList = rooms.listAll(ownerId, propertyId);
		if (roomList.isEmpty()) {
			return List.of();
		}
		Map<Long, Room> roomById = roomList.stream().collect(Collectors.toMap(Room::getId, r -> r));
		Map<Long, List<Invoice>> unpaidByRoom = latestPerContract(
				invoices.findByOwnerIdAndRoomIdIn(ownerId, roomById.keySet())).stream()
				.filter(i -> i.outstanding().signum() > 0)
				.collect(Collectors.groupingBy(Invoice::getRoomId));
		return unpaidByRoom.entrySet().stream()
				.map(entry -> new RoomDebtResponse(entry.getKey(), roomById.get(entry.getKey()).getCode(),
						entry.getValue().stream().map(Invoice::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add),
						entry.getValue().size()))
				.sorted(Comparator.comparing(RoomDebtResponse::debt).reversed()
						.thenComparing(RoomDebtResponse::roomCode))
				.toList();
	}

	/** Tổng đã lập, đã thu của các hóa đơn trong kỳ thuộc các phòng đã cho (phòng phải được kiểm tra quyền trước). */
	public PeriodTotals periodTotals(Long ownerId, Collection<Long> roomIds, String period) {
		if (roomIds.isEmpty()) {
			return PeriodTotals.EMPTY;
		}
		InvoiceRepository.PeriodSums sums = invoices.sumByPeriod(ownerId, period, roomIds);
		if (sums == null || sums.getBilled() == null) {
			return PeriodTotals.EMPTY;
		}
		return new PeriodTotals(sums.getBilled(), sums.getPaid() == null ? BigDecimal.ZERO : sums.getPaid());
	}

	public InvoiceDetailResponse get(Long ownerId, Long invoiceId) {
		Invoice invoice = invoices.findByIdAndOwnerId(invoiceId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("INVOICE_NOT_FOUND", "Không tìm thấy hóa đơn"));
		Room room = rooms.requireOwned(ownerId, invoice.getRoomId());
		return InvoiceDetailResponse.from(invoice, room.getCode(),
				invoices.findNextPeriod(ownerId, invoice.getContractId(), invoice.getPeriod()));
	}

	/** Tính (và tùy chọn ghi) hóa đơn cuối của hợp đồng kết thúc tại {@code endDate}. */
	private SettlementFigures settle(Long ownerId, Long contractId, LocalDate endDate, boolean write,
			boolean allowMissingMeters) {
		Contract contract = contracts.findByIdAndOwnerId(contractId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("CONTRACT_NOT_FOUND", "Không tìm thấy hợp đồng"));
		Room room = rooms.requireOwned(ownerId, contract.getRoomId());
		YearMonth month = YearMonth.from(endDate);
		List<ServiceItem> serviceList = services.findAllByProperty(ownerId, room.getPropertyId());
		Map<ServiceType, BigDecimal> consumption = consumptionByRoom(ownerId, month, List.of(room.getId()),
				serviceList).getOrDefault(room.getId(), Map.of());
		List<Invoice> all = invoices.findByOwnerIdAndContractIdIn(ownerId, List.of(contractId));
		Optional<Invoice> existing = all.stream().filter(i -> i.getPeriod().equals(month.toString())).findFirst();

		Draft draft = calculate(contract, month, endDate, serviceList, roomPrices.forRoom(ownerId, room.getId()),
				consumption,
				links.findByIdContractId(contractId).size(), previousDebt(all, month));
		if (!draft.missingMeters().isEmpty() && !allowMissingMeters) {
			throw new BusinessException(HttpStatus.CONFLICT, "MISSING_METER_READINGS",
					"Chưa có chỉ số điện nước kỳ " + month + " để tính hóa đơn cuối. Hãy chốt chỉ số trước, "
							+ "hoặc chọn tạo hóa đơn tạm không có dòng điện nước",
					List.of(new FieldError("allowMissingMeters", missingMessage(room, draft))));
		}

		BigDecimal finalTotal;
		BigDecimal finalOutstanding;
		Long finalInvoiceId = existing.map(Invoice::getId).orElse(null);
		if (existing.isPresent() && existing.get().getPaidAmount().signum() > 0) {
			// Đã thu tiền kỳ cuối thì không tính lại, giữ nguyên số đã lập.
			finalTotal = existing.get().getTotalAmount();
			finalOutstanding = existing.get().outstanding();
		} else {
			finalTotal = draft.total();
			finalOutstanding = draft.total();
			if (write) {
				if (existing.isPresent()) {
					existing.get().replaceDraft(draft, dueDate(month, contract));
				} else {
					finalInvoiceId = invoices.save(new Invoice(ownerId, contractId, room.getId(), month.toString(),
							dueDate(month, contract), draft)).getId();
				}
			}
		}
		// Hóa đơn cuối đã mang theo công nợ kỳ trước (dòng DEBT), nên số còn phải thu chỉ là của hóa đơn này.
		List<String> missing = draft.missingMeters().isEmpty() ? List.of()
				: List.of(missingMessage(room, draft));
		return new SettlementFigures(finalTotal, finalOutstanding, missing, finalInvoiceId);
	}

	private Draft calculate(Contract contract, YearMonth month, LocalDate endDate, List<ServiceItem> serviceList,
			Map<Long, BigDecimal> unitPriceByServiceId, Map<ServiceType, BigDecimal> consumption, long tenantCount,
			BigDecimal previousDebt) {
		List<BillableService> priced = serviceList.stream()
				.map(service -> new BillableService(service.getType(), service.getName(), service.getUnit(),
						unitPriceByServiceId.getOrDefault(service.getId(), service.getUnitPrice())))
				.toList();
		return InvoiceCalculator.calculate(new Input(month, contract.getRentPrice(), contract.getStartDate(),
				endDate, (int) tenantCount, previousDebt, priced, consumption));
	}

	/**
	 * Công nợ chuyển sang kỳ đang xét: số còn thiếu của hóa đơn gần nhất trước kỳ đó.
	 * Hóa đơn đó đã mang theo toàn bộ nợ trước nó, nên không cộng thêm các hóa đơn cũ hơn (tránh tính trùng).
	 */
	private static BigDecimal previousDebt(Collection<Invoice> contractInvoices, YearMonth month) {
		return contractInvoices.stream()
				.filter(i -> YearMonth.parse(i.getPeriod()).isBefore(month))
				.max(Comparator.comparing(Invoice::getPeriod))
				.map(Invoice::outstanding)
				.orElse(BigDecimal.ZERO);
	}

	private static boolean hasLaterInvoice(Collection<Invoice> contractInvoices, YearMonth month) {
		return contractInvoices.stream().anyMatch(i -> YearMonth.parse(i.getPeriod()).isAfter(month));
	}

	/** Chỉ số tiêu thụ điện/nước của từng phòng trong kỳ, theo loại dịch vụ. */
	private Map<Long, Map<ServiceType, BigDecimal>> consumptionByRoom(Long ownerId, YearMonth month,
			List<Long> roomIds, List<ServiceItem> serviceList) {
		if (roomIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, ServiceType> typeByServiceId = serviceList.stream()
				.filter(s -> s.getType().isMetered())
				.collect(Collectors.toMap(ServiceItem::getId, ServiceItem::getType));
		Map<Long, Map<ServiceType, BigDecimal>> result = new HashMap<>();
		for (MeterReading reading : readings.findByOwnerIdAndPeriodAndRoomIdIn(ownerId, month.toString(), roomIds)) {
			ServiceType type = typeByServiceId.get(reading.getServiceId());
			if (type != null) {
				result.computeIfAbsent(reading.getRoomId(), k -> new HashMap<>())
						.put(type, reading.consumption());
			}
		}
		return result;
	}

	private Map<Long, Long> tenantCounts(Collection<Long> contractIds) {
		if (contractIds.isEmpty()) {
			return Map.of();
		}
		return links.findByIdContractIdIn(contractIds).stream()
				.collect(Collectors.groupingBy(link -> link.getId().contractId(), Collectors.counting()));
	}

	/** Hóa đơn mới nhất của mỗi hợp đồng. Chỉ các hóa đơn này còn giữ công nợ thật, các kỳ trước đã chuyển đi. */
	static List<Invoice> latestPerContract(Collection<Invoice> all) {
		return all.stream()
				.collect(Collectors.groupingBy(Invoice::getContractId,
						Collectors.maxBy(Comparator.comparing(Invoice::getPeriod))))
				.values().stream()
				.flatMap(Optional::stream)
				.toList();
	}

	private static boolean overlaps(Contract contract, YearMonth month) {
		return !contract.getStartDate().isAfter(month.atEndOfMonth())
				&& (contract.getEndDate() == null || !contract.getEndDate().isBefore(month.atDay(1)));
	}

	/** Hạn thanh toán: ngày chốt hóa đơn của tháng sau. */
	private static LocalDate dueDate(YearMonth month, Contract contract) {
		return month.plusMonths(1).atDay(contract.getBillingDay());
	}

	private YearMonth requirePeriod(String raw) {
		YearMonth month = Period.parse(raw)
				.orElseThrow(() -> BusinessException.badRequest("INVALID_PERIOD", "Kỳ phải có dạng YYYY-MM"));
		if (month.isAfter(Period.current(clock))) {
			throw BusinessException.badRequest("PERIOD_IN_FUTURE", "Không thể lập hóa đơn cho kỳ trong tương lai");
		}
		return month;
	}

	private record Planned(Contract contract, Room room, Draft draft) {
	}

	private static String missingMessage(Planned p) {
		return missingMessage(p.room(), p.draft());
	}

	private static String missingMessage(Room room, Draft draft) {
		return "Phòng " + room.getCode() + " chưa có chỉ số " + String.join(", ", draft.missingMeters());
	}

}
