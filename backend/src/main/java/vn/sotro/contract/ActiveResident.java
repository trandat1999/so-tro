package vn.sotro.contract;

import java.time.LocalDate;
import vn.sotro.tenant.Tenant;

/** Khách đang ở theo một hợp đồng đang hiệu lực: khách, mã phòng và ngày bắt đầu ở. */
public record ActiveResident(Tenant tenant, String roomCode, LocalDate startDate) {
}
