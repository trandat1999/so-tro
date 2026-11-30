package vn.sotro.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VietQrBanksTest {

	/** Mã BIN đã đối chiếu với https://api.vietqr.io/v2/banks. */
	@ParameterizedTest
	@CsvSource({
			"Vietcombank, 970436",
			"VCB, 970436",
			"  vietcombank - CN Bắc Ninh , 970436",
			"Ngân hàng TMCP Ngoại Thương Việt Nam, 970436",
			"Techcombank, 970407",
			"TCB, 970407",
			"MB, 970422",
			"MB Bank, 970422",
			"MBBank, 970422",
			"Ngân hàng Quân đội, 970422",
			"BIDV, 970418",
			"Ngân hàng Đầu tư và Phát triển Việt Nam, 970418",
			"Agribank, 970405",
			"Ngân hàng Nông nghiệp và Phát triển Nông thôn, 970405",
			"VietinBank, 970415",
			"Vietin Bank, 970415",
			"ACB, 970416",
			"Ngân hàng Á Châu, 970416",
			"VPBank, 970432",
			"Ngân hàng Việt Nam Thịnh Vượng, 970432",
			"TPBank, 970423",
			"Tiên Phong, 970423",
			"Sacombank, 970403",
			"HDBank, 970437",
			"SHB, 970443",
			"Ngân hàng Sài Gòn - Hà Nội, 970443",
			"SCB, 970429",
			"VIB, 970441",
			"OCB, 970448",
			"MSB, 970426",
			"Eximbank, 970431",
			"LPBank, 970449",
			"LienVietPostBank, 970449",
			"SeABank, 970440",
			"Đông Nam Á, 970440",
			"Nam A Bank, 970428",
			"Bac A Bank, 970409",
			"Kienlongbank, 970452",
			"VietBank, 970433",
			"Việt Á, 970427",
			"ABBank, 970425",
			"NCB, 970419",
			"PVcomBank, 970412",
			"Saigonbank, 970400"
	})
	void recognizesCommonVietnameseBanks(String name, String expectedBin) {
		assertThat(VietQrBanks.binFor(name)).contains(expectedBin);
	}

	@Test
	void unknownBlankOrAmbiguousNamesGiveNoBin() {
		assertThat(VietQrBanks.binFor(null)).isEmpty();
		assertThat(VietQrBanks.binFor("")).isEmpty();
		assertThat(VietQrBanks.binFor("   ")).isEmpty();
		assertThat(VietQrBanks.binFor("Ngân hàng ABC")).isEmpty();
		assertThat(VietQrBanks.binFor("Ngân hàng Sài Gòn")).isEmpty();
		// Hai ngân hàng khác nhau cùng xuất hiện: không đoán.
		assertThat(VietQrBanks.binFor("Vietcombank hoặc Techcombank")).isEmpty();
	}

	@Test
	void everySupportedBankNameResolvesToItsOwnBin() {
		var banks = VietQrBanks.supportedBanks();
		assertThat(banks).isNotEmpty();
		for (VietQrBanks.Bank bank : banks) {
			assertThat(bank.fullName()).as(bank.name()).isNotBlank();
			assertThat(VietQrBanks.binFor(bank.name())).as(bank.name()).contains(bank.bin());
		}
		assertThat(banks.stream().map(VietQrBanks.Bank::bin).distinct().count()).isEqualTo(banks.size());
		assertThat(banks.stream().map(VietQrBanks.Bank::name).distinct().count()).isEqualTo(banks.size());
	}

	@Test
	void supportedBanksAreSortedByNameIgnoringCase() {
		var names = VietQrBanks.supportedBanks().stream().map(VietQrBanks.Bank::name).toList();
		assertThat(names).isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
	}

	@Test
	void wordBoundariesPreventAccidentalMatches() {
		// "mb" chỉ khớp khi là một từ riêng, không khớp bên trong từ khác.
		assertThat(VietQrBanks.binFor("Tombstone Bank")).isEmpty();
		assertThat(VietQrBanks.binFor("Ngân hàng Ambank")).isEmpty();
	}

}
