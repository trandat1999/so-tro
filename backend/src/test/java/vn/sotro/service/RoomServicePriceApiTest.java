package vn.sotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class RoomServicePriceApiTest extends IntegrationTest {

	private static final String PRICES = "/api/v1/properties/{propertyId}/rooms/{roomId}/service-prices";
	private static final String GENERATE = "/api/v1/invoices/generate";
	private static final String INVOICE = "/api/v1/invoices/{invoiceId}";
	private static final String BULK = "/api/v1/meter-readings/bulk";

	@Test
	void roomKeepsItsOwnPriceAndOtherRoomsKeepTheHousePrice() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long tenantA = tenant(owner, "Nguyễn Văn An");
		long tenantB = tenant(owner, "Trần Thị Bình");
		long electricId = serviceId(owner, propertyId, "ELECTRIC");
		long waterId = serviceId(owner, propertyId, "WATER");

		putAs(owner, PRICES, body("prices", List.of(body("serviceId", electricId, "unitPrice", 4_000))),
				propertyId, roomA).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].overridden").value(true))
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].unitPrice").value(4_000))
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].defaultPrice").value(3_500))
				.andExpect(jsonPath("$[?(@.serviceId == " + waterId + ")].overridden").value(false));

		getAs(owner, PRICES, propertyId, roomB).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.type == 'ELECTRIC')].unitPrice").value(3_500))
				.andExpect(jsonPath("$[?(@.type == 'ELECTRIC')].overridden").value(false));

		startContract(owner, roomA, tenantA);
		startContract(owner, roomB, tenantB);
		readings(owner, propertyId, roomA, electricId, waterId, "2026-01");
		readings(owner, propertyId, roomB, electricId, waterId, "2026-01");
		readings(owner, propertyId, roomA, electricId, waterId, "2026-02", 150, 13);
		readings(owner, propertyId, roomB, electricId, waterId, "2026-02", 150, 13);
		postAs(owner, GENERATE, body("propertyId", propertyId, "period", "2026-02", "allowMissingMeters", false))
				.andExpect(status().isOk());

		assertThat(electricUnitPrice(owner, propertyId, "P101")).isEqualByComparingTo("4000");
		assertThat(electricUnitPrice(owner, propertyId, "P102")).isEqualByComparingTo("3500");
	}

	@Test
	void savingTheHousePriceClearsTheOverride() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long electricId = serviceId(owner, propertyId, "ELECTRIC");

		putAs(owner, PRICES, body("prices", List.of(body("serviceId", electricId, "unitPrice", 4_000))),
				propertyId, roomId).andExpect(status().isOk());
		putAs(owner, PRICES, body("prices", List.of(body("serviceId", electricId, "unitPrice", 3_500))),
				propertyId, roomId).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].overridden").value(false))
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].unitPrice").value(3_500));
	}

	@Test
	void omittingAServiceClearsOnlyThatOverride() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long electricId = serviceId(owner, propertyId, "ELECTRIC");
		long waterId = serviceId(owner, propertyId, "WATER");

		putAs(owner, PRICES, body("prices", List.of(
				body("serviceId", electricId, "unitPrice", 4_000),
				body("serviceId", waterId, "unitPrice", 25_000))), propertyId, roomId).andExpect(status().isOk());
		putAs(owner, PRICES, body("prices", List.of(body("serviceId", electricId, "unitPrice", 4_000))),
				propertyId, roomId).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.serviceId == " + electricId + ")].overridden").value(true))
				.andExpect(jsonPath("$[?(@.serviceId == " + waterId + ")].overridden").value(false));
	}

	@Test
	void rejectsAServiceFromAnotherHouseAndHidesRoomsOfAnotherOwner() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		TestOwner intruder = registerOwner("Người lạ");
		long propertyId = createProperty(owner, "Dãy A");
		long otherPropertyId = createProperty(owner, "Dãy B");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long foreignElectric = serviceId(owner, otherPropertyId, "ELECTRIC");

		putAs(owner, PRICES, body("prices", List.of(body("serviceId", foreignElectric, "unitPrice", 4_000))),
				propertyId, roomId).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_ROOM_SERVICE_PRICE"));

		getAs(intruder, PRICES, propertyId, roomId).andExpect(status().isNotFound());
		putAs(intruder, PRICES, body("prices", List.of()), propertyId, roomId).andExpect(status().isNotFound());
		getAs(owner, PRICES, otherPropertyId, roomId).andExpect(status().isNotFound());
	}

	private long tenant(TestOwner owner, String name) throws Exception {
		return read(postAs(owner, "/api/v1/tenants", body("fullName", name)).andExpect(status().isCreated()))
				.get("id").asLong();
	}

	private long serviceId(TestOwner owner, long propertyId, String type) throws Exception {
		for (JsonNode service : read(getAs(owner, "/api/v1/services?propertyId={propertyId}", propertyId))) {
			if (type.equals(service.get("type").asString())) {
				return service.get("id").asLong();
			}
		}
		throw new AssertionError("Không thấy dịch vụ " + type);
	}

	private void startContract(TestOwner owner, long roomId, long tenantId) throws Exception {
		postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", "2026-01-01",
				"rentPrice", 3_000_000, "deposit", 0, "billingDay", 5,
				"tenantIds", List.of(tenantId), "representativeTenantId", tenantId))
				.andExpect(status().isCreated());
	}

	private void readings(TestOwner owner, long propertyId, long roomId, long electricId, long waterId,
			String period) throws Exception {
		readings(owner, propertyId, roomId, electricId, waterId, period, 100, 10);
	}

	private void readings(TestOwner owner, long propertyId, long roomId, long electricId, long waterId,
			String period, int electric, int water) throws Exception {
		Object previousElectric = "2026-01".equals(period) ? 100 : null;
		Object previousWater = "2026-01".equals(period) ? 10 : null;
		putAs(owner, BULK, body("propertyId", propertyId, "period", period, "items", List.of(
				body("roomId", roomId, "serviceId", electricId, "currentValue", electric,
						"previousValue", previousElectric),
				body("roomId", roomId, "serviceId", waterId, "currentValue", water,
						"previousValue", previousWater)))).andExpect(status().isOk());
	}

	private BigDecimal electricUnitPrice(TestOwner owner, long propertyId, String roomCode) throws Exception {
		JsonNode list = read(getAs(owner, "/api/v1/invoices?propertyId={propertyId}&period={period}",
				propertyId, "2026-02"));
		for (JsonNode summary : list.get("content")) {
			if (roomCode.equals(summary.get("roomCode").asString())) {
				JsonNode detail = read(getAs(owner, INVOICE, summary.get("id").asLong()));
				for (JsonNode line : detail.get("lines")) {
					if ("ELECTRIC".equals(line.get("type").asString())) {
						return line.get("unitPrice").decimalValue();
					}
				}
			}
		}
		throw new AssertionError("Không thấy tiền điện của " + roomCode);
	}

}
