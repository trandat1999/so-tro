package vn.sotro.meter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class MeterReadingApiTest extends IntegrationTest {

	private static final String SHEET = "/api/v1/meter-readings?propertyId={propertyId}&period={period}";
	private static final String BULK = "/api/v1/meter-readings/bulk";
	private static final String ROOM = "/api/v1/properties/{propertyId}/rooms/{roomId}";
	private static final String SERVICE = "/api/v1/services/{serviceId}";

	/** Một phòng, dịch vụ điện và nước mặc định của cơ sở. */
	private record Site(TestOwner owner, long propertyId, long roomId, long electricId, long waterId) {
	}

	private Site newSite(String propertyName, String roomCode) throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, propertyName);
		long roomId = createRoom(owner, propertyId, roomCode, 1);
		JsonNode services = read(getAs(owner, "/api/v1/services?propertyId={propertyId}", propertyId)
				.andExpect(status().isOk()));
		long electric = 0;
		long water = 0;
		for (JsonNode service : services) {
			if ("ELECTRIC".equals(service.get("type").asString())) {
				electric = service.get("id").asLong();
			}
			if ("WATER".equals(service.get("type").asString())) {
				water = service.get("id").asLong();
			}
		}
		return new Site(owner, propertyId, roomId, electric, water);
	}

	/** Một dòng chốt điện của phòng, chỉ có chỉ số hiện tại (và chỉ số đầu nếu cần). */
	private static Map<String, Object> electric(Site site, Object current, Object previous) {
		return body("roomId", site.roomId(), "serviceId", site.electricId(), "currentValue", current,
				"previousValue", previous);
	}

	/** Chốt chỉ số điện của phòng trong một kỳ. Giá trị BigDecimal được trả về có scale 2 nên so sánh bằng số thực. */
	private ResultActions saveElectric(Site site, String period, Object current, Object previous) throws Exception {
		return putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", period,
				"items", List.of(electric(site, current, previous))));
	}

	@Test
	void firstReadingNeedsInitialPreviousValue() throws Exception {
		Site site = newSite("Dãy A", "P101");

		saveElectric(site, "2025-01", 150, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("METER_INVALID"))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("items[0].previousValue")));
	}

	@Test
	void savedReadingAutoFillsNextPeriodAndShowsConsumption() throws Exception {
		Site site = newSite("Dãy A", "P101");

		saveElectric(site, "2025-01", 150, 100)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.savedCount").value(1));

		getAs(site.owner(), SHEET, site.propertyId(), "2025-01")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].saved".formatted(
						site.roomId(), site.electricId())).value(hasItem(true)))
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].consumption".formatted(
						site.roomId(), site.electricId())).value(hasItem(50.0)));

		getAs(site.owner(), SHEET, site.propertyId(), "2025-02")
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].previousValue".formatted(
						site.roomId(), site.electricId())).value(hasItem(150.0)))
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].previousAutoFilled"
						.formatted(site.roomId(), site.electricId())).value(hasItem(true)));
	}

	@Test
	void waterReadingKeepsTwoDecimals() throws Exception {
		Site site = newSite("Dãy A", "P101");

		putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", "2025-01", "items", List.of(
				body("roomId", site.roomId(), "serviceId", site.waterId(), "currentValue", 20.75,
						"previousValue", 10.25))))
				.andExpect(status().isOk());

		getAs(site.owner(), SHEET, site.propertyId(), "2025-01")
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].consumption".formatted(
						site.roomId(), site.waterId())).value(hasItem(10.5)));
	}

	@Test
	void decreasingReadingWithoutReplacementIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 150, 100).andExpect(status().isOk());

		saveElectric(site, "2025-02", 120, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("items[0].currentValue")));
	}

	@Test
	void replacementCountsOldMeterAndNewMeter() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 150, 100).andExpect(status().isOk());

		// Đồng hồ cũ 150 -> 180 (30 kWh), đồng hồ mới 0 -> 20 (20 kWh): tổng 50.
		putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", "2025-02", "items", List.of(
				body("roomId", site.roomId(), "serviceId", site.electricId(), "currentValue", 20,
						"meterReplaced", true, "oldMeterFinalValue", 180, "newMeterStartValue", 0))))
				.andExpect(status().isOk());

		getAs(site.owner(), SHEET, site.propertyId(), "2025-02")
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].consumption".formatted(
						site.roomId(), site.electricId())).value(hasItem(50.0)))
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].replaced".formatted(
						site.roomId(), site.electricId())).value(hasItem(true)));
	}

	@Test
	void replacementWithoutOldMeterValueIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 150, 100).andExpect(status().isOk());

		putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", "2025-02", "items", List.of(
				body("roomId", site.roomId(), "serviceId", site.electricId(), "currentValue", 20,
						"meterReplaced", true, "newMeterStartValue", 0))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("items[0].oldMeterFinalValue")));
	}

	@Test
	void unusualUsageNeedsConfirmationBeforeSaving() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 110, 100).andExpect(status().isOk());
		saveElectric(site, "2025-02", 120, null).andExpect(status().isOk());
		saveElectric(site, "2025-03", 130, null).andExpect(status().isOk());

		// Ba kỳ đầu dùng 10 kWh mỗi kỳ, kỳ này 50 kWh (lớn hơn 3 lần trung bình).
		saveElectric(site, "2025-04", 180, null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.savedCount").value(0))
				.andExpect(jsonPath("$.warnings", hasSize(1)))
				.andExpect(jsonPath("$.warnings[0].roomCode").value("P101"));

		getAs(site.owner(), SHEET, site.propertyId(), "2025-04")
				.andExpect(jsonPath("$.rows[?(@.roomId == %d)].items[?(@.serviceId == %d)].saved".formatted(
						site.roomId(), site.electricId())).value(hasItem(false)));

		putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", "2025-04", "confirmWarnings", true,
				"items", List.of(electric(site, 180, null))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.savedCount").value(1));
	}

	@Test
	void editingOlderPeriodAfterLaterOneIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 110, 100).andExpect(status().isOk());
		saveElectric(site, "2025-02", 120, null).andExpect(status().isOk());

		saveElectric(site, "2025-01", 105, 100)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].message").value(hasItem(
						org.hamcrest.Matchers.containsString("kỳ sau"))));
	}

	@Test
	void futurePeriodIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");

		saveElectric(site, "2099-01", 150, 100)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PERIOD_IN_FUTURE"));
		getAs(site.owner(), SHEET, site.propertyId(), "2099-01")
				.andExpect(jsonPath("$.code").value("PERIOD_IN_FUTURE"));
	}

	@Test
	void invalidPeriodFormatIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");

		getAs(site.owner(), SHEET, site.propertyId(), "2025-13")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
		saveElectric(site, "2025-1", 150, 100)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void roomOfAnotherPropertyIsRejected() throws Exception {
		Site site = newSite("Dãy A", "P101");
		long otherProperty = createProperty(site.owner(), "Dãy B");

		putAs(site.owner(), BULK, body("propertyId", otherProperty, "period", "2025-01", "items", List.of(
				electric(site, 150, 100))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("items[0].roomId")));
	}

	@Test
	void fixedServiceCannotHaveMeterReadings() throws Exception {
		Site site = newSite("Dãy A", "P101");
		long garbageId = read(postAs(site.owner(), "/api/v1/services", body("propertyId", site.propertyId(),
				"name", "Tiền rác", "type", "FIXED", "unit", "phòng", "unitPrice", 20_000))
				.andExpect(status().isCreated())).get("id").asLong();

		putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", "2025-01", "items", List.of(
				body("roomId", site.roomId(), "serviceId", garbageId, "currentValue", 5, "previousValue", 0))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("items[0].serviceId")));
	}

	@Test
	void sheetListsEveryRoomIncludingEmptyOnes() throws Exception {
		Site site = newSite("Dãy A", "P101");
		createRoom(site.owner(), site.propertyId(), "P102", 1);

		getAs(site.owner(), SHEET, site.propertyId(), "2025-01")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rows", hasSize(2)))
				.andExpect(jsonPath("$.rows[*].roomCode").value(hasItem("P102")));
	}

	@Test
	void ownerCannotReadOrWriteAnotherOwnersSheet() throws Exception {
		Site site = newSite("Dãy A", "P101");
		TestOwner intruder = registerOwner("Chủ B");

		getAs(intruder, SHEET, site.propertyId(), "2025-01").andExpect(status().isNotFound());
		putAs(intruder, BULK, body("propertyId", site.propertyId(), "period", "2025-01", "items", List.of(
				electric(site, 150, 100)))).andExpect(status().isNotFound());
		assertThat(getAs(site.owner(), SHEET, site.propertyId(), "2025-01").andReturn().getResponse()
				.getContentAsString()).doesNotContain("\"saved\":true");
	}

	@Test
	void roomAndServiceWithReadingsCannotBeDeleted() throws Exception {
		Site site = newSite("Dãy A", "P101");
		saveElectric(site, "2025-01", 150, 100).andExpect(status().isOk());

		deleteAs(site.owner(), SERVICE, site.electricId())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SERVICE_HAS_METER_READINGS"));
		deleteAs(site.owner(), ROOM, site.propertyId(), site.roomId())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ROOM_HAS_METER_READINGS"));
	}

}
