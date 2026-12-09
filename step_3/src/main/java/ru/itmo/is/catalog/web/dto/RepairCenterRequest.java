package ru.itmo.is.catalog.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Repair center create/update body (PLAYBOOK §19.5, FR-CAT-11/12). */
public record RepairCenterRequest(
        @NotBlank(message = "Адрес обязателен")
        @Size(max = 255, message = "Адрес не должен превышать 255 символов")
        String address) {
}