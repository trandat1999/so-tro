package vn.sotro.room;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.common.PageResponse;
import vn.sotro.common.Texts;
import vn.sotro.property.PropertyService;
import vn.sotro.room.dto.RoomRequest;
import vn.sotro.room.dto.RoomResponse;

@Service
@Transactional(readOnly = true)
public class RoomService {

	private final RoomRepository rooms;
	private final PropertyService properties;
	private final List<RoomDeletionGuard> deletionGuards;

	public RoomService(RoomRepository rooms, PropertyService properties, List<RoomDeletionGuard> deletionGuards) {
		this.rooms = rooms;
		this.properties = properties;
		this.deletionGuards = deletionGuards;
	}

	/** Lấy phòng thuộc chủ trọ (không cần biết cơ sở), hoặc ném 404. Dùng cho feature hợp đồng. */
	public Room requireOwned(Long ownerId, Long roomId) {
		return rooms.findByIdAndOwnerId(roomId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("ROOM_NOT_FOUND", "Không tìm thấy phòng"));
	}

	/** Phòng thuộc đúng cơ sở của chủ trọ, hoặc 404. */
	public Room requireInProperty(Long ownerId, Long propertyId, Long roomId) {
		return requireRoom(ownerId, propertyId, roomId);
	}

	/** Toàn bộ phòng của cơ sở, không phân trang (chủ trọ nhỏ có 5-50 phòng). Dùng cho bảng nhập chỉ số. */
	public List<Room> listAll(Long ownerId, Long propertyId) {
		properties.requireOwned(ownerId, propertyId);
		return rooms.findAllByOwnerIdAndPropertyIdOrderByFloorAscCodeAsc(ownerId, propertyId);
	}

	/** Lấy nhiều phòng cùng lúc theo id. Id không thuộc chủ trọ sẽ không xuất hiện trong kết quả. */
	public Map<Long, Room> findOwnedByIds(Long ownerId, Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return rooms.findByOwnerIdAndIdIn(ownerId, ids).stream()
				.collect(Collectors.toMap(Room::getId, Function.identity()));
	}

	/** Đặt phòng sang "đang ở" khi có hợp đồng mới. Chỉ phòng trống mới được cho thuê. */
	@Transactional
	public void occupy(Room room) {
		if (room.getStatus() != RoomStatus.EMPTY) {
			throw BusinessException.conflict("ROOM_NOT_EMPTY",
					"Phòng " + room.getCode() + " đang không trống, không thể cho thuê");
		}
		room.changeStatus(RoomStatus.OCCUPIED);
	}

	/** Trả phòng về "trống" khi hợp đồng kết thúc hoặc bị xóa. */
	@Transactional
	public void vacate(Room room) {
		room.changeStatus(RoomStatus.EMPTY);
	}

	public PageResponse<RoomResponse> list(Long ownerId, Long propertyId, RoomStatus status, Pageable pageable) {
		properties.requireOwned(ownerId, propertyId);
		Page<Room> page = status == null
				? rooms.findByOwnerIdAndPropertyIdOrderByFloorAscCodeAsc(ownerId, propertyId, pageable)
				: rooms.findByOwnerIdAndPropertyIdAndStatusOrderByFloorAscCodeAsc(ownerId, propertyId, status, pageable);
		return PageResponse.of(page, RoomResponse::from);
	}

	public RoomResponse get(Long ownerId, Long propertyId, Long roomId) {
		return RoomResponse.from(requireRoom(ownerId, propertyId, roomId));
	}

	@Transactional
	public RoomResponse create(Long ownerId, Long propertyId, RoomRequest request) {
		properties.requireOwned(ownerId, propertyId);
		String code = request.code().trim();
		if (rooms.existsByPropertyIdAndCode(propertyId, code)) {
			throw codeAlreadyExists(code);
		}
		Room room = new Room(ownerId, propertyId, code, request.floor(), request.area(), request.basePrice(),
				initialStatus(request.status()), Texts.blankToNull(request.note()));
		return RoomResponse.from(rooms.save(room));
	}

	@Transactional
	public RoomResponse update(Long ownerId, Long propertyId, Long roomId, RoomRequest request) {
		Room room = requireRoom(ownerId, propertyId, roomId);
		String code = request.code().trim();
		if (rooms.existsByPropertyIdAndCodeAndIdNot(propertyId, code, roomId)) {
			throw codeAlreadyExists(code);
		}
		applyStatusChange(room, request.status());
		room.updateDetails(code, request.floor(), request.area(), request.basePrice(),
				Texts.blankToNull(request.note()));
		return RoomResponse.from(room);
	}

	@Transactional
	public void delete(Long ownerId, Long propertyId, Long roomId) {
		Room room = requireRoom(ownerId, propertyId, roomId);
		if (room.isOccupied()) {
			throw BusinessException.conflict("ROOM_OCCUPIED", "Phòng đang có người ở, không thể xóa");
		}
		deletionGuards.forEach(guard -> guard.assertDeletable(ownerId, roomId));
		rooms.delete(room);
	}

	private Room requireRoom(Long ownerId, Long propertyId, Long roomId) {
		return rooms.findByIdAndOwnerIdAndPropertyId(roomId, ownerId, propertyId)
				.orElseThrow(() -> BusinessException.notFound("ROOM_NOT_FOUND", "Không tìm thấy phòng"));
	}

	/** Phòng mới chỉ có thể "trống" hoặc "bảo trì"; "đang ở" do hợp đồng quyết định. */
	private RoomStatus initialStatus(RoomStatus requested) {
		RoomStatus status = requested == null ? RoomStatus.EMPTY : requested;
		if (status == RoomStatus.OCCUPIED) {
			throw occupiedIsAutomatic();
		}
		return status;
	}

	/** Quy tắc đổi trạng thái thủ công: không đụng vào phòng đang có người ở, và không tự đặt "đang ở". */
	private void applyStatusChange(Room room, RoomStatus requested) {
		if (requested == null || requested == room.getStatus()) {
			return;
		}
		if (room.isOccupied()) {
			throw BusinessException.conflict("ROOM_OCCUPIED",
					"Phòng đang có người ở, hãy kết thúc hợp đồng trước khi đổi trạng thái");
		}
		if (requested == RoomStatus.OCCUPIED) {
			throw occupiedIsAutomatic();
		}
		room.changeStatus(requested);
	}

	private BusinessException occupiedIsAutomatic() {
		return BusinessException.badRequest("ROOM_STATUS_NOT_ALLOWED",
				"Trạng thái \"Đang ở\" được cập nhật tự động khi tạo hợp đồng");
	}

	private BusinessException codeAlreadyExists(String code) {
		return BusinessException.conflict("ROOM_CODE_EXISTS", "Mã phòng " + code + " đã có trong cơ sở này");
	}

}
