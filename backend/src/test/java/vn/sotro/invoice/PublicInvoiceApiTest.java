package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class PublicInvoiceApiTest extends IntegrationTest {

	private static final String PUBLIC = "/api/v1/public/invoices/{token}";
	private static final String TENANT_NAME = "Nguyễn Văn An";
	private static final String TENANT_PHONE = "0912345678";
	private static final String TENANT_CCCD = "001234567890";

	@Autowired
	JdbcTemplate jdbc;

	private record Site(TestOwner owner, long propertyId, long roomId, long contractId) {
	}

	private Site newSite(String bankName, String bankAccount) throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = read(postAs(owner, "/api/v1/properties", body("name", "Dãy A", "address", "Tiên Sơn",
				"bankName", bankName, "bankAccount", bankAccount, "bankAccountName", "NGUYEN VAN CHU"))
				.andExpect(status().isCreated())).get("id").asLong();
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long tenantId = read(postAs(owner, "/api/v1/tenants", body("fullName", TENANT_NAME, "phone", TENANT_PHONE,
				"idNumber", TENANT_CCCD, "idNumberBasisConfirmed", true, "hometown", "Bắc Ninh"))
				.andExpect(status().isCreated())).get("id").asLong();
		long contractId = read(postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", "2026-01-01",
				"rentPrice", 3_000_000, "deposit", 0, "billingDay", 5, "tenantIds", List.of(tenantId),
				"representativeTenantId", tenantId)).andExpect(status().isCreated())).get("id").asLong();
		return new Site(owner, propertyId, roomId, contractId);
	}

	private Site newSite() throws Exception {
		return newSite("Vietcombank", "0123456789");
	}

	private void generate(Site site, String period) throws Exception {
		postAs(site.owner(), "/api/v1/invoices/generate",
				body("propertyId", site.propertyId(), "period", period, "allowMissingMeters", true))
				.andExpect(status().isOk());
	}

	private JsonNode staffInvoice(Site site, String period) throws Exception {
		JsonNode list = read(getAs(site.owner(), "/api/v1/invoices?propertyId={propertyId}&period={period}",
				site.propertyId(), period));
		long id = list.get("content").get(0).get("id").asLong();
		return read(getAs(site.owner(), "/api/v1/invoices/{id}", id));
	}

	private ResultActions publicGet(String token) throws Exception {
		return mvc.perform(get(PUBLIC, token));
	}

	@Test
	void showsInvoiceToAnonymousVisitorWithQrForOutstandingAmount() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		JsonNode invoice = staffInvoice(site, "2026-02");
		long invoiceId = invoice.get("id").asLong();
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 1_000_000, "method", "TRANSFER",
				"note", "ghi chú riêng của chủ trọ"), invoiceId).andExpect(status().isCreated());

		MockHttpServletResponse response = publicGet(invoice.get("publicToken").asString())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.roomCode").value("P101"))
				.andExpect(jsonPath("$.propertyName").value("Dãy A"))
				.andExpect(jsonPath("$.period").value("2026-02"))
				.andExpect(jsonPath("$.billedTo").value("2026-02-28"))
				.andExpect(jsonPath("$.dueDate").value("2026-03-05"))
				.andExpect(jsonPath("$.status").value("PARTIAL"))
				.andExpect(jsonPath("$.totalAmount").value(3_000_000))
				.andExpect(jsonPath("$.paidAmount").value(1_000_000))
				.andExpect(jsonPath("$.outstandingAmount").value(2_000_000))
				.andExpect(jsonPath("$.lines[0].type").value("RENT"))
				.andExpect(jsonPath("$.lines[0].amount").value(3_000_000))
				.andExpect(jsonPath("$.payments[0].method").value("TRANSFER"))
				.andExpect(jsonPath("$.payments[0].amount").value(1_000_000))
				.andExpect(jsonPath("$.payments[0].paidAt").isNotEmpty())
				.andExpect(jsonPath("$.bank.bankName").value("Vietcombank"))
				.andExpect(jsonPath("$.bank.bankAccount").value("0123456789"))
				.andExpect(jsonPath("$.bank.bankAccountName").value("NGUYEN VAN CHU"))
				.andExpect(jsonPath("$.transferContent").value("TIEN TRO P101 T02 2026"))
				.andExpect(jsonPath("$.qrImageUrl").value("https://img.vietqr.io/image/970436-0123456789-compact2.png"
						+ "?amount=2000000&addInfo=TIEN%20TRO%20P101%20T02%202026&accountName=NGUYEN%20VAN%20CHU"))
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.carriedToPeriod").doesNotExist())
				.andReturn().getResponse();

		assertThat(response.getHeader("Cache-Control")).contains("no-store");
		assertThat(response.getHeader("X-Robots-Tag")).contains("noindex");
	}

	@Test
	void neverExposesTenantOwnerOrInternalIdentifiers() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		JsonNode invoice = staffInvoice(site, "2026-02");
		long invoiceId = invoice.get("id").asLong();
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 500_000, "method", "CASH",
				"note", "ghi chú riêng của chủ trọ"), invoiceId).andExpect(status().isCreated());

		String raw = publicGet(invoice.get("publicToken").asString()).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat(raw).doesNotContain(TENANT_NAME).doesNotContain("Văn An").doesNotContain(TENANT_PHONE)
				.doesNotContain(TENANT_CCCD).doesNotContain("Bắc Ninh")
				.doesNotContain(site.owner().phone()).doesNotContain("Chủ trọ")
				.doesNotContain("ghi chú riêng").doesNotContain("note");
		JsonNode body = json.readTree(raw);
		Set<String> fields = new java.util.TreeSet<>();
		body.propertyNames().forEach(fields::add);
		assertThat(fields).containsExactlyInAnyOrder("roomCode", "propertyName", "period", "billedTo", "dueDate",
				"status", "totalAmount", "paidAmount", "outstandingAmount", "lines", "payments", "bank",
				"transferContent", "qrImageUrl", "carriedOver", "carriedToPeriod");
		// Không có khóa id nội bộ ở bất kỳ cấp nào.
		assertThat(raw).doesNotContain("\"id\"").doesNotContain("contractId").doesNotContain("roomId")
				.doesNotContain("ownerId").doesNotContain("invoiceId").doesNotContain("publicToken");
		List<String> paymentFields = new ArrayList<>();
		body.get("payments").get(0).propertyNames().forEach(paymentFields::add);
		assertThat(paymentFields).containsExactlyInAnyOrder("paidAt", "method", "amount");
	}

	@Test
	void unknownTokenIsNotFound() throws Exception {
		publicGet("khong-ton-tai-0123456789abcdef")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("INVOICE_NOT_FOUND"));
		// Dùng id tuần tự thay cho token không tìm được hóa đơn nào.
		publicGet("1").andExpect(status().isNotFound());
	}

	@Test
	void softDeletedInvoiceIsNotFound() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		JsonNode invoice = staffInvoice(site, "2026-02");
		String token = invoice.get("publicToken").asString();
		publicGet(token).andExpect(status().isOk());

		jdbc.update("update invoice set deleted_at = now() where id = ?", invoice.get("id").asLong());

		publicGet(token).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("INVOICE_NOT_FOUND"));
	}

	@Test
	void carriedOverInvoiceHasNoQrAndPointsToTheNextPeriod() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		String februaryToken = staffInvoice(site, "2026-02").get("publicToken").asString();
		generate(site, "2026-03");
		String marchToken = staffInvoice(site, "2026-03").get("publicToken").asString();

		publicGet(februaryToken).andExpect(status().isOk())
				.andExpect(jsonPath("$.carriedOver").value(true))
				.andExpect(jsonPath("$.carriedToPeriod").value("2026-03"))
				.andExpect(jsonPath("$.qrImageUrl").doesNotExist())
				.andExpect(jsonPath("$.bank.bankAccount").value("0123456789"))
				.andExpect(jsonPath("$.outstandingAmount").value(3_000_000));
		// Tháng 3 mang theo nợ tháng 2: 3.000.000 + 3.000.000.
		publicGet(marchToken).andExpect(status().isOk())
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.totalAmount").value(6_000_000))
				.andExpect(jsonPath("$.qrImageUrl").value(org.hamcrest.Matchers.containsString("amount=6000000")));
	}

	@Test
	void fullyPaidOldInvoiceIsNotCarriedOverEvenWhenNextPeriodExists() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		JsonNode february = staffInvoice(site, "2026-02");
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 3_000_000, "method", "CASH"),
				february.get("id").asLong()).andExpect(status().isCreated());
		generate(site, "2026-03");

		publicGet(february.get("publicToken").asString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PAID"))
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.carriedToPeriod").doesNotExist())
				.andExpect(jsonPath("$.qrImageUrl").doesNotExist());
	}

	@Test
	void paidInvoiceHasNoQr() throws Exception {
		Site site = newSite();
		generate(site, "2026-02");
		JsonNode invoice = staffInvoice(site, "2026-02");
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 3_000_000, "method", "CASH"),
				invoice.get("id").asLong()).andExpect(status().isCreated());

		publicGet(invoice.get("publicToken").asString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PAID"))
				.andExpect(jsonPath("$.outstandingAmount").value(0))
				.andExpect(jsonPath("$.qrImageUrl").doesNotExist())
				.andExpect(jsonPath("$.transferContent").value("TIEN TRO P101 T02 2026"));
	}

	@Test
	void missingBankMeansNoBankAndNoQr() throws Exception {
		Site site = newSite(null, null);
		generate(site, "2026-02");
		String token = staffInvoice(site, "2026-02").get("publicToken").asString();

		publicGet(token).andExpect(status().isOk())
				.andExpect(jsonPath("$.bank").doesNotExist())
				.andExpect(jsonPath("$.qrImageUrl").doesNotExist())
				.andExpect(jsonPath("$.transferContent").value("TIEN TRO P101 T02 2026"));
	}

	@Test
	void unrecognizedBankShowsAccountButNoQr() throws Exception {
		Site site = newSite("Ngân hàng Lạ Hoắc", "9876543210");
		generate(site, "2026-02");
		String token = staffInvoice(site, "2026-02").get("publicToken").asString();

		publicGet(token).andExpect(status().isOk())
				.andExpect(jsonPath("$.bank.bankName").value("Ngân hàng Lạ Hoắc"))
				.andExpect(jsonPath("$.bank.bankAccount").value("9876543210"))
				.andExpect(jsonPath("$.qrImageUrl").doesNotExist());
	}

	@Test
	void postOnPublicPathIsNotAllowedAnonymously() throws Exception {
		mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(PUBLIC, "abc"))
				.andExpect(status().isUnauthorized());
	}

}
