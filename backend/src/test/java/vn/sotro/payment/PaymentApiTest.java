package vn.sotro.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class PaymentApiTest extends IntegrationTest {

	private static final String PAYMENTS = "/api/v1/invoices/{invoiceId}/payments";
	private static final String PAYMENT = "/api/v1/payments/{paymentId}";
	private static final String INVOICE = "/api/v1/invoices/{invoiceId}";
	private static final String DEBTS = "/api/v1/invoices/debts?propertyId={propertyId}";

	/** Một hóa đơn tháng 2/2026 của P101: tổng 3.255.000 đ (tiền phòng, 50 kWh điện, 3 m³ nước, phí rác). */
	private record Fixture(TestOwner owner, long propertyId, long roomId, long electricId, long waterId, long invoiceId) {
	}

	private Fixture invoiceOf3255000() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long tenantId = read(postAs(owner, "/api/v1/tenants", body("fullName", "Nguyễn Văn An"))
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(owner, "/api/v1/services", body("propertyId", propertyId, "name", "Phí rác", "type", "FIXED",
				"unit", "phòng", "unitPrice", 20_000)).andExpect(status().isCreated());
		JsonNode services = read(getAs(owner, "/api/v1/services?propertyId={propertyId}", propertyId));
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
		postAs(owner, "/api/v1/contracts", body("roomId", roomId, "startDate", "2026-01-01", "rentPrice", 3_000_000,
				"deposit", 5_000_000, "billingDay", 5, "tenantIds", List.of(tenantId),
				"representativeTenantId", tenantId)).andExpect(status().isCreated());
		readingsFor(owner, propertyId, roomId, "2026-01", electric, water, 100, 10, 100, 10);
		readingsFor(owner, propertyId, roomId, "2026-02", electric, water, 150, 13, null, null);
		postAs(owner, "/api/v1/invoices/generate", body("propertyId", propertyId, "period", "2026-02"))
				.andExpect(status().isOk());
		long invoiceId = read(getAs(owner, "/api/v1/invoices?propertyId={propertyId}&period=2026-02", propertyId))
				.get("content").get(0).get("id").asLong();
		return new Fixture(owner, propertyId, roomId, electric, water, invoiceId);
	}

	private void readingsFor(TestOwner owner, long propertyId, long roomId, String period, long electric, long water,
			Object currentElectric, Object currentWater, Object previousElectric, Object previousWater) throws Exception {
		putAs(owner, "/api/v1/meter-readings/bulk", body("propertyId", propertyId, "period", period, "items", List.of(
				body("roomId", roomId, "serviceId", electric, "currentValue", currentElectric,
						"previousValue", previousElectric),
				body("roomId", roomId, "serviceId", water, "currentValue", currentWater,
						"previousValue", previousWater))))
				.andExpect(status().isOk());
	}

	private void pay(Fixture f, long amount) throws Exception {
		postAs(f.owner(), PAYMENTS, body("amount", amount, "method", "TRANSFER", "note", "CK ngân hàng"), f.invoiceId())
				.andExpect(status().isCreated());
	}

	@Test
	void partialThenFullPaymentUpdatesInvoiceStatus() throws Exception {
		Fixture f = invoiceOf3255000();

		pay(f, 1_000_000);
		getAs(f.owner(), INVOICE, f.invoiceId())
				.andExpect(jsonPath("$.status").value("PARTIAL"))
				.andExpect(jsonPath("$.paidAmount").value(1_000_000))
				.andExpect(jsonPath("$.outstanding").value(2_255_000));

		pay(f, 2_255_000);
		getAs(f.owner(), INVOICE, f.invoiceId())
				.andExpect(jsonPath("$.status").value("PAID"))
				.andExpect(jsonPath("$.outstanding").value(0));
	}

	@Test
	void paymentAboveOutstandingIsRejected() throws Exception {
		Fixture f = invoiceOf3255000();

		postAs(f.owner(), PAYMENTS, body("amount", 3_255_001, "method", "CASH"), f.invoiceId())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_DEBT"));
		getAs(f.owner(), INVOICE, f.invoiceId()).andExpect(jsonPath("$.status").value("UNPAID"));
	}

	@Test
	void zeroOrMissingAmountIsRejected() throws Exception {
		Fixture f = invoiceOf3255000();

		postAs(f.owner(), PAYMENTS, body("amount", 0, "method", "CASH"), f.invoiceId())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_AMOUNT"));
		postAs(f.owner(), PAYMENTS, body("method", "CASH"), f.invoiceId())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void deletingPaymentRestoresDebtAndHidesIt() throws Exception {
		Fixture f = invoiceOf3255000();
		long paymentId = read(postAs(f.owner(), PAYMENTS, body("amount", 1_000_000, "method", "CASH"), f.invoiceId())
				.andExpect(status().isCreated())).get("id").asLong();

		deleteAs(f.owner(), PAYMENT, paymentId).andExpect(status().isNoContent());

		getAs(f.owner(), INVOICE, f.invoiceId())
				.andExpect(jsonPath("$.status").value("UNPAID"))
				.andExpect(jsonPath("$.paidAmount").value(0));
		getAs(f.owner(), PAYMENTS, f.invoiceId()).andExpect(jsonPath("$", hasSize(0)));
		deleteAs(f.owner(), PAYMENT, paymentId).andExpect(status().isNotFound());
	}

	@Test
	void paymentsAreListedInOrder() throws Exception {
		Fixture f = invoiceOf3255000();
		pay(f, 500_000);
		pay(f, 500_000);

		getAs(f.owner(), PAYMENTS, f.invoiceId())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].method").value("TRANSFER"))
				.andExpect(jsonPath("$[0].note").value("CK ngân hàng"));
	}

	@Test
	void debtsListRoomsWithUnpaidInvoicesAndDropsThemWhenPaid() throws Exception {
		Fixture f = invoiceOf3255000();

		getAs(f.owner(), DEBTS, f.propertyId())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].roomCode").value("P101"))
				.andExpect(jsonPath("$[0].debt").value(3_255_000));

		pay(f, 3_255_000);
		getAs(f.owner(), DEBTS, f.propertyId()).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void carriedDebtIsCountedOnceAndOldInvoiceStopsTakingPayments() throws Exception {
		Fixture f = invoiceOf3255000();
		// Tháng 3 không dùng thêm điện nước: hóa đơn gồm tiền phòng 3.000.000, phí rác 20.000 và nợ tháng 2 3.255.000.
		readingsFor(f.owner(), f.propertyId(), f.roomId(), "2026-03", f.electricId(), f.waterId(), 150, 13, null, null);
		postAs(f.owner(), "/api/v1/invoices/generate", body("propertyId", f.propertyId(), "period", "2026-03"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(1));

		// Công nợ phòng là 6.275.000 (hóa đơn tháng 3 đã gồm nợ tháng 2), không phải cộng cả hai hóa đơn.
		getAs(f.owner(), DEBTS, f.propertyId())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].debt").value(6_275_000));

		// Hóa đơn tháng 2 đã chuyển nợ: không thu thêm, không lập lại kỳ cũ.
		postAs(f.owner(), PAYMENTS, body("amount", 1_000_000, "method", "CASH"), f.invoiceId())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVOICE_CARRIED_OVER"));
		postAs(f.owner(), "/api/v1/invoices/generate", body("propertyId", f.propertyId(), "period", "2026-02"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.created").value(0))
				.andExpect(jsonPath("$.updated").value(0))
				.andExpect(jsonPath("$.skippedLaterPeriod", hasSize(1)));

		// Thu ở hóa đơn tháng 3 thì công nợ giảm đúng số đã thu.
		long marchId = read(getAs(f.owner(), "/api/v1/invoices?propertyId={propertyId}&period=2026-03",
				f.propertyId())).get("content").get(0).get("id").asLong();
		postAs(f.owner(), PAYMENTS, body("amount", 1_000_000, "method", "TRANSFER"), marchId)
				.andExpect(status().isCreated());
		getAs(f.owner(), DEBTS, f.propertyId()).andExpect(jsonPath("$[0].debt").value(5_275_000));
	}

	@Test
	void ownerCannotPayOrDeleteAnotherOwnersInvoiceOrPayment() throws Exception {
		Fixture f = invoiceOf3255000();
		long paymentId = read(postAs(f.owner(), PAYMENTS, body("amount", 1_000, "method", "CASH"), f.invoiceId())
				.andExpect(status().isCreated())).get("id").asLong();
		TestOwner intruder = registerOwner("Chủ B");

		postAs(intruder, PAYMENTS, body("amount", 1_000, "method", "CASH"), f.invoiceId())
				.andExpect(status().isNotFound());
		getAs(intruder, PAYMENTS, f.invoiceId()).andExpect(status().isNotFound());
		deleteAs(intruder, PAYMENT, paymentId).andExpect(status().isNotFound());
		getAs(intruder, DEBTS, f.propertyId()).andExpect(status().isNotFound());

		assertThat(read(getAs(f.owner(), PAYMENTS, f.invoiceId())).size()).isEqualTo(1);
	}

}
