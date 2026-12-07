package ru.itmo.is.booking.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.booking.service.BookingService;
import ru.itmo.is.booking.web.dto.BookingCreateRequest;
import ru.itmo.is.booking.web.dto.BookingCancelRequest;
import ru.itmo.is.booking.web.dto.BookingResponse;
import ru.itmo.is.common.api.BookingStatusApi;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;

import java.time.LocalDate;

/** FR-BKG-1…FR-BKG-5 (P0). */
@RestController
@Validated
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/bookings")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingCreateRequest request,
                                                  @CurrentUser AppPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.create(request, principal));
    }

    @GetMapping("/bookings/my")
    @PreAuthorize("hasRole('CLIENT')")
    public PageResponse<BookingResponse> my(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "status", required = false) BookingStatusApi status,
            @CurrentUser AppPrincipal principal) {
        return bookingService.my(status, pageable(page, size), principal);
    }

    @GetMapping("/bookings")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<BookingResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "dateFrom", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name = "dateTo", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(name = "clientId", required = false) Long clientId,
            @RequestParam(name = "status", required = false) BookingStatusApi status,
            @CurrentUser AppPrincipal principal) {
        return bookingService.listForEmployee(spotId, dateFrom, dateTo, clientId, status,
                pageable(page, size), principal);
    }

    @GetMapping("/bookings/{id}")
    @PreAuthorize("hasAnyRole('CLIENT', 'EMPLOYEE')")
    public BookingResponse get(@PathVariable("id") long id,
                               @CurrentUser AppPrincipal principal) {
        return bookingService.get(id, principal);
    }

    @DeleteMapping("/bookings/{id}")
    @PreAuthorize("hasAnyRole('CLIENT', 'EMPLOYEE')")
    public ResponseEntity<Void> cancel(@PathVariable("id") long id,
                                       @CurrentUser AppPrincipal principal) {
        bookingService.cancel(id, principal);
        return ResponseEntity.noContent().build();
    }

    /**
     * fixes round-3 #4: отмена сотрудником с необязательным сообщением клиенту;
     * клиент получает уведомление.
     */
    @PostMapping("/bookings/{id}/cancel")
    @PreAuthorize("hasAnyRole('CLIENT', 'EMPLOYEE')")
    public ResponseEntity<Void> cancelWithMessage(
            @PathVariable("id") long id,
            @RequestBody(required = false) @Valid BookingCancelRequest request,
            @CurrentUser AppPrincipal principal) {
        bookingService.cancel(id, request == null ? null : request.message(), principal);
        return ResponseEntity.noContent().build();
    }

    private static Pageable pageable(int page, int size) {
        Sort sort = Sort.by("bookingStart").ascending().and(Sort.by("id").ascending());
        return PageRequest.of(page, size, sort);
    }
}