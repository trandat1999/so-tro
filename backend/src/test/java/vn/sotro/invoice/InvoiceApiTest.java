package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import vn.sotro.support.IntegrationTest;

class InvoiceApiTest extends IntegrationTest {

	private static final String GENERATE = "/api/v1/invoices/generate";
	private static final String INVOICES = "/api/v1/invoices?propertyId={propertyId}&period={period}";
	private static final String INVOICE = "/api/v1/invoices/{invoiceId}";
	private static final String BULK = "/api/v1/meter-readings/bulk";
	private static final String CONTRACTS = "/api/v1/contracts";
	private static final String END = "/api/v1/contracts/{contractId}/end";

	@Autowired
	JdbcTemplate jdbc;

	/** Cơ sở có điện 3.500 đ/kWh, nước 20.000 đ/m³ và phí rác 20.000 đ/phòng, một phòng P101 đã có khách. */
	private record Site(TestOwner owner, long propertyId, long roomId, long tenantId, long electricId, long waterId,
			long trashId) {
	}

	private Site newSite() throws Exception {
		TestOwner owner = registerOwner("Chủ trọ");
		long propertyId = createProperty(owner, "Dãy A");
		long roomId = createRoom(owner, propertyId, "P101", 1);
		long tenantId = read(postAs(owner, "/api/v1/tenants", body("fullName", "Nguyễn Văn An"))
				.andExpect(status().isCreated())).get("id").asLong();
		long trashId = read(postAs(owner, "/api/v1/services", body("propertyId", propertyId, "name", "Phí rác",
				"type", "FIXED", "unit", "phòng", "unitPrice", 20_000)).andExpect(status().isCreated())).get("id")
				.asLong();
		long electric = 0;
		long water = 0;
		JsonNode services = read(getAs(owner, "/api/v1/services?propertyId={propertyId}", propertyId));
		for (JsonNode service : services) {
			if ("ELECTRIC".equals(service.get("type").asString())) {
				electric = service.get("id").asLong();
			}
			if ("WATER".equals(service.get("type").asString())) {
				water = service.get("id").asLong();
			}
		}
		return new Site(owner, propertyId, roomId, tenantId, electric, water, trashId);
	}

	private long startContract(Site site, long roomId, String startDate, String rent) throws Exception {
		return startContract(site, roomId, startDate, rent, 5_000_000);
	}

	private long startContract(Site site, long roomId, String startDate, String rent, long deposit) throws Exception {
		return read(postAs(site.owner(), CONTRACTS, body("roomId", roomId, "startDate", startDate,
				"rentPrice", rent, "deposit", deposit, "billingDay", 5,
				"tenantIds", List.of(site.tenantId()), "representativeTenantId", site.tenantId()))
				.andExpect(status().isCreated())).get("id").asLong();
	}

	/** Chốt điện và nước của phòng trong một kỳ (đã có kỳ trước thì không cần chỉ số đầu). */
	private ResultActions readings(Site site, long roomId, String period, Object electric, Object water,
			Object previousElectric, Object previousWater) throws Exception {
		return putAs(site.owner(), BULK, body("propertyId", site.propertyId(), "period", period, "items", List.of(
				body("roomId", roomId, "serviceId", site.electricId(), "currentValue", electric,
						"previousValue", previousElectric),
				body("roomId", roomId, "serviceId", site.waterId(), "currentValue", water,
						"previousValue", previousWater))));
	}

	/** Chốt chỉ số kỳ đầu (điện 100, nước 10) để các kỳ sau có chỉ số trước. */
	private void firstReadings(Site site, long roomId, String period) throws Exception {
		readings(site, roomId, period, 100, 10, 100, 10).andExpect(status().isOk());
	}

	private JsonNode generate(Site site, String period, Boolean allowMissing) throws Exception {
		return read(postAs(site.owner(), GENERATE, body("propertyId", site.propertyId(), "period", period,
				"allowMissingMeters", allowMissing)).andExpect(status().isOk()));
	}

	private JsonNode invoiceFor(Site site, String period) throws Exception {
		JsonNode list = read(getAs(site.owner(), INVOICES, site.propertyId(), period)
				.andExpect(status().isOk()));
		return list.get("content").get(0);
	}

	@Test
	void generatesInvoiceWithRentMetersAndFixedLines() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());

		JsonNode result = generate(site, "2026-02", false);
		assertThat(result.get("created").asInt()).isEqualTo(1);

		JsonNode invoice = invoiceFor(site, "2026-02");
		assertThat(invoice.get("roomCode").asString()).isEqualTo("P101");
		// 3.000.000 + 50 kWh × 3.500 + 3 m³ × 20.000 + phí rác 20.000
		assertThat(invoice.get("totalAmount").asLong()).isEqualTo(3_255_000L);
		assertThat(invoice.get("status").asString()).isEqualTo("UNPAID");

		getAs(site.owner(), INVOICE, invoice.get("id").asLong())
				.andExpect(jsonPath("$.lines[*].type").value(hasItem("RENT")))
				.andExpect(jsonPath("$.lines[*].type").value(hasItem("ELECTRIC")))
				.andExpect(jsonPath("$.lines[*].type").value(hasItem("WATER")))
				.andExpect(jsonPath("$.lines[*].type").value(hasItem("FIXED")))
				.andExpect(jsonPath("$.lines", hasSize(4)))
				.andExpect(jsonPath("$.billedTo").value("2026-02-28"))
				.andExpect(jsonPath("$.publicToken").isNotEmpty());
	}

	@Test
	void generatingAgainIsIdempotent() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());

		generate(site, "2026-02", false);
		JsonNode again = generate(site, "2026-02", false);

		assertThat(again.get("created").asInt()).isZero();
		assertThat(again.get("updated").asInt()).isEqualTo(1);
		getAs(site.owner(), INVOICES, site.propertyId(), "2026-02")
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void missingMetersBlockGenerationUnlessOwnerAllowsDraft() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");

		postAs(site.owner(), GENERATE, body("propertyId", site.propertyId(), "period", "2026-03"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSING_METER_READINGS"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("rooms[0]"));
		getAs(site.owner(), INVOICES, site.propertyId(), "2026-03")
				.andExpect(jsonPath("$.totalElements").value(0));

		JsonNode draft = generate(site, "2026-03", true);
		assertThat(draft.get("created").asInt()).isEqualTo(1);
		assertThat(draft.get("meterWarnings").size()).isEqualTo(1);
		JsonNode invoice = invoiceFor(site, "2026-03");
		getAs(site.owner(), INVOICE, invoice.get("id").asLong())
				.andExpect(jsonPath("$.lines", hasSize(2)))
				.andExpect(jsonPath("$.lines[*].type").value(org.hamcrest.Matchers.not(hasItem("ELECTRIC"))));

		// Chốt chỉ số xong thì bấm tạo lại sẽ cập nhật hóa đơn chưa thanh toán.
		firstReadings(site, site.roomId(), "2026-02");
		readings(site, site.roomId(), "2026-03", 160, 13, null, null).andExpect(status().isOk());
		JsonNode regenerated = generate(site, "2026-03", false);
		assertThat(regenerated.get("updated").asInt()).isEqualTo(1);
		getAs(site.owner(), INVOICE, invoice.get("id").asLong())
				.andExpect(jsonPath("$.lines[*].type").value(hasItem("ELECTRIC")));
	}

	@Test
	void paidInvoiceIsKeptAndReported() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		JsonNode invoice = invoiceFor(site, "2026-02");
		// Thanh toán sẽ có ở giai đoạn 7. Ở đây giả lập bằng cách ghi số đã thu thẳng vào database.
		jdbc.update("update invoice set paid_amount = 1000 where id = ?", invoice.get("id").asLong());

		JsonNode again = generate(site, "2026-02", false);

		assertThat(again.get("updated").asInt()).isZero();
		assertThat(again.get("skippedPaid").size()).isEqualTo(1);
		assertThat(invoiceFor(site, "2026-02").get("totalAmount").asLong())
				.isEqualTo(3_255_000L);
	}

	@Test
	void moveInMidMonthProratesRentOnInvoice() throws Exception {
		Site site = newSite();
		// Vào ở 15/2/2026: 14 ngày trên 28 ngày. 2.800.000 × 14 / 28 = 1.400.000 (không có điện nước kỳ đầu).
		startContract(site, site.roomId(), "2026-02-15", "2800000");
		readings(site, site.roomId(), "2026-02", 0, 0, 0, 0).andExpect(status().isOk());

		generate(site, "2026-02", false);

		assertThat(invoiceFor(site, "2026-02").get("totalAmount").asLong())
				.isEqualTo(1_400_000L + 20_000L);
	}

	@Test
	void unpaidDebtMovesToNextInvoiceAsOwnLine() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		readings(site, site.roomId(), "2026-03", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		generate(site, "2026-03", false);

		JsonNode march = invoiceFor(site, "2026-03");
		// Tháng 3 không dùng thêm điện nước: 3.000.000 + 20.000 + nợ tháng 2 (3.255.000) = 6.275.000
		assertThat(march.get("totalAmount").asLong()).isEqualTo(6_275_000L);
		getAs(site.owner(), INVOICE, march.get("id").asLong())
				.andExpect(jsonPath("$.lines[?(@.type == 'DEBT')].amount").value(hasItem(3_255_000)));
	}

	@Test
	void endingContractBillsFinalInvoiceUpToEndDateAndSettlesDeposit() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());

		// Trả phòng 14/2/2026 (28 ngày): tiền phòng 1.500.000 + điện 175.000 + nước 60.000 + phí rác 20.000.
		// Cọc 5.000.000 - 1.755.000 - chi phí khác 200.000 = 3.045.000.
		postAs(site.owner(), END, body("endDate", "2026-02-14", "otherCharges", 200_000), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.contract.status").value("ENDED"))
				.andExpect(jsonPath("$.settlement.finalInvoiceTotal").value(1_755_000))
				.andExpect(jsonPath("$.settlement.refundAmount").value(3_045_000));

		getAs(site.owner(), INVOICES, site.propertyId(), "2026-02")
				.andExpect(jsonPath("$.totalElements").value(1));
		getAs(site.owner(), CONTRACTS + "/{contractId}", contractId)
				.andExpect(jsonPath("$.status").value("ENDED"));
	}

	@Test
	void endingWithMissingMetersIsRolledBackUnlessAllowed() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000");

		postAs(site.owner(), END, body("endDate", "2026-02-14", "otherCharges", 0), contractId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MISSING_METER_READINGS"));
		// Thao tác bị hủy: hợp đồng vẫn đang hiệu lực, phòng vẫn đang ở.
		getAs(site.owner(), CONTRACTS + "/{contractId}", contractId)
				.andExpect(jsonPath("$.status").value("ACTIVE"));
		getAs(site.owner(), "/api/v1/properties/{propertyId}/rooms/{roomId}", site.propertyId(), site.roomId())
				.andExpect(jsonPath("$.status").value("OCCUPIED"));
	}

	@Test
	void depositCoversFinalInvoiceAndRoomHasNoDebt() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());

		// Cọc 5.000.000 trừ 1.755.000 vào hóa đơn cuối, còn lại 3.245.000 hoàn khách.
		postAs(site.owner(), END, body("endDate", "2026-02-14", "otherCharges", 0), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.settlement.depositApplied").value(1_755_000))
				.andExpect(jsonPath("$.settlement.refundAmount").value(3_245_000));

		long invoiceId = invoiceFor(site, "2026-02").get("id").asLong();
		getAs(site.owner(), INVOICE, invoiceId).andExpect(jsonPath("$.status").value("PAID"));
		getAs(site.owner(), "/api/v1/invoices/{invoiceId}/payments", invoiceId)
				.andExpect(jsonPath("$[0].method").value("DEPOSIT"))
				.andExpect(jsonPath("$[0].amount").value(1_755_000));
		getAs(site.owner(), "/api/v1/invoices/debts?propertyId={propertyId}", site.propertyId())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void depositSmallerThanFinalInvoiceLeavesRemainderAsDebt() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000", 1_000_000);
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());

		// Cọc 1.000.000 không đủ: trừ hết vào hóa đơn cuối, phần còn lại 755.000 nằm thành công nợ phòng.
		postAs(site.owner(), END, body("endDate", "2026-02-14", "otherCharges", 0), contractId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.settlement.depositApplied").value(1_000_000))
				// outstandingAmount là số phải thu của hóa đơn cuối trước khi trừ cọc.
				.andExpect(jsonPath("$.settlement.outstandingAmount").value(1_755_000))
				.andExpect(jsonPath("$.settlement.refundAmount").value(0));

		long invoiceId = invoiceFor(site, "2026-02").get("id").asLong();
		getAs(site.owner(), INVOICE, invoiceId)
				.andExpect(jsonPath("$.status").value("PARTIAL"))
				.andExpect(jsonPath("$.paidAmount").value(1_000_000));
		getAs(site.owner(), "/api/v1/invoices/debts?propertyId={propertyId}", site.propertyId())
				.andExpect(jsonPath("$[0].debt").value(755_000));
	}

	@Test
	void depositCannotBeRecordedOrDeletedByHand() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		long invoiceId = invoiceFor(site, "2026-02").get("id").asLong();

		postAs(site.owner(), "/api/v1/invoices/{invoiceId}/payments", body("amount", 1_000, "method", "DEPOSIT"),
				invoiceId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_METHOD"));

		postAs(site.owner(), END, body("endDate", "2026-02-14", "otherCharges", 0), contractId)
				.andExpect(status().isOk());
		long depositId = read(getAs(site.owner(), "/api/v1/invoices/{invoiceId}/payments", invoiceId))
				.get(0).get("id").asLong();
		deleteAs(site.owner(), "/api/v1/payments/{paymentId}", depositId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DEPOSIT_NOT_DELETABLE"));
	}

	@Test
	void contractWithInvoicesCannotBeDeleted() throws Exception {
		Site site = newSite();
		long contractId = startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);

		deleteAs(site.owner(), CONTRACTS + "/{contractId}", contractId)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONTRACT_HAS_INVOICES"));
	}

	@Test
	void futurePeriodIsRejected() throws Exception {
		Site site = newSite();

		postAs(site.owner(), GENERATE, body("propertyId", site.propertyId(), "period", "2099-01"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PERIOD_IN_FUTURE"));
	}

	@Test
	void ownerCannotGenerateOrReadAnotherOwnersInvoices() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		long invoiceId = invoiceFor(site, "2026-02").get("id").asLong();
		TestOwner intruder = registerOwner("Chủ B");

		postAs(intruder, GENERATE, body("propertyId", site.propertyId(), "period", "2026-02"))
				.andExpect(status().isNotFound());
		getAs(intruder, INVOICE, invoiceId).andExpect(status().isNotFound());
		getAs(intruder, INVOICES, site.propertyId(), "2026-02").andExpect(status().isNotFound());
	}

	/** Thêm phòng thứ hai (P102) có hợp đồng riêng, đã có chỉ số kỳ 2026-01 và 2026-02. */
	private long addSecondRoom(Site site) throws Exception {
		long roomId = createRoom(site.owner(), site.propertyId(), "P102", 1);
		long tenantId = read(postAs(site.owner(), "/api/v1/tenants", body("fullName", "Trần Văn Bình"))
				.andExpect(status().isCreated())).get("id").asLong();
		postAs(site.owner(), CONTRACTS, body("roomId", roomId, "startDate", "2026-01-01", "rentPrice", "2000000",
				"deposit", 0, "billingDay", 5, "tenantIds", List.of(tenantId), "representativeTenantId", tenantId))
				.andExpect(status().isCreated());
		firstReadings(site, roomId, "2026-01");
		readings(site, roomId, "2026-02", 150, 13, null, null).andExpect(status().isOk());
		return roomId;
	}

	@Test
	void openOnlyListsOnlyUnpaidAndPartialInvoices() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		long roomB = addSecondRoom(site);
		generate(site, "2026-02", false);
		JsonNode all = read(getAs(site.owner(), INVOICES, site.propertyId(), "2026-02"));
		long paidInvoice = 0;
		long partialInvoice = 0;
		for (JsonNode invoice : all.get("content")) {
			if ("P101".equals(invoice.get("roomCode").asString())) {
				paidInvoice = invoice.get("id").asLong();
			} else {
				partialInvoice = invoice.get("id").asLong();
			}
		}
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 3_255_000, "method", "CASH"),
				paidInvoice).andExpect(status().isCreated());
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 100_000, "method", "CASH"),
				partialInvoice).andExpect(status().isCreated());

		getAs(site.owner(), INVOICES + "&openOnly=true", site.propertyId(), "2026-02")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].roomId").value(roomB))
				.andExpect(jsonPath("$.content[0].status").value("PARTIAL"));
		getAs(site.owner(), INVOICES + "&openOnly=false", site.propertyId(), "2026-02")
				.andExpect(jsonPath("$.totalElements").value(2));
		getAs(site.owner(), INVOICES, site.propertyId(), "2026-02")
				.andExpect(jsonPath("$.totalElements").value(2));
	}

	@Test
	void roomIdFilterReturnsOnlyThatRoomsInvoices() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		long roomB = addSecondRoom(site);
		generate(site, "2026-02", false);

		getAs(site.owner(), INVOICES + "&roomId={roomId}", site.propertyId(), "2026-02", roomB)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].roomCode").value("P102"));
		getAs(site.owner(), INVOICES + "&roomId={roomId}", site.propertyId(), "2026-02", site.roomId())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].roomCode").value("P101"));
	}

	@Test
	void roomIdOfAnotherOwnerOrAnotherPropertyIsNotFound() throws Exception {
		Site site = newSite();
		TestOwner intruder = registerOwner("Chủ B");
		long foreignProperty = createProperty(intruder, "Dãy B");
		long foreignRoom = createRoom(intruder, foreignProperty, "B101", 1);
		long otherPropertyRoom = createRoom(site.owner(), createProperty(site.owner(), "Dãy C"), "C101", 1);

		getAs(site.owner(), INVOICES + "&roomId={roomId}", site.propertyId(), "2026-02", foreignRoom)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
		getAs(site.owner(), INVOICES + "&roomId={roomId}", site.propertyId(), "2026-02", otherPropertyRoom)
				.andExpect(status().isNotFound());
		getAs(intruder, INVOICES + "&roomId={roomId}", site.propertyId(), "2026-02", site.roomId())
				.andExpect(status().isNotFound());
	}

	@Test
	void oldInvoiceIsMarkedCarriedOverOnceNextPeriodExists() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		readings(site, site.roomId(), "2026-03", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		long februaryId = invoiceFor(site, "2026-02").get("id").asLong();

		getAs(site.owner(), INVOICE, februaryId)
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.carriedToPeriod").doesNotExist());

		generate(site, "2026-03", false);
		long marchId = invoiceFor(site, "2026-03").get("id").asLong();
		getAs(site.owner(), INVOICE, februaryId)
				.andExpect(jsonPath("$.carriedOver").value(true))
				.andExpect(jsonPath("$.carriedToPeriod").value("2026-03"));
		getAs(site.owner(), INVOICE, marchId)
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.carriedToPeriod").doesNotExist());
	}

	@Test
	void fullyPaidOldInvoiceIsNotCarriedOverEvenWhenNextPeriodExists() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		readings(site, site.roomId(), "2026-03", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);
		long februaryId = invoiceFor(site, "2026-02").get("id").asLong();
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 3_255_000, "method", "CASH"),
				februaryId).andExpect(status().isCreated());
		generate(site, "2026-03", false);

		// Nợ đã trả đủ nên không có gì chuyển sang kỳ sau, dù kỳ sau đã tồn tại.
		getAs(site.owner(), INVOICE, februaryId)
				.andExpect(jsonPath("$.status").value("PAID"))
				.andExpect(jsonPath("$.carriedOver").value(false))
				.andExpect(jsonPath("$.carriedToPeriod").doesNotExist());
		// Hóa đơn kỳ sau không mang nợ cũ (đã trả đủ).
		long marchId = invoiceFor(site, "2026-03").get("id").asLong();
		getAs(site.owner(), INVOICE, marchId).andExpect(jsonPath("$.carriedOver").value(false));
	}

	@Test
	void listItemsExposeCarryOverFlagsPerSemantics() throws Exception {
		Site site = newSite();
		startContract(site, site.roomId(), "2026-01-01", "3000000");
		firstReadings(site, site.roomId(), "2026-01");
		readings(site, site.roomId(), "2026-02", 150, 13, null, null).andExpect(status().isOk());
		readings(site, site.roomId(), "2026-03", 150, 13, null, null).andExpect(status().isOk());
		long roomB = addSecondRoom(site);
		readings(site, roomB, "2026-03", 150, 13, null, null).andExpect(status().isOk());
		generate(site, "2026-02", false);

		// P101 còn nợ tháng 2; P102 trả đủ tháng 2 (2.255.000) rồi mới lập tháng 3.
		JsonNode february = read(getAs(site.owner(), INVOICES, site.propertyId(), "2026-02"));
		long paidInvoice = 0;
		for (JsonNode invoice : february.get("content")) {
			if (invoice.get("roomId").asLong() == roomB) {
				paidInvoice = invoice.get("id").asLong();
			}
		}
		postAs(site.owner(), "/api/v1/invoices/{id}/payments", body("amount", 2_255_000, "method", "CASH"),
				paidInvoice).andExpect(status().isCreated());
		generate(site, "2026-03", false);

		JsonNode all = read(getAs(site.owner(), "/api/v1/invoices?propertyId={propertyId}&size=50", site.propertyId()));
		int checked = 0;
		for (JsonNode item : all.get("content")) {
			String room = item.get("roomCode").asString();
			String period = item.get("period").asString();
			boolean hasLater = "2026-02".equals(period);
			boolean outstanding = item.get("outstanding").asLong() > 0;
			boolean expected = hasLater && outstanding;
			assertThat(item.get("carriedOver").asBoolean()).as(room + " " + period).isEqualTo(expected);
			if (expected) {
				assertThat(item.get("carriedToPeriod").asString()).isEqualTo("2026-03");
			} else {
				assertThat(item.get("carriedToPeriod").isNull()).as(room + " " + period).isTrue();
			}
			checked++;
		}
		// 2 hóa đơn P101 (T2, T3) + 2 hóa đơn P102 (T2, T3).
		assertThat(checked).isEqualTo(4);
	}

}
