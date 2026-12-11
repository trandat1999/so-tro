package vn.sotro.tenant;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.auth.PhoneNumber;
import vn.sotro.common.BusinessException;
import vn.sotro.common.PageResponse;
import vn.sotro.common.Texts;
import vn.sotro.tenant.dto.TenantRequest;
import vn.sotro.tenant.dto.TenantResponse;

@Service
@Transactional(readOnly = true)
public class TenantService {

	private final TenantRepository tenants;
	private final List<TenantDeletionGuard> deletionGuards;
	private final Clock clock;

	public TenantService(TenantRepository tenants, List<TenantDeletionGuard> deletionGuards, Clock clock) {
		this.tenants = tenants;
		this.deletionGuards = deletionGuards;
		this.clock = clock;
	}

	public PageResponse<TenantResponse> list(Long ownerId, String query, Pageable pageable) {
		String pattern = "%" + Optional.ofNullable(Texts.blankToNull(query)).orElse("").toLowerCase(Locale.ROOT) + "%";
		return PageResponse.of(tenants.search(ownerId, pattern, pageable), TenantResponse::from);
	}

	public TenantResponse get(Long ownerId, Long tenantId) {
		return TenantResponse.from(requireOwned(ownerId, tenantId));
	}

	@Transactional
	public TenantResponse create(Long ownerId, TenantRequest request) {
		String idNumber = normalizeIdNumber(request.idNumber()).orElse(null);
		Instant basisAt = basisForStoredNumber(idNumber, request.idNumberBasisConfirmed());
		Tenant tenant = new Tenant(ownerId, request.fullName().trim(), normalizePhone(request.phone()).orElse(null),
				idNumber, Texts.blankToNull(request.hometown()), request.birthYear(),
				Texts.blankToNull(request.note()));
		tenant.setIdNumberBasisConfirmedAt(basisAt);
		return TenantResponse.from(tenants.save(tenant));
	}

	@Transactional
	public TenantResponse update(Long ownerId, Long tenantId, TenantRequest request) {
		Tenant tenant = requireOwned(ownerId, tenantId);
		String idNumber = resolveIdNumber(request.idNumber(), tenant.getIdNumber());
		Instant basisAt = basisAfterUpdate(request, idNumber, tenant.getIdNumberBasisConfirmedAt());
		tenant.update(request.fullName().trim(), normalizePhone(request.phone()).orElse(null), idNumber,
				Texts.blankToNull(request.hometown()), request.birthYear(), Texts.blankToNull(request.note()));
		tenant.setIdNumberBasisConfirmedAt(basisAt);
		return TenantResponse.from(tenant);
	}

	@Transactional
	public void delete(Long ownerId, Long tenantId) {
		Tenant tenant = requireOwned(ownerId, tenantId);
		deletionGuards.forEach(guard -> guard.assertDeletable(ownerId, tenantId));
		tenants.delete(tenant);
	}

	/** Lấy khách thuộc chủ trọ, hoặc ném 404. Dùng cho feature hợp đồng. */
	public Tenant requireOwned(Long ownerId, Long tenantId) {
		return tenants.findByIdAndOwnerId(tenantId, ownerId)
				.orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Không tìm thấy khách thuê"));
	}

	/** Lấy nhiều khách cùng lúc, trả về theo id. Id không thuộc chủ trọ sẽ không xuất hiện trong kết quả. */
	public Map<Long, Tenant> findOwnedByIds(Long ownerId, Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return tenants.findByOwnerIdAndIdIn(ownerId, ids).stream()
				.collect(Collectors.toMap(Tenant::getId, Function.identity()));
	}

	/** Số mới cần xác nhận căn cứ và đóng dấu thời điểm. Không có số thì không giữ mốc xác nhận. */
	private Instant basisForStoredNumber(String idNumber, Boolean confirmed) {
		if (idNumber == null) {
			return null;
		}
		if (!Boolean.TRUE.equals(confirmed)) {
			throw BusinessException.badRequest("ID_NUMBER_BASIS_REQUIRED",
					"Cần xác nhận đã có sự đồng ý của khách thuê hoặc căn cứ pháp luật trước khi lưu số CCCD");
		}
		return clock.instant();
	}

	/** null: giữ số cũ và mốc cũ. Chuỗi rỗng: xóa số và xóa mốc. Số mới: xin xác nhận lại. */
	private Instant basisAfterUpdate(TenantRequest request, String resolvedIdNumber, Instant previousBasis) {
		if (request.idNumber() == null) {
			return previousBasis;
		}
		return basisForStoredNumber(resolvedIdNumber, request.idNumberBasisConfirmed());
	}

	private Optional<String> normalizePhone(String raw) {
		String trimmed = Texts.blankToNull(raw);
		if (trimmed == null) {
			return Optional.empty();
		}
		return Optional.of(PhoneNumber.normalize(trimmed).orElseThrow(() -> new BusinessException(
				HttpStatus.BAD_REQUEST, "INVALID_PHONE", "Số điện thoại không đúng định dạng, ví dụ 0912345678")));
	}

	private Optional<String> normalizeIdNumber(String raw) {
		String trimmed = Texts.blankToNull(raw);
		if (trimmed == null) {
			return Optional.empty();
		}
		return Optional.of(IdNumber.normalize(trimmed).orElseThrow(() -> BusinessException.badRequest(
				"INVALID_ID_NUMBER", "Số CCCD/CMND phải gồm 9 hoặc 12 chữ số")));
	}

	/** null: giữ nguyên; chuỗi rỗng: xóa; khác rỗng: số mới đã kiểm tra định dạng. */
	private String resolveIdNumber(String raw, String current) {
		if (raw == null) {
			return current;
		}
		return normalizeIdNumber(raw).orElse(null);
	}

}
