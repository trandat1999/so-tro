package vn.sotro.meter;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.meter.dto.MeterBulkRequest;
import vn.sotro.meter.dto.MeterBulkResponse;
import vn.sotro.meter.dto.MeterSheetResponse;

@RestController
@RequestMapping("/api/v1/meter-readings")
public class MeterReadingController {

	private final MeterReadingService meterReadingService;

	public MeterReadingController(MeterReadingService meterReadingService) {
		this.meterReadingService = meterReadingService;
	}

	@GetMapping
	MeterSheetResponse sheet(@CurrentOwnerId Long ownerId, @RequestParam Long propertyId,
			@RequestParam String period) {
		return meterReadingService.sheet(ownerId, propertyId, period);
	}

	/** 200 khi đã lưu; 409 khi còn cảnh báo tiêu thụ bất thường và chưa xác nhận (body có danh sách warnings). */
	@PutMapping("/bulk")
	ResponseEntity<MeterBulkResponse> saveBulk(@CurrentOwnerId Long ownerId,
			@Valid @RequestBody MeterBulkRequest request) {
		MeterReadingService.BulkOutcome outcome = meterReadingService.saveBulk(ownerId, request);
		return ResponseEntity.status(outcome.saved() ? HttpStatus.OK : HttpStatus.CONFLICT).body(outcome.body());
	}

}
