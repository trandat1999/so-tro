package vn.sotro.room;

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

	public RoomService(RoomRepository rooms, PropertyService properties) {
		this.rooms = rooms;
		this.properties = properties;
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
