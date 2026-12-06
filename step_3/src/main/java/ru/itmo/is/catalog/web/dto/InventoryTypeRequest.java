package ru.itmo.is.catalog.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for POST/PATCH /inventory-types (PLAYBOOK §14.4, FR-CAT-7/8).
 *
 * <p>{@code durabilityDays} is optional; {@code null} maps to a null durability,
 * and {@code 0..36500} maps to a {@link java.time.Duration} of that many days.
 */
public record InventoryTypeRequest(
        @NotBlank(message = "Название обязательно")
        @Size(max = 50, message = "Длина названия не должна превышать 50 символов")
        String name,
        @Min(value = 0, message = "Срок службы не может быть отрицательным")
        @Max(value = 36500, message = "Срок службы не должен превышать 36500 дней")
        Integer durabilityDays) {
}