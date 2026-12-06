package ru.itmo.is.client.web.dto;

/** Client card (PLAYBOOK §19.3, FR-CLI-1/2). */
public record ClientResponse(Long id, String name, String email) {
}