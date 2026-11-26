package ru.itmo.is.repair.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.api.RequestStatusApi;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.repair.service.RepairService;
import ru.itmo.is.repair.web.dto.RepairRequestResponse;
import ru.itmo.is.repair.web.dto.RepairUpdateRequest;

/** FR-REP-1…FR-REP-4 (P0). */
@RestController
@Validated
public class RepairController {

    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    @GetMapping("/repair-requests")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<RepairRequestResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "status", required = false) RequestStatusApi status,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @CurrentUser AppPrincipal principal) {
        return repairService.list(status, spotId, pageable(page, size), principal);
    }

    @GetMapping("/repair-requests/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public RepairRequestResponse get(@PathVariable("id") long id,
                                     @CurrentUser AppPrincipal principal) {
        return repairService.get(id, principal);
    }

    @PatchMapping("/repair-requests/{id}")
    @PreAuthorize("hasAnyRole('MANAGER', 'EMPLOYEE')")
    public RepairRequestResponse update(@PathVariable("id") long id,
                                        @RequestBody RepairUpdateRequest request,
                                        @CurrentUser AppPrincipal principal) {
        return repairService.update(id, request, principal);
    }

    @PostMapping("/repair-requests/{id}/complete")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public RepairRequestResponse complete(@PathVariable("id") long id,
                                          @CurrentUser AppPrincipal principal) {
        return repairService.complete(id, principal);
    }

    private static Pageable pageable(int page, int size) {
        Sort sort = Sort.by("createdAt").descending().and(Sort.by("id").descending());
        return PageRequest.of(page, size, sort);
    }
}