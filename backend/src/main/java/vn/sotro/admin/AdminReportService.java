package vn.sotro.admin;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.admin.dto.AdminMonthTotal;
import vn.sotro.admin.dto.AdminOwnerDetail;
import vn.sotro.admin.dto.AdminOwnerSummary;
import vn.sotro.admin.dto.AdminPropertySummary;
import vn.sotro.admin.dto.AdminRoomCounts;
import vn.sotro.admin.dto.AdminSummaryResponse;
import vn.sotro.common.BusinessException;
import vn.sotro.common.PageResponse;
import vn.sotro.common.Period;
import vn.sotro.common.Texts;

@Service
@Transactional(readOnly = true)
public class AdminReportService {

	private static final int MAX_PAGE_SIZE = 50;

	private final JdbcTemplate jdbc;
	private final Clock clock;

	public AdminReportService(JdbcTemplate jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	public AdminSummaryResponse summary() {
		YearMonth current = Period.current(clock);
		String period = current.toString();
		Instant monthStart = current.atDay(1).atStartOfDay(Period.BUSINESS_ZONE).toInstant();
		Money monthMoney = moneyForPeriod(period);

		Map<String, Long> rooms = new HashMap<>();
		jdbc.query("select status, count(*) as total from room group by status", rs -> {
			rooms.put(rs.getString("status"), rs.getLong("total"));
		});

		return new AdminSummaryResponse(
				count("select count(*) from owner"),
				count("select count(*) from owner where created_at >= ?",
						monthStart.atOffset(ZoneOffset.UTC)),
				count("select count(*) from owner where disabled_at is not null"),
				count("select count(*) from property"),
				new AdminRoomCounts(rooms.getOrDefault("EMPTY", 0L), rooms.getOrDefault("OCCUPIED", 0L),
						rooms.getOrDefault("MAINTENANCE", 0L)),
				count("select count(*) from contract where status = 'ACTIVE' and deleted_at is null"),
				count("select count(*) from tenant"),
				period,
				monthMoney.billed(),
				monthMoney.paid(),
				monthMoney.outstanding(),
				months(current));
	}

	public PageResponse<AdminOwnerSummary> owners(String query, int page, int size) {
		int safePage = Math.max(page, 0);
		int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
		String term = Texts.blankToNull(query);
		String nameLike = term == null ? null : likePattern(term);
		String digits = term == null ? "" : term.replaceAll("\\D", "");
		String phonePattern = digits.isEmpty() ? null : phoneLike(digits);
		boolean byName = nameLike != null;
		boolean byPhone = phonePattern != null;

		long total = countOwners(byName, byPhone, nameLike, phonePattern);
		String sql = ownerSelect(byName, byPhone) + " order by o.created_at desc, o.id desc limit ? offset ?";
		String period = Period.current(clock).toString();
		List<Object> args = new ArrayList<>();
		args.add(period);
		args.add(period);
		if (byName) {
			args.add(nameLike);
		}
		if (byPhone) {
			args.add(phonePattern);
		}
		args.add(safeSize);
		args.add(safePage * safeSize);
		List<AdminOwnerSummary> content = jdbc.query(sql, (rs, row) -> mapOwner(rs), args.toArray());

		int totalPages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
		return new PageResponse<>(content, safePage, safeSize, total, totalPages);
	}

	public AdminOwnerDetail owner(long ownerId) {
		String period = Period.current(clock).toString();
		List<AdminOwnerSummary> owners = jdbc.query(ownerSelect(false, false) + " where o.id = ?",
				(rs, row) -> mapOwner(rs), period, period, ownerId);
		if (owners.isEmpty()) {
			throw BusinessException.notFound("OWNER_NOT_FOUND", "Không tìm thấy chủ trọ");
		}
		List<AdminPropertySummary> properties = jdbc.query("""
				select p.id, p.name, p.address, p.bank_name, p.bank_account,
				       (select count(*) from room r where r.property_id = p.id) as room_count,
				       (select count(*) from room r where r.property_id = p.id and r.status = 'OCCUPIED') as occupied_count
				from property p
				where p.owner_id = ?
				order by lower(p.name), p.id
				""", (rs, row) -> new AdminPropertySummary(
				rs.getLong("id"),
				rs.getString("name"),
				rs.getString("address"),
				rs.getString("bank_name"),
				maskAccount(rs.getString("bank_account")),
				rs.getLong("room_count"),
				rs.getLong("occupied_count")), ownerId);
		return new AdminOwnerDetail(owners.getFirst(), properties);
	}

	private List<AdminMonthTotal> months(YearMonth current) {
		YearMonth start = current.minusMonths(5);
		Map<String, Money> byPeriod = new HashMap<>();
		jdbc.query("""
				select period,
				       coalesce(sum(total_amount), 0) as billed,
				       coalesce(sum(paid_amount), 0) as paid
				from invoice
				where deleted_at is null and period >= ?
				group by period
				""", rs -> {
			Money money = money(rs.getBigDecimal("billed"), rs.getBigDecimal("paid"));
			byPeriod.put(rs.getString("period"), money);
		}, start.toString());

		List<AdminMonthTotal> months = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			YearMonth month = start.plusMonths(i);
			Money money = byPeriod.getOrDefault(month.toString(), money(BigDecimal.ZERO, BigDecimal.ZERO));
			months.add(new AdminMonthTotal(month.toString(), money.billed(), money.paid(), money.outstanding()));
		}
		return months;
	}

	private Money moneyForPeriod(String period) {
		return jdbc.queryForObject("""
				select coalesce(sum(total_amount), 0) as billed,
				       coalesce(sum(paid_amount), 0) as paid
				from invoice
				where deleted_at is null and period = ?
				""", (rs, row) -> money(rs.getBigDecimal("billed"), rs.getBigDecimal("paid")), period);
	}

	private long countOwners(boolean byName, boolean byPhone, String nameLike, String phoneLike) {
		if (!byName && !byPhone) {
			return count("select count(*) from owner");
		}
		if (byName && byPhone) {
			return count("""
					select count(*) from owner o
					where lower(o.name) like ? escape '\\' or o.phone like ? escape '\\'
					""", nameLike, phoneLike);
		}
		if (byName) {
			return count("select count(*) from owner o where lower(o.name) like ? escape '\\'", nameLike);
		}
		return count("select count(*) from owner o where o.phone like ? escape '\\'", phoneLike);
	}

	private String ownerSelect(boolean byName, boolean byPhone) {
		String where = "";
		if (byName && byPhone) {
			where = " where lower(o.name) like ? escape '\\' or o.phone like ? escape '\\' ";
		} else if (byName) {
			where = " where lower(o.name) like ? escape '\\' ";
		} else if (byPhone) {
			where = " where o.phone like ? escape '\\' ";
		}
		return """
				select o.id, o.name, o.phone, o.created_at, o.disabled_at,
				       o.privacy_accepted_at, o.privacy_policy_version,
				       (select max(rt.created_at) from refresh_token rt where rt.owner_id = o.id) as last_session_at,
				       (select count(*) from property p where p.owner_id = o.id) as property_count,
				       (select count(*) from room r where r.owner_id = o.id) as room_count,
				       (select count(*) from room r where r.owner_id = o.id and r.status = 'OCCUPIED') as occupied_count,
				       (select count(*) from contract c
				         where c.owner_id = o.id and c.status = 'ACTIVE' and c.deleted_at is null) as active_contracts,
				       (select count(*) from tenant t where t.owner_id = o.id) as tenant_count,
				       (select coalesce(sum(i.total_amount), 0) from invoice i
				         where i.owner_id = o.id and i.deleted_at is null and i.period = ?) as billed,
				       (select coalesce(sum(i.paid_amount), 0) from invoice i
				         where i.owner_id = o.id and i.deleted_at is null and i.period = ?) as paid
				from owner o
				""" + where;
	}

	private AdminOwnerSummary mapOwner(ResultSet rs) throws SQLException {
		BigDecimal billed = rs.getBigDecimal("billed");
		BigDecimal paid = rs.getBigDecimal("paid");
		Money money = money(billed, paid);
		return new AdminOwnerSummary(
				rs.getLong("id"),
				rs.getString("name"),
				rs.getString("phone"),
				instant(rs.getObject("created_at")),
				instant(rs.getObject("disabled_at")),
				instant(rs.getObject("privacy_accepted_at")),
				rs.getString("privacy_policy_version"),
				instant(rs.getObject("last_session_at")),
				rs.getLong("property_count"),
				rs.getLong("room_count"),
				rs.getLong("occupied_count"),
				rs.getLong("active_contracts"),
				rs.getLong("tenant_count"),
				money.billed(),
				money.paid(),
				money.outstanding());
	}

	/** Câu select có hai dấu ? cho kỳ (billed và paid) trước các điều kiện lọc. */
	private long count(String sql, Object... args) {
		Long total = jdbc.queryForObject(sql, Long.class, args);
		return total == null ? 0 : total;
	}

	private static Money money(BigDecimal billed, BigDecimal paid) {
		BigDecimal billedSafe = billed == null ? BigDecimal.ZERO : billed;
		BigDecimal paidSafe = paid == null ? BigDecimal.ZERO : paid;
		BigDecimal outstanding = billedSafe.subtract(paidSafe);
		if (outstanding.signum() < 0) {
			outstanding = BigDecimal.ZERO;
		}
		return new Money(billedSafe, paidSafe, outstanding);
	}

	private static String likePattern(String raw) {
		return "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
	}

	private static String phoneLike(String digits) {
		return "%" + escapeLike(digits) + "%";
	}

	private static String escapeLike(String raw) {
		return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	static String maskAccount(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String compact = raw.replaceAll("\\s", "");
		if (compact.length() <= 4) {
			return compact;
		}
		return "****" + compact.substring(compact.length() - 4);
	}

	private static Instant instant(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof Instant instant) {
			return instant;
		}
		if (value instanceof OffsetDateTime offsetDateTime) {
			return offsetDateTime.toInstant();
		}
		if (value instanceof java.sql.Timestamp timestamp) {
			return timestamp.toInstant();
		}
		throw new IllegalStateException("Không đọc được mốc thời gian kiểu " + value.getClass().getName());
	}

	private record Money(BigDecimal billed, BigDecimal paid, BigDecimal outstanding) {
	}

}
