package vn.sotro.room;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.sotro.support.IntegrationTest;

class RoomApiTest extends IntegrationTest {

	private static final String ROOMS = "/api/v1/properties/{propertyId}/rooms";
	private static final String ROOM = "/api/v1/properties/{propertyId}/rooms/{roomId}";

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void createRoomDefaultsToEmpty() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, ROOMS, body("code", " P101 ", "floor", 1, "area", 25.5, "basePrice", 2_500_000, "note", "Gần cầu thang"),
				propertyId)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.code").value("P101"))
				.andExpect(jsonPath("$.status").value("EMPTY"))
				.andExpect(jsonPath("$.basePrice").value(2_500_000))
				.andExpect(jsonPath("$.area").value(25.5))
				.andExpect(jsonPath("$.propertyId").value(propertyId));
	}

	@Test
	void duplicateCodeIsRejectedWithinPropertyButAllowedInAnother() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyA = createProperty(owner, "Dãy A");
		long propertyB = createProperty(owner, "Dãy B");
		createRoom(owner, propertyA, "P101", 1);

		postAs(owner, ROOMS, body("code", "P101", "floor", 2, "basePrice", 1_000_000), propertyA)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_CODE_EXISTS"));
		postAs(owner, ROOMS, body("code", "P101", "floor", 1, "basePrice", 1_000_000), propertyB)
				.andExpect(status().isCreated());
	}

	@Test
	void newRoomCannotBeCreatedAsOccupied() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, ROOMS, body("code", "P101", "floor", 1, "basePrice", 1_000_000, "status", "OCCUPIED"), propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ROOM_STATUS_NOT_ALLOWED"));
	}

	@Test
	void createValidatesInput() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, ROOMS, body("code", "", "floor", 0, "basePrice", -1), propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("code")))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("floor")))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("basePrice")));
	}

	@Test
	void priceWithDecimalPartIsRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, ROOMS, body("code", "P101", "floor", 1, "basePrice", 1500.5), propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("basePrice"));
	}

	@Test
	void listIsOrderedByFloorThenCodeAndCanBeFilteredByStatus() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		createRoom(owner, propertyId, "P201", 2);
		createRoom(owner, propertyId, "P102", 1);
		createRoom(owner, propertyId, "P101", 1);
		postAs(owner, ROOMS, body("code", "P103", "floor", 1, "basePrice", 1_000_000, "status", "MAINTENANCE"),
				propertyId).andExpect(status().isCreated());

		getAs(owner, ROOMS, propertyId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(4))
				.andExpect(jsonPath("$.content[*].code").value(contains("P101", "P102", "P103", "P201")));
		getAs(owner, ROOMS + "?status=MAINTENANCE", propertyId)
				.andExpect(jsonPath("$.content[*].code").value(contains("P103")));
		getAs(owner, ROOMS + "?status=KHONG_HOP_LE", propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
	}

	@Test
	void updateChangesDetailsAndAllowsEmptyToMaintenance() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);

		putAs(owner, ROOM, body("code", "P101A", "floor", 2, "basePrice", 3_000_000, "status", "MAINTENANCE"),
				propertyId, roomId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value("P101A"))
				.andExpect(jsonPath("$.floor").value(2))
				.andExpect(jsonPath("$.basePrice").value(3_000_000))
				.andExpect(jsonPath("$.status").value("MAINTENANCE"));
	}

	@Test
	void updateWithoutStatusKeepsCurrentStatus() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);

		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 1_800_000), propertyId, roomId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("EMPTY"));
	}

	@Test
	void updateCannotSetOccupiedManually() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);

		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 1_000_000, "status", "OCCUPIED"),
				propertyId, roomId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ROOM_STATUS_NOT_ALLOWED"));
	}

	@Test
	void updateRejectsCodeUsedByAnotherRoom() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		createRoom(owner, propertyId, "P101", 1);
		long second = createRoom(owner, propertyId, "P102", 1);

		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 1_000_000), propertyId, second)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_CODE_EXISTS"));
	}

	@Test
	void occupiedRoomCannotChangeStatusOrBeDeleted() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		// Hợp đồng chưa có ở giai đoạn này nên đặt trạng thái "đang ở" trực tiếp trong database.
		jdbc.update("update room set status = 'OCCUPIED' where id = ?", roomId);

		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 1_000_000, "status", "EMPTY"),
				propertyId, roomId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_OCCUPIED"));
		deleteAs(owner, ROOM, propertyId, roomId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_OCCUPIED"));

		// Vẫn sửa được thông tin khác (ví dụ giá) khi phòng đang có người ở và giữ nguyên trạng thái.
		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 2_200_000, "status", "OCCUPIED"),
				propertyId, roomId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.basePrice").value(2_200_000))
				.andExpect(jsonPath("$.status").value("OCCUPIED"));
	}

	@Test
	void deleteRemovesRoom() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);

		deleteAs(owner, ROOM, propertyId, roomId).andExpect(status().isNoContent());
		getAs(owner, ROOM, propertyId, roomId)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
	}

	@Test
	void otherOwnerCannotAccessRoomsOfAnotherOwner() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		long propertyOfA = createProperty(a, "Dãy A");
		long roomOfA = createRoom(a, propertyOfA, "P101", 1);

		getAs(b, ROOMS, propertyOfA).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROPERTY_NOT_FOUND"));
		postAs(b, ROOMS, body("code", "X1", "floor", 1, "basePrice", 1_000_000), propertyOfA)
				.andExpect(status().isNotFound());
		getAs(b, ROOM, propertyOfA, roomOfA).andExpect(status().isNotFound());
		putAs(b, ROOM, body("code", "HACK", "floor", 1, "basePrice", 1), propertyOfA, roomOfA)
				.andExpect(status().isNotFound());
		deleteAs(b, ROOM, propertyOfA, roomOfA).andExpect(status().isNotFound());

		// Chủ B dùng property của chính mình nhưng đoán id phòng của chủ A: vẫn không thấy.
		long propertyOfB = createProperty(b, "Dãy B");
		getAs(b, ROOM, propertyOfB, roomOfA).andExpect(status().isNotFound());

		// Phòng của chủ A còn nguyên.
		getAs(a, ROOM, propertyOfA, roomOfA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.code").value("P101"));
	}

	@Test
	void roomIsNotReachableThroughAnotherPropertyOfTheSameOwner() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyA = createProperty(owner, "Dãy A");
		long propertyB = createProperty(owner, "Dãy B");
		long roomOfA = createRoom(owner, propertyA, "P101", 1);

		getAs(owner, ROOM, propertyB, roomOfA).andExpect(status().isNotFound());
	}

}
