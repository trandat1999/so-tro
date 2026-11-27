package vn.sotro.invoice;

import java.text.Normalizer;
import java.util.ArrayList;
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

	static {
		bank("970415", "vietinbank", "vietin bank", "icb");
		bank("970436", "vietcombank", "vietcom bank", "vcb", "ngoai thuong");
		bank("970418", "bidv", "dau tu va phat trien", "dau tu phat trien");
		bank("970405", "agribank", "vba", "nong nghiep va phat trien nong thon", "nong nghiep");
		bank("970448", "ocb", "phuong dong");
		bank("970422", "mb", "mbbank", "mb bank", "quan doi");
		bank("970407", "techcombank", "tcb", "ky thuong");
		bank("970416", "acb", "a chau");
		bank("970432", "vpbank", "vp bank", "vpb", "viet nam thinh vuong");
		bank("970423", "tpbank", "tp bank", "tpb", "tien phong");
		bank("970403", "sacombank", "stb");
		bank("970437", "hdbank", "hd bank", "hdb");
		bank("970454", "vietcapitalbank", "viet capital bank", "vccb", "ban viet");
		bank("970429", "scb");
		bank("970441", "vib", "quoc te");
		bank("970443", "shb", "sai gon ha noi");
		bank("970431", "eximbank", "eib", "xuat nhap khau");
		bank("970426", "msb", "maritime bank", "maritimebank", "hang hai");
		bank("970400", "saigonbank", "sai gon bank", "sai gon cong thuong");
		bank("970409", "bacabank", "bac a bank", "bab", "bac a");
		bank("970412", "pvcombank", "pvcom bank", "pvcb", "dai chung viet nam");
		bank("970414", "mbv", "viet nam hien dai");
		bank("970419", "ncb", "quoc dan");
		bank("970424", "shinhan", "shinhanbank", "shinhan bank", "shbvn");
		bank("970425", "abbank", "ab bank", "abb", "an binh");
		bank("970427", "vietabank", "viet a bank", "vab", "viet a");
		bank("970428", "namabank", "nam a bank", "nab", "nam a");
		bank("970430", "pgbank", "pg bank", "pgb", "thinh vuong va phat trien");
		bank("970433", "vietbank", "viet bank", "viet nam thuong tin");
		bank("970438", "baovietbank", "bao viet bank", "bvb", "bao viet");
		bank("970440", "seabank", "sea bank", "seab", "dong nam a");
		bank("970446", "coopbank", "co op bank", "hop tac xa");
		bank("970449", "lpbank", "lp bank", "lpb", "loc phat", "lienvietpostbank", "lien viet post bank");
		bank("970452", "kienlongbank", "kien long bank", "klb", "kien long");
		bank("668888", "kbank", "kasikornbank", "kasikorn");
		bank("970434", "indovinabank", "indovina bank", "ivb", "indovina");
		bank("422589", "cimb");
		bank("970457", "woori");
		bank("970444", "cbbank", "cb bank", "cbb");
	}

	private VietQrBanks() {
	}

	private static void bank(String bin, String... aliases) {
		ALIASES.put(bin, List.of(aliases));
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
