package vn.sotro.invoice;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Đổi tên ngân hàng chủ trọ gõ tay (ví dụ "Vietcombank - CN Bắc Ninh", "MB Bank", "Ngân hàng Quân đội") thành mã BIN
 * của VietQR/Napas, dùng làm {@code BANK_ID} trong link ảnh QR.
 *
 * <p>Mã BIN lấy từ danh sách chính thức {@code https://api.vietqr.io/v2/banks} (các ngân hàng hỗ trợ chuyển khoản,
 * kiểm tra ngày 27/11/2026). Không đoán: tên không có trong bảng, hoặc khớp nhiều ngân hàng khác nhau mà không phân
 * định được, thì trả về rỗng để trang hóa đơn chỉ hiện số tài khoản và nội dung chuyển khoản.
 *
 * <p>Cách khớp: bỏ dấu, chữ thường, tách thành các từ; một tên gọi (alias) khớp khi các từ của nó nằm liền nhau
 * trong tên đã gõ. Nhiều ngân hàng cùng khớp thì lấy cái có alias dài nhất (ví dụ "Đông Nam Á" khớp cả "nam a" lẫn
 * "dong nam a", chọn SeABank); vẫn hòa giữa các BIN khác nhau thì bỏ qua.
 */
public final class VietQrBanks {

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
	private static final Pattern NOT_ALNUM = Pattern.compile("[^a-z0-9]+");

	/** BIN → các alias (đã bỏ dấu, chữ thường, cách nhau bằng khoảng trắng). */
	private static final Map<String, List<String>> ALIASES = new LinkedHashMap<>();

	/** Danh sách ngân hàng hiển thị cho chủ trọ chọn (cùng bảng với {@link #ALIASES}). */
	private static final List<Bank> BANKS = new ArrayList<>();

	static {
		bank("970415", "VietinBank",
				"Ngân hàng TMCP Công thương Việt Nam",
				"vietinbank", "vietin bank", "icb");
		bank("970436", "Vietcombank",
				"Ngân hàng TMCP Ngoại Thương Việt Nam",
				"vietcombank", "vietcom bank", "vcb", "ngoai thuong");
		bank("970418", "BIDV",
				"Ngân hàng TMCP Đầu tư và Phát triển Việt Nam",
				"bidv", "dau tu va phat trien", "dau tu phat trien");
		bank("970405", "Agribank",
				"Ngân hàng Nông nghiệp và Phát triển Nông thôn Việt Nam",
				"agribank", "vba", "nong nghiep va phat trien nong thon", "nong nghiep");
		bank("970448", "OCB",
				"Ngân hàng TMCP Phương Đông",
				"ocb", "phuong dong");
		bank("970422", "MBBank",
				"Ngân hàng TMCP Quân đội",
				"mb", "mbbank", "mb bank", "quan doi");
		bank("970407", "Techcombank",
				"Ngân hàng TMCP Kỹ thương Việt Nam",
				"techcombank", "tcb", "ky thuong");
		bank("970416", "ACB",
				"Ngân hàng TMCP Á Châu",
				"acb", "a chau");
		bank("970432", "VPBank",
				"Ngân hàng TMCP Việt Nam Thịnh Vượng",
				"vpbank", "vp bank", "vpb", "viet nam thinh vuong");
		bank("970423", "TPBank",
				"Ngân hàng TMCP Tiên Phong",
				"tpbank", "tp bank", "tpb", "tien phong");
		bank("970403", "Sacombank",
				"Ngân hàng TMCP Sài Gòn Tài Lộc",
				"sacombank", "stb");
		bank("970437", "HDBank",
				"Ngân hàng TMCP Phát triển Thành phố Hồ Chí Minh",
				"hdbank", "hd bank", "hdb");
		bank("970454", "VietCapitalBank",
				"Ngân hàng TMCP Bản Việt",
				"vietcapitalbank", "viet capital bank", "vccb", "ban viet");
		bank("970429", "SCB",
				"Ngân hàng TMCP Sài Gòn",
				"scb");
		bank("970441", "VIB",
				"Ngân hàng TMCP Quốc tế Việt Nam",
				"vib", "quoc te");
		bank("970443", "SHB",
				"Ngân hàng TMCP Sài Gòn - Hà Nội",
				"shb", "sai gon ha noi");
		bank("970431", "Eximbank",
				"Ngân hàng TMCP Xuất Nhập khẩu Việt Nam",
				"eximbank", "eib", "xuat nhap khau");
		bank("970426", "MSB",
				"Ngân hàng TMCP Hàng Hải",
				"msb", "maritime bank", "maritimebank", "hang hai");
		bank("970400", "SaigonBank",
				"Ngân hàng TMCP Sài Gòn Công Thương",
				"saigonbank", "sai gon bank", "sai gon cong thuong");
		bank("970409", "BacABank",
				"Ngân hàng TMCP Bắc Á",
				"bacabank", "bac a bank", "bab", "bac a");
		bank("970412", "PVcomBank",
				"Ngân hàng TMCP Đại Chúng Việt Nam",
				"pvcombank", "pvcom bank", "pvcb", "dai chung viet nam");
		bank("970414", "MBV",
				"Ngân hàng TNHH MTV Việt Nam Hiện Đại",
				"mbv", "viet nam hien dai");
		bank("970419", "NCB",
				"Ngân hàng TMCP Quốc Dân",
				"ncb", "quoc dan");
		bank("970424", "ShinhanBank",
				"Ngân hàng TNHH MTV Shinhan Việt Nam",
				"shinhan", "shinhanbank", "shinhan bank", "shbvn");
		bank("970425", "ABBANK",
				"Ngân hàng TMCP An Bình",
				"abbank", "ab bank", "abb", "an binh");
		bank("970427", "VietABank",
				"Ngân hàng TMCP Việt Á",
				"vietabank", "viet a bank", "vab", "viet a");
		bank("970428", "NamABank",
				"Ngân hàng TMCP Nam Á",
				"namabank", "nam a bank", "nab", "nam a");
		bank("970430", "PGBank",
				"Ngân hàng TMCP Thịnh vượng và Phát triển",
				"pgbank", "pg bank", "pgb", "thinh vuong va phat trien");
		bank("970433", "VietBank",
				"Ngân hàng TMCP Việt Nam Thương Tín",
				"vietbank", "viet bank", "viet nam thuong tin");
		bank("970438", "BaoVietBank",
				"Ngân hàng TMCP Bảo Việt",
				"baovietbank", "bao viet bank", "bvb", "bao viet");
		bank("970440", "SeABank",
				"Ngân hàng TMCP Đông Nam Á",
				"seabank", "sea bank", "seab", "dong nam a");
		bank("970446", "COOPBANK",
				"Ngân hàng Hợp tác xã Việt Nam",
				"coopbank", "co op bank", "hop tac xa");
		bank("970449", "LPBank",
				"Ngân hàng TMCP Lộc Phát Việt Nam",
				"lpbank", "lp bank", "lpb", "loc phat", "lienvietpostbank", "lien viet post bank");
		bank("970452", "KienLongBank",
				"Ngân hàng TMCP Kiên Long",
				"kienlongbank", "kien long bank", "klb", "kien long");
		bank("668888", "KBank",
				"Ngân hàng Đại chúng TNHH Kasikornbank",
				"kbank", "kasikornbank", "kasikorn");
		bank("970434", "IndovinaBank",
				"Ngân hàng TNHH Indovina",
				"indovinabank", "indovina bank", "ivb", "indovina");
		bank("422589", "CIMB",
				"Ngân hàng TNHH MTV CIMB Việt Nam",
				"cimb");
		bank("970457", "Woori",
				"Ngân hàng TNHH MTV Woori Việt Nam",
				"woori");
		bank("970444", "CBBank",
				"Ngân hàng Thương mại trách nhiệm hữu hạn một thành viên Ngoại thương Công nghệ số (Vietcombank Neo Limited)",
				"cbbank", "cb bank", "cbb");
	}

	private VietQrBanks() {
	}

	private static void bank(String bin, String name, String fullName, String... aliases) {
		ALIASES.put(bin, List.of(aliases));
		BANKS.add(new Bank(name, fullName, bin));
	}

	/**
	 * Một ngân hàng hỗ trợ tạo QR. {@code name} là tên chuẩn để lưu vào {@code property.bank_name}: luôn được
	 * {@link #binFor(String)} nhận ra đúng {@code bin} này.
	 */
	public record Bank(String name, String fullName, String bin) {
	}

	/** Mọi ngân hàng đã ánh xạ được sang BIN, sắp theo tên (không phân biệt hoa thường). */
	public static List<Bank> supportedBanks() {
		return BANKS.stream()
				.sorted(Comparator.comparing((Bank b) -> b.name().toLowerCase(Locale.ROOT)).thenComparing(Bank::bin))
				.toList();
	}

	/** Mã BIN của ngân hàng, hoặc rỗng nếu không nhận ra (hoặc mơ hồ). */
	public static Optional<String> binFor(String bankName) {
		if (bankName == null || bankName.isBlank()) {
			return Optional.empty();
		}
		List<String> words = words(bankName);
		String bestBin = null;
		int bestLength = -1;
		boolean tie = false;
		for (Map.Entry<String, List<String>> entry : ALIASES.entrySet()) {
			int length = longestMatch(words, entry.getValue());
			if (length < 0) {
				continue;
			}
			if (length > bestLength) {
				bestBin = entry.getKey();
				bestLength = length;
				tie = false;
			} else if (length == bestLength) {
				tie = true;
			}
		}
		return tie || bestBin == null ? Optional.empty() : Optional.of(bestBin);
	}

	/** Độ dài (số ký tự) của alias dài nhất khớp, hoặc -1 nếu không alias nào khớp. */
	private static int longestMatch(List<String> words, List<String> aliases) {
		int best = -1;
		for (String alias : aliases) {
			List<String> aliasWords = List.of(alias.split(" "));
			if (containsSequence(words, aliasWords)) {
				best = Math.max(best, alias.length());
			}
		}
		return best;
	}

	private static boolean containsSequence(List<String> words, List<String> sequence) {
		for (int start = 0; start + sequence.size() <= words.size(); start++) {
			if (words.subList(start, start + sequence.size()).equals(sequence)) {
				return true;
			}
		}
		return false;
	}

	private static List<String> words(String text) {
		String lower = text.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
		String plain = COMBINING_MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
		List<String> words = new ArrayList<>();
		for (String word : NOT_ALNUM.split(plain)) {
			if (!word.isEmpty()) {
				words.add(word);
			}
		}
		return words;
	}

}
