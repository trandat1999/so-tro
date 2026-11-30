package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class BankApiTest extends IntegrationTest {

	private static final String BANKS = "/api/v1/banks";

	@Test
	void requiresAuthentication() throws Exception {
		mvc.perform(get(BANKS)).andExpect(status().isUnauthorized());
	}

	@Test
	void listsSupportedBanksSortedByNameWithOnlyNameAndFullName() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");

		JsonNode banks = read(getAs(owner, BANKS).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").isNotEmpty())
				.andExpect(jsonPath("$[0].fullName").isNotEmpty()));

		assertThat(banks.isArray()).isTrue();
		assertThat(banks.size()).isGreaterThan(20);
		List<String> names = new ArrayList<>();
		for (JsonNode bank : banks) {
			List<String> fields = new ArrayList<>();
			bank.propertyNames().forEach(fields::add);
			assertThat(fields).containsExactlyInAnyOrder("name", "fullName");
			names.add(bank.get("name").asString());
		}
		assertThat(names).isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
		assertThat(names).doesNotHaveDuplicates();
		assertThat(names).contains("Vietcombank", "Techcombank", "MBBank", "BIDV");
	}

	@Test
	void everyListedNameResolvesToABinSoQrCanBeBuilt() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		JsonNode banks = read(getAs(owner, BANKS).andExpect(status().isOk()));

		for (JsonNode bank : banks) {
			String name = bank.get("name").asString();
			assertThat(VietQrBanks.binFor(name)).as(name).isPresent();
		}
	}

	@Test
	void anyOwnerSeesTheSameList() throws Exception {
		TestOwner first = registerOwner("Chủ A");
		TestOwner second = registerOwner("Chủ B");

		assertThat(read(getAs(first, BANKS))).isEqualTo(read(getAs(second, BANKS)));
	}

}
