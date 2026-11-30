package vn.sotro.contract;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import vn.sotro.support.IntegrationTest;

class ContractApiTest extends IntegrationTest {

	private static final String CONTRACTS = "/api/v1/contracts";
	private static final String CONTRACT = "/api/v1/contracts/{contractId}";
	private static final String ROOM = "/api/v1/properties/{propertyId}/rooms/{roomId}";
	private static final String TENANT = "/api/v1/tenants/{tenantId}";

	@Test
	void createContractOccupiesRoomAndLinksTenantsWithRepresentative() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long binh = createTenant(owner, "Trần Văn Bình");

		createContract(owner, roomId, List.of(an, binh), binh, "2027-03-01", 3_100_000)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("ACTIVE"))
				.andExpect(jsonPath("$.roomCode").value("P101"))
				.andExpect(jsonPath("$.tenants.length()").value(2))
				// Người đại diện được xếp đầu tiên.
				.andExpect(jsonPath("$.tenants[0].tenantId").value(binh))
				.andExpect(jsonPath("$.tenants[0].representative").value(true));

		getAs(owner, ROOM, propertyId, roomId).andExpect(jsonPath("$.status").value("OCCUPIED"));
	}

	@Test
	void roomCanHaveOnlyOneActiveContract() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long binh = createTenant(owner, "Trần Văn Bình");
		createContract(owner, roomId, List.of(an), an, "2027-03-01", 3_000_000).andExpect(status().isCreated());

		createContract(owner, roomId, List.of(binh), binh, "2027-04-01", 3_000_000)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONTRACT_ALREADY_ACTIVE"));
	}

	@Test
	void tenantCannotBeInTwoActiveContracts() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		createContract(owner, roomA, List.of(an), an, "2027-03-01", 3_000_000).andExpect(status().isCreated());

		createContract(owner, roomB, List.of(an), an, "2027-03-01", 3_000_000)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TENANT_ALREADY_IN_CONTRACT"));
	}

	@Test
	void roomInMaintenanceCannotBeRented() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		putAs(owner, ROOM, body("code", "P101", "floor", 1, "basePrice", 2_000_000, "status", "MAINTENANCE"),
				propertyId, roomId).andExpect(status().isOk());
		long an = createTenant(owner, "Nguyễn Văn An");

		createContract(owner, roomId, List.of(an), an, "2027-03-01", 3_000_000)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_NOT_EMPTY"));
	}

	@Test
	void representativeMustBeOneOfTheTenants() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long outsider = createTenant(owner, "Người ngoài");

		createContract(owner, roomId, List.of(an), outsider, "2027-03-01", 3_000_000)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("REPRESENTATIVE_NOT_IN_TENANTS"));
	}

	@Test
	void updateReplacesTenantsAndRepresentativeAndRent() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long binh = createTenant(owner, "Trần Văn Bình");
		long chi = createTenant(owner, "Lê Thị Chi");
		long contractId = read(createContract(owner, roomId, List.of(an, binh), an, "2027-03-01", 3_000_000)
				.andExpect(status().isCreated())).get("id").asLong();

		putAs(owner, CONTRACT, body("rentPrice", 3_500_000, "deposit", 4_000_000, "billingDay", 5,
				"tenantIds", List.of(binh, chi), "representativeTenantId", chi), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rentPrice").value(3_500_000))
				.andExpect(jsonPath("$.billingDay").value(5))
				.andExpect(jsonPath("$.tenants.length()").value(2))
				.andExpect(jsonPath("$.tenants[0].tenantId").value(chi))
				.andExpect(jsonPath("$.tenants[0].representative").value(true))
				.andExpect(jsonPath("$.tenants[*].tenantId").value(hasItem((int) binh)));
	}

	@Test
	void previewSettlementDoesNotChangeContract() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();

		// Ở 11 ngày của tháng 3 (31 ngày): tiền phòng 1.100.000. Cọc 5.000.000 - 1.100.000 = 3.900.000 (không có chi phí khác).
		getAs(owner, CONTRACT + "/settlement?endDate=2027-03-20", contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.finalInvoiceTotal").value(1_100_000))
				.andExpect(jsonPath("$.refundAmount").value(3_900_000));
		// Có chi phí khác 200.000: 5.000.000 - 1.100.000 - 200.000 = 3.700.000.
		getAs(owner, CONTRACT + "/settlement?endDate=2027-03-20&otherCharges=200000", contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.finalInvoiceTotal").value(1_100_000))
				.andExpect(jsonPath("$.refundAmount").value(3_700_000));

		getAs(owner, CONTRACT, contractId).andExpect(jsonPath("$.status").value("ACTIVE"));
		getAs(owner, ROOM, propertyId, roomId).andExpect(jsonPath("$.status").value("OCCUPIED"));
	}

	@Test
	void endingContractSettlesAndReturnsRoomToEmpty() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();

		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 200_000, "allowMissingMeters", true), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.contract.status").value("ENDED"))
				.andExpect(jsonPath("$.contract.endDate").value("2027-03-20"))
				.andExpect(jsonPath("$.contract.endedAt").isNotEmpty());

		getAs(owner, ROOM, propertyId, roomId).andExpect(jsonPath("$.status").value("EMPTY"));
	}

	@Test
	void endedContractCannotBeChangedOrEndedAgain() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isOk());

		putAs(owner, CONTRACT, body("rentPrice", 1, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONTRACT_NOT_ACTIVE"));
		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-25", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONTRACT_NOT_ACTIVE"));
	}

	@Test
	void endDateBeforeStartIsRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();

		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-09", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_END_DATE"));
	}

	@Test
	void deletingActiveContractVacatesRoomAndHidesContract() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();

		deleteAs(owner, CONTRACT, contractId).andExpect(status().isNoContent());

		getAs(owner, CONTRACT, contractId).andExpect(status().isNotFound());
		getAs(owner, ROOM, propertyId, roomId).andExpect(jsonPath("$.status").value("EMPTY"));
		// Hợp đồng đã hủy không chặn việc tạo hợp đồng mới cho phòng.
		createContract(owner, roomId, List.of(an), an, "2027-04-01", 3_100_000).andExpect(status().isCreated());
	}

	@Test
	void roomWithPastContractCannotBeDeleted() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isOk());

		deleteAs(owner, ROOM, propertyId, roomId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_HAS_CONTRACTS"));
	}

	@Test
	void tenantWithPastContractCannotBeDeleted() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isOk());

		deleteAs(owner, TENANT, an)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TENANT_HAS_CONTRACTS"));
	}

	@Test
	void ownerCannotAccessAnotherOwnersContractRoomOrTenants() throws Exception {
		TestOwner owner = registerOwner("Chủ A");
		TestOwner intruder = registerOwner("Chủ B");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isCreated())).get("id").asLong();

		getAs(intruder, CONTRACT, contractId).andExpect(status().isNotFound());
		putAs(intruder, CONTRACT, body("rentPrice", 1, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(an), "representativeTenantId", an), contractId).andExpect(status().isNotFound());
		deleteAs(intruder, CONTRACT, contractId).andExpect(status().isNotFound());
		postAs(intruder, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 0, "allowMissingMeters", true), contractId)
				.andExpect(status().isNotFound());
		getAs(intruder, CONTRACTS).andExpect(jsonPath("$.totalElements").value(0));

		// Chủ B không thể gắn hợp đồng vào phòng hoặc khách của chủ A.
		long intruderTenant = createTenant(intruder, "Khách của B");
		createContract(intruder, roomId, List.of(intruderTenant), intruderTenant, "2027-03-10", 3_100_000)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
		long otherRoom = createRoom(intruder, createProperty(intruder, "Dãy B"), "P201", 2);
		createContract(intruder, otherRoom, List.of(an), an, "2027-03-10", 3_100_000)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TENANT_NOT_FOUND"));

		// Phòng của chủ A vẫn còn đang ở, không bị chủ B làm ảnh hưởng.
		getAs(owner, ROOM, propertyId, roomId).andExpect(jsonPath("$.status").value("OCCUPIED"));
	}

	@Test
	void listFiltersByRoomAndStatus() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long binh = createTenant(owner, "Trần Văn Bình");
		createContract(owner, roomA, List.of(an), an, "2027-03-01", 3_000_000).andExpect(status().isCreated());
		long endedId = read(createContract(owner, roomB, List.of(binh), binh, "2027-03-01", 3_000_000)
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-05", "otherCharges", 0, "allowMissingMeters", true), endedId)
				.andExpect(status().isOk());

		getAs(owner, CONTRACTS + "?roomId=" + roomA)
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].roomCode").value("P101"));
		getAs(owner, CONTRACTS + "?status=ENDED")
				.andExpect(jsonPath("$.content[*].id").value(hasItem((int) endedId)));
		getAs(owner, CONTRACTS + "?status=ACTIVE")
				.andExpect(jsonPath("$.content[*].id").value(org.hamcrest.Matchers.not(hasItem((int) endedId))));
	}

	@Test
	void plannedEndDateIsOptionalAndReturned() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long binh = createTenant(owner, "Trần Văn Bình");

		createContract(owner, roomA, List.of(an), an, "2027-03-01", 3_000_000)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.plannedEndDate").doesNotExist());
		long withPlanned = read(postAs(owner, CONTRACTS, body("roomId", roomB, "startDate", "2027-03-01",
				"plannedEndDate", "2028-03-01", "rentPrice", 3_000_000, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(binh), "representativeTenantId", binh))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.plannedEndDate").value("2028-03-01"))
				// Ngày dự kiến không phải ngày trả phòng thực tế.
				.andExpect(jsonPath("$.endDate").doesNotExist())).get("id").asLong();

		getAs(owner, CONTRACT, withPlanned).andExpect(jsonPath("$.plannedEndDate").value("2028-03-01"));
	}

	@Test
	void plannedEndDateBeforeStartDateIsRejectedOnCreateAndUpdate() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");

		postAs(owner, CONTRACTS, body("roomId", roomId, "startDate", "2027-03-10", "plannedEndDate", "2027-03-09",
				"rentPrice", 3_000_000, "deposit", 0, "billingDay", 1, "tenantIds", List.of(an),
				"representativeTenantId", an))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PLANNED_END_DATE"));
		// Bằng ngày bắt đầu thì hợp lệ.
		long contractId = read(postAs(owner, CONTRACTS, body("roomId", roomId, "startDate", "2027-03-10",
				"plannedEndDate", "2027-03-10", "rentPrice", 3_000_000, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(an), "representativeTenantId", an)).andExpect(status().isCreated()))
				.get("id").asLong();

		putAs(owner, CONTRACT, body("plannedEndDate", "2027-03-01", "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PLANNED_END_DATE"));
	}

	@Test
	void plannedEndDateIsClearedWhenFieldIsAbsentOrExplicitNull() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(postAs(owner, CONTRACTS, body("roomId", roomId, "startDate", "2027-03-01",
				"plannedEndDate", "2028-03-01", "rentPrice", 3_000_000, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(an), "representativeTenantId", an)).andExpect(status().isCreated()))
				.get("id").asLong();

		// Bỏ hẳn trường plannedEndDate (frontend xóa bằng cách không gửi): ngày bị xóa.
		putAs(owner, CONTRACT, body("rentPrice", 3_000_000, "deposit", 0, "billingDay", 1,
				"tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plannedEndDate").doesNotExist());
		getAs(owner, CONTRACT, contractId).andExpect(jsonPath("$.plannedEndDate").doesNotExist());

		// Đặt lại rồi xóa bằng null tường minh.
		putAs(owner, CONTRACT, body("plannedEndDate", "2028-06-01", "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(jsonPath("$.plannedEndDate").value("2028-06-01"));
		putAs(owner, CONTRACT, body("plannedEndDate", null, "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plannedEndDate").doesNotExist());
		getAs(owner, CONTRACT, contractId).andExpect(jsonPath("$.plannedEndDate").doesNotExist());
	}

	@Test
	void plannedEndDateCanBeChangedOrClearedWhileActiveButNotAfterEnd() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An");
		long contractId = read(createContract(owner, roomId, List.of(an), an, "2027-03-01", 3_000_000)
				.andExpect(status().isCreated())).get("id").asLong();

		putAs(owner, CONTRACT, body("plannedEndDate", "2027-09-01", "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plannedEndDate").value("2027-09-01"));
		putAs(owner, CONTRACT, body("plannedEndDate", null, "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plannedEndDate").doesNotExist());

		postAs(owner, CONTRACT + "/end", body("endDate", "2027-03-20", "otherCharges", 0, "allowMissingMeters", true),
				contractId).andExpect(status().isOk());
		putAs(owner, CONTRACT, body("plannedEndDate", "2027-09-01", "rentPrice", 3_000_000, "deposit", 0,
				"billingDay", 1, "tenantIds", List.of(an), "representativeTenantId", an), contractId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONTRACT_NOT_ACTIVE"));
	}

	private long createTenant(TestOwner owner, String fullName) throws Exception {
		return read(postAs(owner, "/api/v1/tenants", body("fullName", fullName, "phone", randomPhone()))
				.andExpect(status().isCreated())).get("id").asLong();
	}

	private ResultActions createContract(TestOwner owner, long roomId,
			List<Long> tenantIds, long representativeId, String startDate, long rent) throws Exception {
		return postAs(owner, CONTRACTS, body("roomId", roomId, "startDate", startDate, "rentPrice", rent,
				"deposit", 5_000_000, "billingDay", 1, "tenantIds", tenantIds,
				"representativeTenantId", representativeId));
	}

}
