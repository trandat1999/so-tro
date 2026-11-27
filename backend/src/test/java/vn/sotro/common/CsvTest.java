package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvTest {

	@Test
	void plainCellsAreWrittenAsIs() {
		assertThat(Csv.cell("Nguyễn Văn An", ';')).isEqualTo("Nguyễn Văn An");
		assertThat(Csv.cell("", ';')).isEmpty();
		assertThat(Csv.cell(null, ';')).isEmpty();
	}

	@Test
	void cellsWithDelimiterQuoteOrNewlineAreQuoted() {
		assertThat(Csv.cell("a;b", ';')).isEqualTo("\"a;b\"");
		assertThat(Csv.cell("a,b", ';')).isEqualTo("a,b");
		assertThat(Csv.cell("a,b", ',')).isEqualTo("\"a,b\"");
		assertThat(Csv.cell("nói \"xin chào\"", ';')).isEqualTo("\"nói \"\"xin chào\"\"\"");
		assertThat(Csv.cell("dòng 1\ndòng 2", ';')).isEqualTo("\"dòng 1\ndòng 2\"");
		assertThat(Csv.cell("dòng 1\r\ndòng 2", ';')).isEqualTo("\"dòng 1\r\ndòng 2\"");
	}

	@Test
	void formulaPrefixesAreNeutralizedWithLeadingApostrophe() {
		assertThat(Csv.cell("=SUM(A1:A2)", ';')).isEqualTo("'=SUM(A1:A2)");
		assertThat(Csv.cell("+84912345678", ';')).isEqualTo("'+84912345678");
		assertThat(Csv.cell("-1+2", ';')).isEqualTo("'-1+2");
		assertThat(Csv.cell("@cmd", ';')).isEqualTo("'@cmd");
		// Chỉ ký tự đầu mới nguy hiểm.
		assertThat(Csv.cell("a=b", ';')).isEqualTo("a=b");
	}

	@Test
	void neutralizedCellThatAlsoNeedsQuotesIsQuotedAfterPrefix() {
		assertThat(Csv.cell("=HYPERLINK(\"http://x\";\"y\")", ';'))
				.isEqualTo("\"'=HYPERLINK(\"\"http://x\"\";\"\"y\"\")\"");
	}

	@Test
	void rowJoinsWithDelimiterAndEndsWithCrlf() {
		assertThat(Csv.row(Arrays.asList("1", "An;Bình", null, "x"), ';')).isEqualTo("1;\"An;Bình\";;x\r\n");
		assertThat(Csv.row(List.of("a", "b"), ',')).isEqualTo("a,b\r\n");
	}

}
