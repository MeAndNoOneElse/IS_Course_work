package ru.itmo.is.transfer.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.api.TransferStatusApi;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.transfer.service.TransferService;
import ru.itmo.is.transfer.web.dto.TransferCreateRequest;
import ru.itmo.is.transfer.web.dto.TransferItemsRequest;
import ru.itmo.is.transfer.web.dto.TransferResponse;

/** FR-TRF-1…FR-TRF-6 (P0). */
@RestController
@Validated
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<TransferResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "status", required = false) TransferStatusApi status,
            @RequestParam(name = "senderSpotId", required = false) Long senderSpotId,
            @RequestParam(name = "recipientSpotId", required = false) Long recipientSpotId,
            @CurrentUser AppPrincipal principal) {
        return transferService.list(status, senderSpotId, recipientSpotId,
                pageable(page, size), principal);
    }

    @GetMapping("/transfers/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TransferResponse get(@PathVariable("id") long id,
                                @CurrentUser AppPrincipal principal) {
        return transferService.get(id, principal);
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<TransferResponse> create(@Valid @RequestBody TransferCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transferService.create(request));
    }

    @PostMapping("/transfers/{id}/inventory")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TransferResponse addItems(@PathVariable("id") long id,
                                     @Valid @RequestBody TransferItemsRequest request,
                                     @CurrentUser AppPrincipal principal) {
        return transferService.addItems(id, request, principal);
    }

    @PostMapping("/transfers/{id}/ship")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TransferResponse ship(@PathVariable("id") long id,
                                 @CurrentUser AppPrincipal principal) {
        return transferService.ship(id, principal);
    }

    @PostMapping("/transfers/{id}/deliver")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TransferResponse deliver(@PathVariable("id") long id,
                                    @CurrentUser AppPrincipal principal) {
        return transferService.deliver(id, principal);
    }

    @DeleteMapping("/transfers/{id}/inventory/{inventoryId}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public TransferResponse removeItem(@PathVariable("id") long id,
                                       @PathVariable("inventoryId") long inventoryId,
                                       @CurrentUser AppPrincipal principal) {
        return transferService.removeItem(id, inventoryId, principal);
    }

    @PostMapping("/transfers/{id}/cancel")
    @PreAuthorize("hasRole('MANAGER')")
    public TransferResponse cancel(@PathVariable("id") long id) {
        return transferService.cancel(id);
    }
    private static Pageable pageable(int page, int size) {
        return PageRequest.of(page, size, Sort.by("id").descending());
    }
}