package vn.sotro.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.sotro.support.IntegrationTest;

class TenantApiTest extends IntegrationTest {

	private static final String TENANTS = "/api/v1/tenants";
	private static final String TENANT = "/api/v1/tenants/{tenantId}";
	private static final String CCCD = "001234567890";

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void createNormalizesPhoneAndMasksIdNumberInResponse() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, TENANTS, body("fullName", "Nguyễn Văn An", "phone", "0912 345 678",
				"idNumber", "001 234 567 890", "idNumberBasisConfirmed", true, "hometown", "Bắc Ninh",
				"birthYear", 1995))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.phone").value("0912345678"))
				.andExpect(jsonPath("$.idNumberMasked").value("********7890"))
				.andExpect(jsonPath("$.hometown").value("Bắc Ninh"));
	}

	@Test
	void fullIdNumberIsEncryptedInDatabaseAndNeverReturned() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		long id = read(postAs(owner, TENANTS, body("fullName", "Trần Thị B", "idNumber", CCCD,
				"idNumberBasisConfirmed", true)).andExpect(status().isCreated())).get("id").asLong();

		String stored = jdbc.queryForObject("select id_number from tenant where id = ?", String.class, id);
		Boolean basisStored = jdbc.queryForObject(
				"select id_number_basis_confirmed_at is not null from tenant where id = ?", Boolean.class, id);
		assertThat(basisStored).isTrue();
		assertThat(stored).isNotNull().doesNotContain(CCCD);
		String detail = getAs(owner, TENANT, id).andReturn().getResponse().getContentAsString();
		assertThat(detail).doesNotContain(CCCD);
	}

	@Test
	void updateWithoutIdNumberKeepsExistingOne() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long id = createTenant(owner, "Lê Văn C", CCCD);

		putAs(owner, TENANT, body("fullName", "Lê Văn C đổi tên", "phone", "0900000001"), id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Lê Văn C đổi tên"))
				.andExpect(jsonPath("$.idNumberMasked").value("********7890"));
	}

	@Test
	void updateWithEmptyIdNumberClearsIt() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long id = createTenant(owner, "Lê Văn C", CCCD);

		putAs(owner, TENANT, body("fullName", "Lê Văn C", "idNumber", ""), id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.idNumberMasked").isEmpty());
		Boolean basisStored = jdbc.queryForObject(
				"select id_number_basis_confirmed_at is not null from tenant where id = ?", Boolean.class, id);
		assertThat(basisStored).isFalse();
	}

	@Test
	void storingIdNumberRequiresAConfirmedBasis() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, TENANTS, body("fullName", "Khách", "idNumber", CCCD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ID_NUMBER_BASIS_REQUIRED"));
		postAs(owner, TENANTS, body("fullName", "Khách", "idNumber", CCCD, "idNumberBasisConfirmed", false))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("ID_NUMBER_BASIS_REQUIRED"));
	}

	@Test
	void invalidIdNumberAndPhoneAreRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, TENANTS, body("fullName", "Khách", "idNumber", "12345"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_ID_NUMBER"));
		postAs(owner, TENANTS, body("fullName", "Khách", "phone", "123"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PHONE"));
	}

	@Test
	void fullNameIsRequired() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		postAs(owner, TENANTS, body("fullName", "  "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("fullName")));
	}

	@Test
	void searchMatchesNameOrPhone() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		postAs(owner, TENANTS, body("fullName", "Phạm Thu Hà", "phone", "0987000111"))
				.andExpect(status().isCreated());
		postAs(owner, TENANTS, body("fullName", "Đỗ Minh Quân", "phone", "0988000222"))
				.andExpect(status().isCreated());

		getAs(owner, TENANTS + "?q=thu hà")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].fullName").value(hasItem("Phạm Thu Hà")))
				.andExpect(jsonPath("$.content[*].fullName").value(not(hasItem("Đỗ Minh Quân"))));
		getAs(owner, TENANTS + "?q=0988000")
				.andExpect(jsonPath("$.content[*].fullName").value(hasItem("Đỗ Minh Quân")));
	}

	@Test
	void deleteTenantWithoutContractSucceeds() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long id = createTenant(owner, "Khách tạm", null);

		deleteAs(owner, TENANT, id).andExpect(status().isNoContent());
		getAs(owner, TENANT, id).andExpect(status().isNotFound());
	}

	@Test
	void ownerCannotReadUpdateOrDeleteAnotherOwnersTenant() throws Exception {
		TestOwner owner = registerOwner("Chủ A");
		TestOwner intruder = registerOwner("Chủ B");
		long id = createTenant(owner, "Khách của A", CCCD);

		getAs(intruder, TENANT, id).andExpect(status().isNotFound());
		putAs(intruder, TENANT, body("fullName", "Bị sửa"), id).andExpect(status().isNotFound());
		deleteAs(intruder, TENANT, id).andExpect(status().isNotFound());

		getAs(intruder, TENANTS).andExpect(jsonPath("$.content[*].fullName").value(not(hasItem("Khách của A"))));
		getAs(owner, TENANT, id).andExpect(jsonPath("$.fullName").value("Khách của A"));
	}

	private long createTenant(TestOwner owner, String fullName, String idNumber) throws Exception {
		var payload = body("fullName", fullName);
		if (idNumber != null) {
			payload.put("idNumber", idNumber);
			if (!idNumber.isBlank()) {
				payload.put("idNumberBasisConfirmed", true);
			}
		}
		return read(postAs(owner, TENANTS, payload).andExpect(status().isCreated())).get("id").asLong();
	}

}
