package ru.itmo.is.inventory.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** Body for PUT /inventory/{id}/pricing (PLAYBOOK §14.5, FR-INV-7). */
public record PricingRequest(
        @NotNull(message = "Точка проката обязательна")
        Long spotId,
        @NotNull(message = "Цена обязательна")
        @DecimalMin(value = "0.0", message = "Цена не может быть отрицательной")
        Float price) {
}