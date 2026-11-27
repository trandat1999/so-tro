package vn.sotro.contract;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.sotro.auth.CurrentOwnerId;
import vn.sotro.common.PageParams;
import vn.sotro.common.PageResponse;
import vn.sotro.contract.dto.ContractCreateRequest;
import vn.sotro.contract.dto.ContractResponse;
import vn.sotro.contract.dto.ContractUpdateRequest;
import vn.sotro.contract.dto.EndContractRequest;
import vn.sotro.contract.dto.EndContractResponse;
import vn.sotro.contract.dto.SettlementResponse;

@RestController
@RequestMapping("/api/v1/contracts")
public class ContractController {

	private final ContractService contractService;

	public ContractController(ContractService contractService) {
		this.contractService = contractService;
	}

	@GetMapping
	PageResponse<ContractResponse> list(@CurrentOwnerId Long ownerId,
			@RequestParam(required = false) Long roomId,
			@RequestParam(required = false) ContractStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return contractService.list(ownerId, roomId, status, PageParams.of(page, size));
	}

	@GetMapping("/{contractId}")
	ContractResponse get(@CurrentOwnerId Long ownerId, @PathVariable Long contractId) {
		return contractService.get(ownerId, contractId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ContractResponse create(@CurrentOwnerId Long ownerId, @Valid @RequestBody ContractCreateRequest request) {
		return contractService.create(ownerId, request);
	}

	@PutMapping("/{contractId}")
	ContractResponse update(@CurrentOwnerId Long ownerId, @PathVariable Long contractId,
			@Valid @RequestBody ContractUpdateRequest request) {
		return contractService.update(ownerId, contractId, request);
	}

	@GetMapping("/{contractId}/settlement")
	SettlementResponse previewSettlement(@CurrentOwnerId Long ownerId, @PathVariable Long contractId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
			@RequestParam(defaultValue = "0") BigDecimal otherCharges) {
		return contractService.previewSettlement(ownerId, contractId, endDate, otherCharges);
	}

	@PostMapping("/{contractId}/end")
	EndContractResponse end(@CurrentOwnerId Long ownerId, @PathVariable Long contractId,
			@Valid @RequestBody EndContractRequest request) {
		return contractService.end(ownerId, contractId, request);
	}

	@DeleteMapping("/{contractId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentOwnerId Long ownerId, @PathVariable Long contractId) {
		contractService.delete(ownerId, contractId);
	}

}
