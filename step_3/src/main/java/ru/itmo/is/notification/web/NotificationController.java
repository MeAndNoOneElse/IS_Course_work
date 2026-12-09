package ru.itmo.is.notification.web;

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
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.notification.service.NotificationService;
import ru.itmo.is.notification.web.dto.NotificationCreateRequest;
import ru.itmo.is.notification.web.dto.NotificationResponse;
import ru.itmo.is.notification.web.dto.UnreadCountResponse;

/** FR-NTF-1 ... FR-NTF-5 (P0 + P1, PLAYBOOK §9/M7 and §14.7/M11). */
@RestController
@Validated
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PageResponse<NotificationResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "unreadOnly", defaultValue = "false") boolean unreadOnly,
            @CurrentUser AppPrincipal principal) {
        return notificationService.list(unreadOnly, pageable(page, size), principal);
    }

    @GetMapping("/notifications/unread-count")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public UnreadCountResponse unreadCount(@CurrentUser AppPrincipal principal) {
        return notificationService.unreadCount(principal);
    }

    @PostMapping("/notifications/read-all")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<Void> readAll(@CurrentUser AppPrincipal principal) {
        notificationService.markAllRead(principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notifications")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<NotificationResponse> create(
            @Valid @RequestBody NotificationCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(notificationService.create(request));
    }

    @PostMapping("/notifications/{id}/read")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<Void> markRead(@PathVariable("id") long id,
                                        @CurrentUser AppPrincipal principal) {
        notificationService.markRead(id, principal);
        return ResponseEntity.noContent().build();
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(page, size);
    }
}