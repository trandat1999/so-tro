package vn.sotro.contract;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.common.PageParams;
import vn.sotro.common.PageResponse;
import vn.sotro.contract.ContractTenant.ContractTenantId;
import vn.sotro.contract.ContractBillingPort.SettlementFigures;
import vn.sotro.contract.dto.ContractCreateRequest;
import vn.sotro.contract.dto.ContractResponse;
import vn.sotro.contract.dto.ContractTenantResponse;
import vn.sotro.contract.dto.ContractUpdateRequest;
import vn.sotro.contract.dto.EndContractRequest;
import vn.sotro.contract.dto.EndContractResponse;
import vn.sotro.contract.dto.SettlementResponse;
import vn.sotro.payment.PaymentService;
import vn.sotro.room.Room;
import vn.sotro.room.RoomService;
import vn.sotro.tenant.Tenant;
import vn.sotro.tenant.TenantService;

@Service
@Transactional(readOnly = true)
public class ContractService {

	/** Giá trị không tồn tại trong bảng contract (id bắt đầu từ 1), dùng khi kiểm tra khách của hợp đồng mới. */
	private static final long NO_CONTRACT = 0L;
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "startDate").and(Sort.by(Sort.Direction.DESC, "id"));

	private final ContractRepository contracts;
	private final ContractTenantRepository links;
	private final RoomService rooms;
	private final TenantService tenants;
	private final ContractBillingPort billing;
	private final PaymentService payments;
	private final Clock clock;

	public ContractService(ContractRepository contracts, ContractTenantRepository links, RoomService rooms,
			TenantService tenants, ContractBillingPort billing, PaymentService payments, Clock clock) {
		this.contracts = contracts;
		this.links = links;
		this.rooms = rooms;
		this.tenants = tenants;
		this.billing = billing;
		this.payments = payments;
		this.clock = clock;
	}

	public PageResponse<ContractResponse> list(Long ownerId, Long roomId, ContractStatus status, Pageable pageable) {
		Specification<Contract> spec = (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), ownerId));
			if (roomId != null) {
				predicates.add(cb.equal(root.get("roomId"), roomId));
			}
			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
		Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
		Page<Contract> page = contracts.findAll(spec, sorted);
		return new PageResponse<>(toResponses(ownerId, page.getContent()), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

	public ContractResponse get(Long ownerId, Long contractId) {
		return toResponses(ownerId, List.of(requireOwned(ownerId, contractId))).getFirst();
	}

	@Transactional
	public ContractResponse create(Long ownerId, ContractCreateRequest request) {
		Room room = rooms.requireOwned(ownerId, request.roomId());
		if (contracts.existsByOwnerIdAndRoomIdAndStatus(ownerId, room.getId(), ContractStatus.ACTIVE)) {
			throw BusinessException.conflict("CONTRACT_ALREADY_ACTIVE", "Phòng này đã có hợp đồng đang hiệu lực");
		}
		requireValidPlannedEndDate(request.startDate(), request.plannedEndDate());
		List<Long> tenantIds = distinctTenantIds(request.tenantIds(), request.representativeTenantId());
		requireTenantsExist(ownerId, tenantIds);
		requireTenantsFree(ownerId, tenantIds, NO_CONTRACT);

		rooms.occupy(room);
		Contract contract = contracts.save(new Contract(ownerId, room.getId(), request.startDate(),
				request.rentPrice(), request.deposit(), request.billingDay(), request.plannedEndDate()));
		links.saveAll(linksFor(ownerId, contract.getId(), tenantIds, request.representativeTenantId()));
		return toResponses(ownerId, List.of(contract)).getFirst();
	}

	@Transactional
	public ContractResponse update(Long ownerId, Long contractId, ContractUpdateRequest request) {
		Contract contract = requireOwned(ownerId, contractId);
		requireActive(contract);
		requireValidPlannedEndDate(contract.getStartDate(), request.plannedEndDate());
		List<Long> tenantIds = distinctTenantIds(request.tenantIds(), request.representativeTenantId());
		requireTenantsExist(ownerId, tenantIds);
		requireTenantsFree(ownerId, tenantIds, contract.getId());

		contract.update(request.rentPrice(), request.deposit(), request.billingDay(), request.plannedEndDate());
		// Xóa rồi flush trước khi chèn lại: tránh xung đột khóa chính và chỉ mục "một người đại diện".
		List<ContractTenant> previous = links.findByIdContractId(contract.getId());
		links.deleteAll(previous);
		links.flush();
		links.saveAll(linksFor(ownerId, contract.getId(), tenantIds, request.representativeTenantId()));
		return toResponses(ownerId, List.of(contract)).getFirst();
	}

	/**
	 * Xem trước quyết toán của hợp đồng đang hiệu lực, không ghi dữ liệu.
	 * Hóa đơn cuối được tính đúng như khi kết thúc thật (tiền phòng theo ngày, điện nước đến ngày trả, nợ cũ).
	 */
	public SettlementResponse previewSettlement(Long ownerId, Long contractId, LocalDate endDate,
			BigDecimal otherCharges) {
		Contract contract = requireOwned(ownerId, contractId);
		requireActive(contract);
		requireValidEndDate(contract, endDate);
		BigDecimal charges = requireValidCharges(otherCharges);
		return settlement(contract, endDate, charges, billing.previewEnd(ownerId, contractId, endDate));
	}

	/**
	 * Kết thúc hợp đồng: đặt ngày trả, lập hóa đơn cuối, trả phòng về trống, tính tiền cọc hoàn lại.
	 * Thiếu chỉ số điện nước kỳ trả mà không cho phép thì cả thao tác bị hủy.
	 */
	@Transactional
	public EndContractResponse end(Long ownerId, Long contractId, EndContractRequest request) {
		Contract contract = requireOwned(ownerId, contractId);
		requireActive(contract);
		requireValidEndDate(contract, request.endDate());
		BigDecimal charges = requireValidCharges(request.otherCharges());

		Room room = rooms.requireOwned(ownerId, contract.getRoomId());
		contract.end(request.endDate(), clock.instant());
		rooms.vacate(room);
		SettlementFigures figures = billing.finalizeEnd(ownerId, contractId, request.endDate(),
				Boolean.TRUE.equals(request.allowMissingMeters()));
		// Tiền cọc trừ vào hóa đơn cuối trước, phần còn lại (nếu có) mới là tiền hoàn lại.
		payments.applyDeposit(ownerId, figures.finalInvoiceId(), depositApplied(contract, figures));
		ContractResponse response = toResponses(ownerId, List.of(contract)).getFirst();
		return new EndContractResponse(response, settlement(contract, request.endDate(), charges, figures));
	}

	/**
	 * Hợp đồng đang hiệu lực của các phòng đã cho có ngày dự kiến hết hạn trong [from, to], sớm nhất trước.
	 * Phòng phải được kiểm tra quyền sở hữu trước khi gọi.
	 */
	public List<ExpiringContract> findExpiring(Long ownerId, List<Long> roomIds, LocalDate from, LocalDate to) {
		if (roomIds.isEmpty()) {
			return List.of();
		}
		List<Contract> found = contracts
				.findByOwnerIdAndRoomIdInAndStatusAndPlannedEndDateBetweenOrderByPlannedEndDateAscIdAsc(ownerId,
						roomIds, ContractStatus.ACTIVE, from, to);
		if (found.isEmpty()) {
			return List.of();
		}
		List<ContractTenant> representatives = links
				.findByIdContractIdIn(found.stream().map(Contract::getId).toList()).stream()
				.filter(ContractTenant::isRepresentative).toList();
		Map<Long, Tenant> tenantById = tenants.findOwnedByIds(ownerId,
				representatives.stream().map(link -> link.getId().tenantId()).toList());
		Map<Long, String> nameByContract = representatives.stream().collect(Collectors.toMap(
				link -> link.getId().contractId(), link -> tenantById.get(link.getId().tenantId()).getFullName()));
		return found.stream()
				.map(c -> new ExpiringContract(c.getId(), c.getRoomId(), nameByContract.get(c.getId()),
						c.getPlannedEndDate(), c.getRentPrice()))
				.toList();
	}

	/**
	 * Mọi khách đang ở (thuộc hợp đồng đang hiệu lực) của cơ sở, theo thứ tự phòng, người đại diện trước.
	 * Ném 404 nếu cơ sở không thuộc chủ trọ.
	 */
	public List<ActiveResident> findActiveResidents(Long ownerId, Long propertyId) {
		List<Room> roomList = rooms.listAll(ownerId, propertyId);
		if (roomList.isEmpty()) {
			return List.of();
		}
		Map<Long, Room> roomById = roomList.stream().collect(Collectors.toMap(Room::getId, r -> r));
		Map<Long, Contract> contractById = contracts.findByOwnerIdAndRoomIdIn(ownerId, roomById.keySet()).stream()
				.filter(Contract::isActive).collect(Collectors.toMap(Contract::getId, c -> c));
		if (contractById.isEmpty()) {
			return List.of();
		}
		List<ContractTenant> allLinks = links.findByIdContractIdIn(contractById.keySet());
		Map<Long, Tenant> tenantById = tenants.findOwnedByIds(ownerId,
				allLinks.stream().map(link -> link.getId().tenantId()).distinct().toList());
		List<Long> roomOrder = roomList.stream().map(Room::getId).toList();
		return allLinks.stream()
				.sorted(Comparator
						.comparing((ContractTenant link) -> roomOrder
								.indexOf(contractById.get(link.getId().contractId()).getRoomId()))
						.thenComparing(ContractTenant::isRepresentative, Comparator.reverseOrder())
						.thenComparing(link -> tenantById.get(link.getId().tenantId()).getFullName()))
				.map(link -> {
					Contract contract = contractById.get(link.getId().contractId());
					return new ActiveResident(tenantById.get(link.getId().tenantId()),
							roomById.get(contract.getRoomId()).getCode(), contract.getStartDate());
				})
				.toList();
	}

	/** Hủy hợp đồng (xóa mềm). Nếu đang hiệu lực thì trả phòng về trống. Đã có hóa đơn thì không hủy được. */
	@Transactional
	public void delete(Long ownerId, Long contractId) {
		Contract contract = requireOwned(ownerId, contractId);
		if (billing.hasInvoices(ownerId, contractId)) {
			throw BusinessException.conflict("CONTRACT_HAS_INVOICES",
					"Hợp đồng đã có hóa đơn nên không thể hủy. Hãy kết thúc hợp đồng thay vì hủy");
		}
		if (contract.isActive()) {
			rooms.vacate(rooms.requireOwned(ownerId, contract.getRoomId()));
		}
		contract.softDelete(clock.instant());
	}

	/** Phần tiền cọc trừ vào hóa đơn cuối: không quá cọc và không quá số còn nợ của hóa đơn. */
	private static BigDecimal depositApplied(Contract contract, SettlementFigures figures) {
		return contract.getDeposit().min(figures.outstandingAmount()).max(BigDecimal.ZERO);
	}

	private SettlementResponse settlement(Contract contract, LocalDate endDate, BigDecimal charges,
			SettlementFigures figures) {
		BigDecimal applied = depositApplied(contract, figures);
		BigDecimal refund = contract.getDeposit().subtract(applied).subtract(charges);
		return new SettlementResponse(endDate, figures.finalInvoiceTotal(), figures.outstandingAmount(),
				contract.getDeposit(), applied, charges, refund, figures.missingMeters());
	}

	private static void requireValidPlannedEndDate(LocalDate startDate, LocalDate plannedEndDate) {
		if (plannedEndDate != null && plannedEndDate.isBefore(startDate)) {
			throw BusinessException.badRequest("INVALID_PLANNED_END_DATE",
					"Ngày dự kiến hết hạn không được trước ngày bắt đầu hợp đồng");
		}
	}

	private static void requireValidEndDate(Contract contract, LocalDate endDate) {
		if (endDate == null || endDate.isBefore(contract.getStartDate())) {
			throw BusinessException.badRequest("INVALID_END_DATE",
					"Ngày trả phòng không được trước ngày bắt đầu hợp đồng");
		}
	}

	private static BigDecimal requireValidCharges(BigDecimal otherCharges) {
		BigDecimal charges = otherCharges == null ? BigDecimal.ZERO : otherCharges;
		if (charges.signum() < 0) {
			throw BusinessException.badRequest("INVALID_AMOUNT", "Chi phí khác không được âm");
		}
		return charges;
	}

	private Contract requireOwned(Long ownerId, Long contractId) {
		return contracts.findByIdAndOwnerId(contractId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("CONTRACT_NOT_FOUND", "Không tìm thấy hợp đồng"));
	}

	private void requireActive(Contract contract) {
		if (!contract.isActive()) {
			throw BusinessException.conflict("CONTRACT_NOT_ACTIVE", "Hợp đồng đã kết thúc, không thể thay đổi");
		}
	}

	private List<Long> distinctTenantIds(List<Long> ids, Long representativeId) {
		List<Long> distinct = ids.stream().distinct().toList();
		if (!distinct.contains(representativeId)) {
			throw BusinessException.badRequest("REPRESENTATIVE_NOT_IN_TENANTS",
					"Người đại diện phải nằm trong danh sách khách thuê");
		}
		return distinct;
	}

	private void requireTenantsExist(Long ownerId, List<Long> tenantIds) {
		if (tenants.findOwnedByIds(ownerId, tenantIds).size() != tenantIds.size()) {
			throw BusinessException.notFound("TENANT_NOT_FOUND", "Có khách thuê không tồn tại");
		}
	}

	private void requireTenantsFree(Long ownerId, List<Long> tenantIds, Long contractId) {
		List<Long> busy = links.findTenantIdsInOtherActiveContracts(ownerId, tenantIds, contractId,
				ContractStatus.ACTIVE);
		if (!busy.isEmpty()) {
			throw BusinessException.conflict("TENANT_ALREADY_IN_CONTRACT",
					"Có khách đang thuê phòng khác, hãy kết thúc hợp đồng đó trước");
		}
	}

	private List<ContractTenant> linksFor(Long ownerId, Long contractId, List<Long> tenantIds, Long representativeId) {
		return tenantIds.stream()
				.map(tenantId -> new ContractTenant(ownerId, contractId, tenantId, tenantId.equals(representativeId)))
				.toList();
	}

	/** Gom dữ liệu theo lô để tránh truy vấn lặp cho từng hợp đồng. */
	private List<ContractResponse> toResponses(Long ownerId, List<Contract> contractList) {
		if (contractList.isEmpty()) {
			return List.of();
		}
		Map<Long, Room> roomById = rooms.findOwnedByIds(ownerId,
				contractList.stream().map(Contract::getRoomId).distinct().toList());
		List<ContractTenant> allLinks = links.findByIdContractIdIn(
				contractList.stream().map(Contract::getId).toList());
		Map<Long, Tenant> tenantById = tenants.findOwnedByIds(ownerId,
				allLinks.stream().map(link -> link.getId().tenantId()).distinct().toList());

		Map<Long, List<ContractTenantResponse>> tenantsByContract = allLinks.stream()
				.collect(Collectors.groupingBy(link -> link.getId().contractId(),
						Collectors.mapping(link -> toTenantResponse(link, tenantById), Collectors.toList())));

		return contractList.stream()
				.map(contract -> ContractResponse.of(contract,
						roomById.get(contract.getRoomId()).getCode(),
						tenantsByContract.getOrDefault(contract.getId(), List.of()).stream()
								.sorted(Comparator.comparing(ContractTenantResponse::representative).reversed()
										.thenComparing(ContractTenantResponse::fullName))
								.toList()))
				.toList();
	}

	private ContractTenantResponse toTenantResponse(ContractTenant link, Map<Long, Tenant> tenantById) {
		ContractTenantId id = link.getId();
		Tenant tenant = tenantById.get(id.tenantId());
		return new ContractTenantResponse(id.tenantId(), tenant.getFullName(), tenant.getPhone(),
				link.isRepresentative());
	}

}
