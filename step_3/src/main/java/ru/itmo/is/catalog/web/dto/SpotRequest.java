package ru.itmo.is.catalog.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for POST/PATCH /spots (PLAYBOOK §14.4, FR-CAT-3/4). */
public record SpotRequest(
        @NotBlank(message = "Адрес обязателен")
        @Size(max = 255, message = "Длина адреса не должна превышать 255 символов")
        String address) {
}