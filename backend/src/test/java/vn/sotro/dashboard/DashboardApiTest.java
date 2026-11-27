package vn.sotro.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.sotro.common.Period;
import vn.sotro.support.IntegrationTest;

class DashboardApiTest extends IntegrationTest {

	private static final String SUMMARY = "/api/v1/dashboard/summary?propertyId={propertyId}";
	private static final String PERIOD = "2026-02";

	@Autowired
	JdbcTemplate jdbc;

	private long createTenant(TestOwner owner, String fullName) throws Exception {
		return read(postAs(owner, "/api/v1/tenants", body("fullName", fullName, "phone", randomPhone()))
				.andExpect(status().isCreated())).get("id").asLong();
	}

	private long startContract(TestOwner owner, long roomId, String tenantName, long rent, String plannedEndDate)
			throws Exception {
		long tenantId = createTenant(owner, tenantName);
		return read(postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", "2026-01-01",
				"plannedEndDate", plannedEndDate, "rentPrice", rent, "deposit", 0, "billingDay", 5,
				"tenantIds", List.of(tenantId), "representativeTenantId", tenantId))
				.andExpect(status().isCreated())).get("id").asLong();
	}

	private void generate(TestOwner owner, long propertyId, String period) throws Exception {
		postAs(owner, "/api/v1/invoices/generate",
				body("propertyId", propertyId, "period", period, "allowMissingMeters", true))
				.andExpect(status().isOk());
	}

	private long invoiceIdOf(TestOwner owner, long propertyId, String roomCode) throws Exception {
		JsonNode list = read(getAs(owner, "/api/v1/invoices?propertyId={propertyId}&period={period}", propertyId,
				PERIOD));
		for (JsonNode invoice : list.get("content")) {
			if (roomCode.equals(invoice.get("roomCode").asString())) {
				return invoice.get("id").asLong();
			}
		}
		throw new AssertionError("Không có hóa đơn của phòng " + roomCode);
	}

	private void pay(TestOwner owner, long invoiceId, long amount) throws Exception {
		postAs(owner, "/api/v1/invoices/{id}/payments", body("amount", amount, "method", "CASH"), invoiceId)
				.andExpect(status().isCreated());
	}

	private static String today() {
		return LocalDate.now(Period.BUSINESS_ZONE).toString();
	}

	private static String todayPlus(int days) {
		return LocalDate.now(Period.BUSINESS_ZONE).plusDays(days).toString();
	}

	@Test
	void countsRoomsByStatus() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long occupied = createRoom(owner, propertyId, "P101", 1);
		createRoom(owner, propertyId, "P102", 1);
		createRoom(owner, propertyId, "P103", 1);
		long maintenance = createRoom(owner, propertyId, "P104", 1);
		startContract(owner, occupied, "Nguyễn Văn An", 3_000_000, null);
		putAs(owner, "/api/v1/properties/{propertyId}/rooms/{roomId}",
				body("code", "P104", "floor", 1, "basePrice", 2_000_000, "status", "MAINTENANCE"),
				propertyId, maintenance).andExpect(status().isOk());

		getAs(owner, SUMMARY + "&period=" + PERIOD, propertyId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.period").value(PERIOD))
				.andExpect(jsonPath("$.rooms.empty").value(2))
				.andExpect(jsonPath("$.rooms.occupied").value(1))
				.andExpect(jsonPath("$.rooms.maintenance").value(1))
				.andExpect(jsonPath("$.billedTotal").value(0))
				.andExpect(jsonPath("$.paidTotal").value(0))
				.andExpect(jsonPath("$.outstandingTotal").value(0))
				.andExpect(jsonPath("$.debtRooms", hasSize(0)))
				.andExpect(jsonPath("$.expiringContracts", hasSize(0)));
	}

	@Test
	void sumsBilledPaidAndOutstandingAndListsDebtRoomsByDebtDescending() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long roomC = createRoom(owner, propertyId, "P103", 1);
		startContract(owner, roomA, "Nguyễn Văn An", 3_000_000, null);
		startContract(owner, roomB, "Trần Văn Bình", 2_500_000, null);
		startContract(owner, roomC, "Lê Văn Cường", 1_000_000, null);
		generate(owner, propertyId, PERIOD);
		pay(owner, invoiceIdOf(owner, propertyId, "P101"), 1_000_000);
		pay(owner, invoiceIdOf(owner, propertyId, "P103"), 1_000_000);

		// Đã lập 6.500.000, đã thu 2.000.000, còn nợ 4.500.000. Phòng P102 nợ 2.500.000 xếp trước P101 nợ 2.000.000.
		getAs(owner, SUMMARY + "&period=" + PERIOD, propertyId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.billedTotal").value(6_500_000))
				.andExpect(jsonPath("$.paidTotal").value(2_000_000))
				.andExpect(jsonPath("$.outstandingTotal").value(4_500_000))
				.andExpect(jsonPath("$.debtRooms", hasSize(2)))
				.andExpect(jsonPath("$.debtRooms[0].roomCode").value("P102"))
				.andExpect(jsonPath("$.debtRooms[0].roomId").value(roomB))
				.andExpect(jsonPath("$.debtRooms[0].debt").value(2_500_000))
				.andExpect(jsonPath("$.debtRooms[0].unpaidInvoices").value(1))
				.andExpect(jsonPath("$.debtRooms[1].roomCode").value("P101"))
				.andExpect(jsonPath("$.debtRooms[1].debt").value(2_000_000));
		// Cùng kết quả công nợ với endpoint /invoices/debts (một quy tắc duy nhất).
		JsonNode debts = read(getAs(owner, "/api/v1/invoices/debts?propertyId={propertyId}", propertyId));
		JsonNode summary = read(getAs(owner, SUMMARY + "&period=" + PERIOD, propertyId));
		assertThat(summary.get("debtRooms")).isEqualTo(debts);
	}

	@Test
	void softDeletedInvoicesAreExcludedFromTotals() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		startContract(owner, roomA, "Nguyễn Văn An", 3_000_000, null);
		startContract(owner, roomB, "Trần Văn Bình", 2_000_000, null);
		generate(owner, propertyId, PERIOD);
		jdbc.update("update invoice set deleted_at = now() where id = ?", invoiceIdOf(owner, propertyId, "P102"));

		getAs(owner, SUMMARY + "&period=" + PERIOD, propertyId)
				.andExpect(jsonPath("$.billedTotal").value(3_000_000))
				.andExpect(jsonPath("$.outstandingTotal").value(3_000_000))
				.andExpect(jsonPath("$.debtRooms", hasSize(1)));
	}

	@Test
	void periodDefaultsToCurrentMonthAndIsValidated() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		getAs(owner, SUMMARY, propertyId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.period").value(YearMonth.now(Period.BUSINESS_ZONE).toString()));
		getAs(owner, SUMMARY + "&period=2026-13", propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
		getAs(owner, SUMMARY + "&period=2099-01", propertyId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PERIOD_IN_FUTURE"));
	}

	@Test
	void listsActiveContractsExpiringWithinThirtyDaysInclusive() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomToday = createRoom(owner, propertyId, "P101", 1);
		long roomPlus30 = createRoom(owner, propertyId, "P102", 1);
		long roomPlus31 = createRoom(owner, propertyId, "P103", 1);
		long roomYesterday = createRoom(owner, propertyId, "P104", 1);
		long roomNoDate = createRoom(owner, propertyId, "P105", 1);
		long roomEnded = createRoom(owner, propertyId, "P106", 1);
		long roomSoon = createRoom(owner, propertyId, "P107", 1);
		// Tạo không theo thứ tự ngày để kiểm tra sắp xếp tăng dần theo ngày hết hạn.
		startContract(owner, roomPlus30, "Trần Văn Bình", 2_500_000, todayPlus(30));
		long todayContract = startContract(owner, roomToday, "Nguyễn Văn An", 3_000_000, today());
		startContract(owner, roomSoon, "Phạm Thị Dung", 2_200_000, todayPlus(10));
		startContract(owner, roomPlus31, "Lê Văn Cường", 2_000_000, todayPlus(31));
		startContract(owner, roomYesterday, "Hoàng Văn Em", 2_000_000, todayPlus(-1));
		startContract(owner, roomNoDate, "Vũ Văn Phong", 2_000_000, null);
		long endedContract = startContract(owner, roomEnded, "Đỗ Văn Giang", 2_000_000, todayPlus(5));
		postAs(owner, "/api/v1/contracts/{id}/end", body("endDate", today(), "otherCharges", 0,
				"allowMissingMeters", true), endedContract).andExpect(status().isOk());

		getAs(owner, SUMMARY + "&period=" + PERIOD, propertyId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.expiringContracts", hasSize(3)))
				.andExpect(jsonPath("$.expiringContracts[0].contractId").value(todayContract))
				.andExpect(jsonPath("$.expiringContracts[0].roomId").value(roomToday))
				.andExpect(jsonPath("$.expiringContracts[0].roomCode").value("P101"))
				.andExpect(jsonPath("$.expiringContracts[0].representativeName").value("Nguyễn Văn An"))
				.andExpect(jsonPath("$.expiringContracts[0].plannedEndDate").value(today()))
				.andExpect(jsonPath("$.expiringContracts[0].rentPrice").value(3_000_000))
				.andExpect(jsonPath("$.expiringContracts[1].roomCode").value("P107"))
				.andExpect(jsonPath("$.expiringContracts[1].plannedEndDate").value(todayPlus(10)))
				.andExpect(jsonPath("$.expiringContracts[2].roomCode").value("P102"))
				.andExpect(jsonPath("$.expiringContracts[2].plannedEndDate").value(todayPlus(30)));
	}

	@Test
	void dashboardOnlyShowsThePropertyAskedFor() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyA = createProperty(owner, "Dãy A");
		long propertyB = createProperty(owner, "Dãy B");
		long roomA = createRoom(owner, propertyA, "A101", 1);
		createRoom(owner, propertyB, "B101", 1);
		startContract(owner, roomA, "Nguyễn Văn An", 3_000_000, todayPlus(3));
		generate(owner, propertyA, PERIOD);

		getAs(owner, SUMMARY + "&period=" + PERIOD, propertyB)
				.andExpect(jsonPath("$.rooms.empty").value(1))
				.andExpect(jsonPath("$.rooms.occupied").value(0))
				.andExpect(jsonPath("$.billedTotal").value(0))
				.andExpect(jsonPath("$.debtRooms", hasSize(0)))
				.andExpect(jsonPath("$.expiringContracts", hasSize(0)));
	}

	@Test
	void ownerCannotSeeAnotherOwnersDashboard() throws Exception {
		TestOwner owner = registerOwner("Chủ A");
		TestOwner intruder = registerOwner("Chủ B");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		startContract(owner, roomId, "Nguyễn Văn An", 3_000_000, todayPlus(3));
		generate(owner, propertyId, PERIOD);

		getAs(intruder, SUMMARY + "&period=" + PERIOD, propertyId)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROPERTY_NOT_FOUND"));
		getAs(intruder, SUMMARY, 999_999_999L).andExpect(status().isNotFound());
		// Chủ B có cơ sở riêng thì chỉ thấy số liệu của mình.
		long ownProperty = createProperty(intruder, "Dãy B");
		getAs(intruder, SUMMARY + "&period=" + PERIOD, ownProperty)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.billedTotal").value(0))
				.andExpect(jsonPath("$.expiringContracts", hasSize(0)));
		mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
				"/api/v1/dashboard/summary?propertyId=" + propertyId)).andExpect(status().isUnauthorized());
	}

}
