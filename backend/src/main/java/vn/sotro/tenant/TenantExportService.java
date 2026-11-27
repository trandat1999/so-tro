package vn.sotro.tenant;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.sotro.common.BusinessException;
import vn.sotro.common.Csv;
import vn.sotro.contract.ActiveResident;
import vn.sotro.contract.ContractService;

/**
 * Xuất danh sách khách đang ở để chủ trọ tự khai báo tạm trú (không tích hợp cổng chính thức).
 * Số CCCD và số điện thoại là dữ liệu của chính chủ trọ nên xuất đầy đủ, nhưng tuyệt đối không ghi vào log.
 */
@Service
@Transactional(readOnly = true)
public class TenantExportService {

	static final List<String> HEADERS = List.of("STT", "Họ và tên", "Số điện thoại", "Số CCCD", "Quê quán",
			"Năm sinh", "Phòng", "Ngày bắt đầu ở");

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final ContractService contracts;

	public TenantExportService(ContractService contracts) {
		this.contracts = contracts;
	}

	/** Dấu phân cách chỉ được là {@code ;} (Excel tiếng Việt mặc định) hoặc {@code ,}. */
	public static char requireDelimiter(String raw) {
		if (raw == null) {
			return ';';
		}
		if (raw.equals(";") || raw.equals(",")) {
			return raw.charAt(0);
		}
		throw BusinessException.badRequest("INVALID_DELIMITER", "Dấu phân cách chỉ được là ; hoặc ,");
	}

	/** Nội dung CSV (UTF-8, bắt đầu bằng BOM) của khách đang có hợp đồng hiệu lực trong cơ sở. */
	public byte[] exportActiveTenants(Long ownerId, Long propertyId, char delimiter) {
		List<ActiveResident> residents = contracts.findActiveResidents(ownerId, propertyId);
		StringBuilder csv = new StringBuilder(Csv.UTF8_BOM).append(Csv.row(HEADERS, delimiter));
		int index = 1;
		for (ActiveResident resident : residents) {
			Tenant tenant = resident.tenant();
			List<String> cells = new ArrayList<>();
			cells.add(String.valueOf(index++));
			cells.add(tenant.getFullName());
			cells.add(tenant.getPhone());
			cells.add(tenant.getIdNumber());
			cells.add(tenant.getHometown());
			cells.add(tenant.getBirthYear() == null ? null : String.valueOf(tenant.getBirthYear()));
			cells.add(resident.roomCode());
			cells.add(DATE.format(resident.startDate()));
			csv.append(Csv.row(cells, delimiter));
		}
		return csv.toString().getBytes(StandardCharsets.UTF_8);
	}

}
