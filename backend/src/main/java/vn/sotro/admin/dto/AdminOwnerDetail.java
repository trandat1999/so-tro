package vn.sotro.admin.dto;

import java.util.List;

public record AdminOwnerDetail(AdminOwnerSummary owner, List<AdminPropertySummary> properties) {
}
