package vn.sotro.common;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.sotro.support.IntegrationTest;

/**
 * Lớp bảo vệ cuối cùng ở database: dù code có lỗi, bảng con không thể gắn với cơ sở của chủ trọ khác
 * (khóa ngoại kép property_id + owner_id).
 */
class TenantIntegrityTest extends IntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void roomCannotBelongToPropertyOfAnotherOwner() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		long propertyOfA = createProperty(a, "Dãy A");

		assertThatThrownBy(() -> jdbc.update(
				"insert into room (owner_id, property_id, code, floor, base_price) values (?, ?, 'P1', 1, 1000000)",
				b.id(), propertyOfA))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void serviceCannotBelongToPropertyOfAnotherOwner() throws Exception {
		TestOwner a = registerOwner("Chủ A");
		TestOwner b = registerOwner("Chủ B");
		long propertyOfA = createProperty(a, "Dãy A");

		assertThatThrownBy(() -> jdbc.update(
				"insert into service (owner_id, property_id, name, type, unit, unit_price) "
						+ "values (?, ?, 'Rác', 'FIXED', 'phòng', 20000)",
				b.id(), propertyOfA))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

}
