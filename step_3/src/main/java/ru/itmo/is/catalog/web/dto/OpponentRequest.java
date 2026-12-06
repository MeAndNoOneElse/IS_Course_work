package ru.itmo.is.catalog.web.dto;

import jakarta.validation.constraints.Size;

/** Opponent create/update body (PLAYBOOK §19.4, D-P2-10). */
public record OpponentRequest(
        @Size(max = 150, message = "Название организации не должно превышать 150 символов")
        String orgName,
        @Size(max = 255, message = "Адрес не должен превышать 255 символов")
        String address) {
}