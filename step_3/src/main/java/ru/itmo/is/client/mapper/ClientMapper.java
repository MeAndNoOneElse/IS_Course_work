package ru.itmo.is.client.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.client.web.dto.ClientResponse;
import ru.itmo.is.employee.domain.Client;

/** Client mapper (PLAYBOOK §19.3). */
@Component
public class ClientMapper {

    public ClientResponse toResponse(Client client) {
        return new ClientResponse(client.getId(), client.getName(), client.getEmail());
    }
}