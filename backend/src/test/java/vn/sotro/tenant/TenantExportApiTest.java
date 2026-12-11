package vn.sotro.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.sotro.support.IntegrationTest;

@ExtendWith(OutputCaptureExtension.class)
class TenantExportApiTest extends IntegrationTest {

	private static final String EXPORT = "/api/v1/tenants/export?propertyId={propertyId}";
	private static final String BOM = "\uFEFF";
	private static final String HEADER = "STT;Họ và tên;Số điện thoại;Số CCCD;Quê quán;Năm sinh;Phòng;Ngày bắt đầu ở";

	private long createTenant(TestOwner owner, String name, String phone, String idNumber, String hometown,
			Integer birthYear) throws Exception {
		return read(postAs(owner, "/api/v1/tenants", body("fullName", name, "phone", phone, "idNumber", idNumber,
				"idNumberBasisConfirmed", idNumber != null && !idNumber.isBlank(), "hometown", hometown,
				"birthYear", birthYear)).andExpect(status().isCreated())).get("id").asLong();
	}

	private long startContract(TestOwner owner, long roomId, String startDate, long representative,
			Long... others) throws Exception {
		List<Long> tenantIds = new java.util.ArrayList<>(List.of(representative));
		tenantIds.addAll(List.of(others));
		return read(postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", startDate,
				"rentPrice", 2_000_000, "deposit", 0, "billingDay", 5, "tenantIds", tenantIds,
				"representativeTenantId", representative)).andExpect(status().isCreated())).get("id").asLong();
	}

	private String csv(MockHttpServletResponse response) {
		return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	@Test
	void exportsHeaderBomAndRowsOfActiveTenantsWithFullIdNumber(CapturedOutput output) throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long an = createTenant(owner, "Nguyễn Văn An", "0912345678", "001 234 567 890", "Bắc Ninh", 1995);
		long binh = createTenant(owner, "Trần Thị Bình", null, null, null, null);
		long cuong = createTenant(owner, "Lê Văn Cường", "0987654321", "012345678901", "Hà Nam", 2000);
		startContract(owner, roomA, "2026-03-05", an, binh);
		startContract(owner, roomB, "2026-04-20", cuong);

		int logOffset = output.getAll().length();
		MockHttpServletResponse response = getAs(owner, EXPORT, propertyId)
				.andExpect(status().isOk()).andReturn().getResponse();

		assertThat(response.getContentType()).startsWith("text/csv").containsIgnoringCase("charset=UTF-8");
		assertThat(response.getHeader("Content-Disposition"))
				.isEqualTo("attachment; filename=\"khai-bao-tam-tru.csv\"");
		assertThat(response.getHeader("Cache-Control")).contains("no-store");
		String body = csv(response);
		assertThat(body).startsWith(BOM + HEADER + "\r\n");
		List<String> lines = List.of(body.substring(1).split("\r\n"));
		assertThat(lines).hasSize(4);
		// Người đại diện trước trong cùng phòng; phòng theo thứ tự mã.
		assertThat(lines.get(1)).isEqualTo("1;Nguyễn Văn An;0912345678;001234567890;Bắc Ninh;1995;P101;05/03/2026");
		assertThat(lines.get(2)).isEqualTo("2;Trần Thị Bình;;;;;P101;05/03/2026");
		assertThat(lines.get(3)).isEqualTo("3;Lê Văn Cường;0987654321;012345678901;Hà Nam;2000;P102;20/04/2026");
		// Không có dữ liệu nhạy cảm trong log.
		assertThat(output.getAll().substring(logOffset)).doesNotContain("001234567890").doesNotContain("012345678901")
				.doesNotContain("0912345678").doesNotContain("0987654321");
	}

	@Test
	void commaDelimiterIsSupportedAndOtherDelimitersRejected() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An", "0912345678", "001234567890", "Bắc Ninh", 1995);
		startContract(owner, roomId, "2026-03-05", an);

		String body = csv(getAs(owner, EXPORT + "&delimiter={d}", propertyId, ",")
				.andExpect(status().isOk()).andReturn().getResponse());
		assertThat(body).startsWith(BOM + "STT,Họ và tên,Số điện thoại,Số CCCD,Quê quán,Năm sinh,Phòng,Ngày bắt đầu ở\r\n");
		assertThat(body).contains("1,Nguyễn Văn An,0912345678,001234567890,Bắc Ninh,1995,P101,05/03/2026");

		getAs(owner, EXPORT + "&delimiter={d}", propertyId, ";").andExpect(status().isOk());
		getAs(owner, EXPORT + "&delimiter={d}", propertyId, "|")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_DELIMITER"));
		getAs(owner, EXPORT + "&delimiter={d}", propertyId, ";;").andExpect(status().isBadRequest());
	}

	@Test
	void fieldsAreEscapedAndFormulaInjectionIsNeutralized() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomA = createRoom(owner, propertyId, "P101", 1);
		long roomB = createRoom(owner, propertyId, "P102", 1);
		long quoted = createTenant(owner, "Nguyễn \"Tí\" Văn", null, null, "Thôn 1; xã A, huyện B", null);
		long formula = createTenant(owner, "=HYPERLINK(\"http://x\")", null, null, "@home", null);
		startContract(owner, roomA, "2026-03-05", quoted);
		startContract(owner, roomB, "2026-03-05", formula);

		String body = csv(getAs(owner, EXPORT, propertyId).andExpect(status().isOk()).andReturn().getResponse());

		assertThat(body).contains("1;\"Nguyễn \"\"Tí\"\" Văn\";;;\"Thôn 1; xã A, huyện B\";;P101;05/03/2026");
		assertThat(body).contains("2;\"'=HYPERLINK(\"\"http://x\"\")\";;;'@home;;P102;05/03/2026");
	}

	@Test
	void onlyTenantsOfActiveContractsInThatPropertyAreExported() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyA = createProperty(owner, "Dãy A");
		long propertyB = createProperty(owner, "Dãy B");
		long roomA = createRoom(owner, propertyA, "A101", 1);
		long roomEnded = createRoom(owner, propertyA, "A102", 1);
		long roomB = createRoom(owner, propertyB, "B101", 1);
		long active = createTenant(owner, "Khách đang ở", null, null, null, null);
		long ended = createTenant(owner, "Khách đã trả phòng", null, null, null, null);
		long otherProperty = createTenant(owner, "Khách cơ sở khác", null, null, null, null);
		createTenant(owner, "Khách chưa có hợp đồng", null, null, null, null);
		startContract(owner, roomA, "2026-03-05", active);
		long endedContract = startContract(owner, roomEnded, "2026-03-05", ended);
		startContract(owner, roomB, "2026-03-05", otherProperty);
		postAs(owner, "/api/v1/contracts/{id}/end", body("endDate", "2026-03-20", "otherCharges", 0,
				"allowMissingMeters", true), endedContract).andExpect(status().isOk());

		String body = csv(getAs(owner, EXPORT, propertyA).andExpect(status().isOk()).andReturn().getResponse());

		assertThat(body).contains("Khách đang ở").doesNotContain("Khách đã trả phòng")
				.doesNotContain("Khách cơ sở khác").doesNotContain("Khách chưa có hợp đồng");
		assertThat(body.substring(1).split("\r\n")).hasSize(2);
	}

	@Test
	void propertyWithoutResidentsExportsHeaderOnly() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");

		String body = csv(getAs(owner, EXPORT, propertyId).andExpect(status().isOk()).andReturn().getResponse());

		assertThat(body).isEqualTo(BOM + HEADER + "\r\n");
	}

	@Test
	void ownerCannotExportAnotherOwnersTenants() throws Exception {
		TestOwner owner = registerOwner("Chủ A");
		TestOwner intruder = registerOwner("Chủ B");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long an = createTenant(owner, "Nguyễn Văn An", "0912345678", "001234567890", "Bắc Ninh", 1995);
		startContract(owner, roomId, "2026-03-05", an);

		getAs(intruder, EXPORT, propertyId)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROPERTY_NOT_FOUND"));
		mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
				"/api/v1/tenants/export?propertyId=" + propertyId)).andExpect(status().isUnauthorized());
		// Chủ B xuất cơ sở của chính mình thì không thấy khách của chủ A.
		long ownProperty = createProperty(intruder, "Dãy B");
		String body = csv(getAs(intruder, EXPORT, ownProperty).andExpect(status().isOk()).andReturn().getResponse());
		assertThat(body).doesNotContain("Nguyễn Văn An").doesNotContain("001234567890");
	}

}
