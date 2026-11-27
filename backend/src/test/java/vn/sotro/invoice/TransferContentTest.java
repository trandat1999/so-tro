package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TransferContentTest {

	@Test
	void formatsRoomAndPeriod() {
		assertThat(TransferContent.forInvoice("P101", "2026-02")).isEqualTo("TIEN TRO P101 T02 2026");
		assertThat(TransferContent.forInvoice("p101", "2026-11")).isEqualTo("TIEN TRO P101 T11 2026");
	}

	@Test
	void removesVietnameseDiacriticsAndMapsDCrossed() {
		assertThat(TransferContent.forInvoice("Phòng Đ-12", "2026-11")).isEqualTo("TIEN TRO PHONG D12 T11 2026");
		assertThat(TransferContent.normalize("đường Hà Nội!!")).isEqualTo("DUONG HA NOI");
		assertThat(TransferContent.normalize("Nguyễn Thị Ngọc Ánh")).isEqualTo("NGUYEN THI NGOC ANH");
	}

	@Test
	void keepsOnlyLettersDigitsAndSingleSpaces() {
		assertThat(TransferContent.forInvoice("P.1  0/1", "2026-01")).isEqualTo("TIEN TRO P1 01 T01 2026");
		assertThat(TransferContent.normalize("  a  \t b\n c ")).isEqualTo("A B C");
		assertThat(TransferContent.normalize("a_b-c@d#")).isEqualTo("ABCD");
	}

	@Test
	void handlesNullAndEmpty() {
		assertThat(TransferContent.normalize(null)).isEmpty();
		assertThat(TransferContent.normalize("   ")).isEmpty();
		assertThat(TransferContent.forInvoice("", "2026-02")).isEqualTo("TIEN TRO T02 2026");
	}

	@Test
	void neverExceedsFiftyCharactersAndKeepsThePeriod() {
		String longCode = "P".repeat(60);

		String content = TransferContent.forInvoice(longCode, "2026-02");

		assertThat(content).hasSizeLessThanOrEqualTo(TransferContent.MAX_LENGTH);
		assertThat(content).startsWith("TIEN TRO PPP").endsWith(" T02 2026");
		assertThat(TransferContent.normalize("A".repeat(80))).hasSize(TransferContent.MAX_LENGTH);
	}

}
