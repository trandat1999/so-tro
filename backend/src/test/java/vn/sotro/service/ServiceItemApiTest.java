package vn.sotro.service;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class ServiceItemApiTest extends IntegrationTest {

	private static final String SERVICES = "/api/v1/services";

	@Test
	void listRequiresPropertyId() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		getAs(owner, SERVICES).andExpect(status().isBadRequest());
	}

	@Test
	void createFixedAndPerPersonServices() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Rác", "type", "FIXED",
				"unit", "phòng", "unitPrice", 20_000))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type").value("FIXED"))
				.andExpect(jsonPath("$.unitPrice").value(20_000));
		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Nước theo đầu người",
				"type", "PER_PERSON", "unit", "người", "unitPrice", 100_000))
				.andExpect(status().isCreated());

		getAs(owner, SERVICES + "?propertyId={id}", propertyId)
				.andExpect(jsonPath("$.length()").value(4))
				.andExpect(jsonPath("$[*].name").value(hasItem("Rác")));
	}

	@Test
	void duplicateNameInSamePropertyIsRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		createFixedService(owner, propertyId, "Wifi", 50_000);

		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Wifi", "type", "FIXED",
				"unit", "phòng", "unitPrice", 60_000))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SERVICE_NAME_EXISTS"));
	}

	@Test
	void propertyCanHaveOnlyOneElectricAndOneWaterService() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Điện phụ", "type", "ELECTRIC",
				"unit", "kWh", "unitPrice", 4_000))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SERVICE_TYPE_EXISTS"));
		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Nước phụ", "type", "WATER",
				"unit", "m³", "unitPrice", 25_000))
				.andExpect(status().isConflict());
	}

	@Test
	void electricServiceCanBeRecreatedAfterDeletion() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long electricId = findServiceId(owner, propertyId, "ELECTRIC");

		deleteAs(owner, SERVICES + "/{id}", electricId).andExpect(status().isNoContent());

		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Tiền điện", "type", "ELECTRIC",
				"unit", "kWh", "unitPrice", 3_800))
				.andExpect(status().isCreated());
	}

	@Test
	void updateChangesNameUnitAndPriceButNotType() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long serviceId = createFixedService(owner, propertyId, "Wifi", 50_000);

		// Cố tình gửi thêm type: bị bỏ qua vì không thuộc request cập nhật.
		putAs(owner, SERVICES + "/{id}", body("name", "Internet", "unit", "tháng", "unitPrice", 70_000,
				"type", "ELECTRIC"), serviceId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Internet"))
				.andExpect(jsonPath("$.unit").value("tháng"))
				.andExpect(jsonPath("$.unitPrice").value(70_000))
				.andExpect(jsonPath("$.type").value("FIXED"));
	}

	@Test
	void updateRejectsNameUsedByAnotherService() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		createFixedService(owner, propertyId, "Wifi", 50_000);
		long rubbish = createFixedService(owner, propertyId, "Rác", 20_000);

		putAs(owner, SERVICES + "/{id}", body("name", "Wifi", "unit", "phòng", "unitPrice", 20_000), rubbish)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SERVICE_NAME_EXISTS"));
	}

	@Test
	void createRejectsInvalidPrice() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Rác", "type", "FIXED",
				"unit", "phòng", "unitPrice", -5))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("unitPrice"));
		postAs(owner, SERVICES, body("propertyId", propertyId, "name", "Rác", "type", "FIXED",
				"unit", "phòng", "unitPrice", 1000.5))
				.andExpect(status().isBadRequest());
	}

	@Test
	void deleteRemovesService() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long serviceId = createFixedService(owner, propertyId, "Rác", 20_000);

		deleteAs(owner, SERVICES + "/{id}", serviceId).andExpect(status().isNoContent());
		getAs(owner, SERVICES + "/{id}", serviceId)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("SERVICE_NOT_FOUND"));
	}

	@Test
	void otherOwnerCannotAccessServicesOfAnotherOwner() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		long propertyOfA = createProperty(a, "Dãy A");
		long serviceOfA = createFixedService(a, propertyOfA, "Rác", 20_000);

		getAs(b, SERVICES + "?propertyId={id}", propertyOfA).andExpect(status().isNotFound());
		postAs(b, SERVICES, body("propertyId", propertyOfA, "name", "Lậu", "type", "FIXED",
				"unit", "phòng", "unitPrice", 1))
				.andExpect(status().isNotFound());
		getAs(b, SERVICES + "/{id}", serviceOfA).andExpect(status().isNotFound());
		putAs(b, SERVICES + "/{id}", body("name", "Bị sửa", "unit", "x", "unitPrice", 1), serviceOfA)
				.andExpect(status().isNotFound());
		deleteAs(b, SERVICES + "/{id}", serviceOfA).andExpect(status().isNotFound());

		getAs(a, SERVICES + "/{id}", serviceOfA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Rác"));
	}

	private long findServiceId(TestOwner owner, long propertyId, String type) throws Exception {
		JsonNode services = read(getAs(owner, SERVICES + "?propertyId={id}", propertyId).andExpect(status().isOk()));
		for (JsonNode service : services) {
			if (type.equals(service.get("type").asString())) {
				return service.get("id").asLong();
			}
		}
		throw new AssertionError("Không tìm thấy dịch vụ loại " + type);
	}

	private long createFixedService(TestOwner owner, long propertyId, String name, int price) throws Exception {
		JsonNode created = read(postAs(owner, SERVICES, body("propertyId", propertyId, "name", name,
				"type", "FIXED", "unit", "phòng", "unitPrice", price)).andExpect(status().isCreated()));
		return created.get("id").asLong();
	}

}
