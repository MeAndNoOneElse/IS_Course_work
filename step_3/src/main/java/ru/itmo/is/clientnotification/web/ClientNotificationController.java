package ru.itmo.is.clientnotification.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.clientnotification.service.ClientNotificationService;
import ru.itmo.is.clientnotification.web.dto.ClientNotificationResponse;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;
import ru.itmo.is.common.web.PageResponse;

/** Уведомления клиенту (fixes round-3 #4) — только CLIENT. */
@RestController
public class ClientNotificationController {

    private final ClientNotificationService service;

    public ClientNotificationController(ClientNotificationService service) {
        this.service = service;
    }

    @GetMapping("/client-notifications")
    @PreAuthorize("hasRole('CLIENT')")
    public PageResponse<ClientNotificationResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "unreadOnly", required = false) Boolean unreadOnly,
            @CurrentUser AppPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.of(service.list(principal.id(), unreadOnly, pageable));
    }

    @PostMapping("/client-notifications/{id}/read")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<Void> markRead(@PathVariable("id") long id,
                                         @CurrentUser AppPrincipal principal) {
        service.markRead(id, principal.id());
        return ResponseEntity.noContent().build();
    }
}
