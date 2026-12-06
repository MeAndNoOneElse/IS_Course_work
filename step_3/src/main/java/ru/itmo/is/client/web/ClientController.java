package ru.itmo.is.client.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.client.service.ClientService;
import ru.itmo.is.client.web.dto.ClientHistoryResponse;
import ru.itmo.is.client.web.dto.ClientResponse;
import ru.itmo.is.common.web.PageResponse;

/** FR-CLI-1/2/3 (PLAYBOOK §19.3). */
@RestController
@Validated
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping("/clients")
    @PreAuthorize("hasRole('MANAGER')")
    public PageResponse<ClientResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "search", required = false) String search) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        return clientService.list(search, pageable);
    }

    @GetMapping("/clients/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ClientResponse get(@PathVariable("id") long id) {
        return clientService.get(id);
    }

    @GetMapping("/clients/{id}/history")
    @PreAuthorize("hasRole('MANAGER')")
    public ClientHistoryResponse history(@PathVariable("id") long id) {
        return clientService.history(id);
    }
}