package vn.sotro.dashboard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.dashboard.dto.DashboardSummaryResponse;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

	private final DashboardService dashboardService;

	public DashboardController(DashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping("/summary")
	DashboardSummaryResponse summary(@CurrentOwnerId Long ownerId, @RequestParam Long propertyId,
			@RequestParam(required = false) String period) {
		return dashboardService.summary(ownerId, propertyId, period);
	}

}
