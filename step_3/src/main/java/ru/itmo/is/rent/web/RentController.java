package ru.itmo.is.rent.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.api.RentStateApi;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.rent.service.RentService;
import ru.itmo.is.rent.web.dto.RentCreateRequest;
import ru.itmo.is.rent.web.dto.RentResponse;
import ru.itmo.is.rent.web.dto.ReturnRequest;
import ru.itmo.is.rent.web.dto.ReturnResponse;

/** FR-RNT-1…FR-RNT-5 (P0). */
@RestController
@Validated
public class RentController {

    private final RentService rentService;

    public RentController(RentService rentService) {
        this.rentService = rentService;
    }

    @PostMapping("/rents")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<RentResponse> issue(@Valid @RequestBody RentCreateRequest request,
                                              @CurrentUser AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rentService.issue(request, principal));
    }

    @GetMapping("/rents")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<RentResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "state", required = false) RentStateApi state,
            @RequestParam(name = "clientId", required = false) Long clientId,
            @RequestParam(name = "clientLike", required = false) String clientLike,
            @CurrentUser AppPrincipal principal) {
        return rentService.list(spotId, state, clientId, clientLike, pageable(page, size), principal);
    }

    @GetMapping("/rents/my")
    @PreAuthorize("hasRole('CLIENT')")
    public PageResponse<RentResponse> my(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "state", required = false) RentStateApi state,
            @CurrentUser AppPrincipal principal) {
        return rentService.my(state, pageable(page, size), principal);
    }

    @GetMapping("/rents/{id}")
    @PreAuthorize("hasAnyRole('CLIENT', 'EMPLOYEE')")
    public RentResponse get(@PathVariable("id") long id,
                            @CurrentUser AppPrincipal principal) {
        return rentService.get(id, principal);
    }

    @PostMapping("/rents/{id}/return")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ReturnResponse returnInventory(@PathVariable("id") long id,
                                          @Valid @RequestBody ReturnRequest request,
                                          @CurrentUser AppPrincipal principal) {
        return rentService.returnInventory(id, request, principal);
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(page, size);
    }
}