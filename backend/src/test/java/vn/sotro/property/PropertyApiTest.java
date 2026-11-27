package vn.sotro.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class PropertyApiTest extends IntegrationTest {

	@Test
	void requiresAuthentication() throws Exception {
		mvc.perform(get("/api/v1/properties"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void createReturnsPropertyWithGeneratedIdAndDefaultServices() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		JsonNode created = read(postAs(owner, "/api/v1/properties", body(
				"name", "  Dãy A  ", "address", "Tiên Sơn, Bắc Ninh",
				"bankName", "Vietcombank", "bankAccount", "0123456789", "bankAccountName", "NGUYEN VAN A"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Dãy A"))
				.andExpect(jsonPath("$.bankAccount").value("0123456789")));

		getAs(owner, "/api/v1/services?propertyId={id}", created.get("id").asLong())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[*].type").value(hasItems("ELECTRIC", "WATER")))
				.andExpect(jsonPath("$[?(@.type == 'ELECTRIC')].unitPrice").value(hasItems(3500)))
				.andExpect(jsonPath("$[?(@.type == 'WATER')].unitPrice").value(hasItems(20000)));
	}

	@Test
	void createStoresBlankOptionalFieldsAsNull() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, "/api/v1/properties", body("name", "Dãy B", "address", "   ", "bankName", ""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.address").doesNotExist())
				.andExpect(jsonPath("$.bankName").doesNotExist());
	}

	@Test
	void createRejectsBlankName() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, "/api/v1/properties", body("name", "  "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
	}

	@Test
	void listReturnsOnlyOwnProperties() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		createProperty(a, "Dãy A1");
		createProperty(a, "Dãy A2");
		createProperty(b, "Dãy B1");

		getAs(a, "/api/v1/properties")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[*].name").value(hasItems("Dãy A1", "Dãy A2")));
		getAs(b, "/api/v1/properties")
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].name").value("Dãy B1"));
	}

	@Test
	void listIsPaginated() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		createProperty(owner, "Dãy 1");
		createProperty(owner, "Dãy 2");
		createProperty(owner, "Dãy 3");

		getAs(owner, "/api/v1/properties?page=1&size=2")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.totalPages").value(2))
				.andExpect(jsonPath("$.page").value(1));
	}

	@Test
	void updateChangesFields() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long id = createProperty(owner, "Tên cũ");

		putAs(owner, "/api/v1/properties/{id}", body("name", "Tên mới", "address", "Địa chỉ mới"), id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Tên mới"));
		getAs(owner, "/api/v1/properties/{id}", id)
				.andExpect(jsonPath("$.address").value("Địa chỉ mới"));
	}

	@Test
	void otherOwnerCannotReadUpdateOrDeleteProperty() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		long propertyOfA = createProperty(a, "Dãy của A");

		getAs(b, "/api/v1/properties/{id}", propertyOfA)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROPERTY_NOT_FOUND"));
		putAs(b, "/api/v1/properties/{id}", body("name", "Bị chiếm"), propertyOfA)
				.andExpect(status().isNotFound());
		deleteAs(b, "/api/v1/properties/{id}", propertyOfA)
				.andExpect(status().isNotFound());

		// Dữ liệu của chủ A không bị ảnh hưởng.
		getAs(a, "/api/v1/properties/{id}", propertyOfA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Dãy của A"));
	}

	@Test
	void deleteRemovesPropertyAndItsServices() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long id = createProperty(owner, "Dãy xóa");

		deleteAs(owner, "/api/v1/properties/{id}", id).andExpect(status().isNoContent());

		getAs(owner, "/api/v1/properties/{id}", id).andExpect(status().isNotFound());
		getAs(owner, "/api/v1/services?propertyId={id}", id).andExpect(status().isNotFound());
	}

	@Test
	void cannotDeletePropertyThatStillHasRooms() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy có phòng");
		long roomId = createRoom(owner, propertyId, "P101", 1);

		deleteAs(owner, "/api/v1/properties/{id}", propertyId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PROPERTY_HAS_ROOMS"));

		// Xóa hết phòng rồi thì xóa được cơ sở.
		deleteAs(owner, "/api/v1/properties/{propertyId}/rooms/{roomId}", propertyId, roomId)
				.andExpect(status().isNoContent());
		deleteAs(owner, "/api/v1/properties/{id}", propertyId).andExpect(status().isNoContent());
	}

	@Test
	void invalidIdFormatReturnsBadRequest() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		JsonNode error = read(getAs(owner, "/api/v1/properties/abc").andExpect(status().isBadRequest()));
		assertThat(error.get("code").asString()).isEqualTo("INVALID_PARAMETER");
	}

}
