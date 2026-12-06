package ru.itmo.is.catalog.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Opponent price create body (PLAYBOOK §19.4, D-P2-06). */
public record OpponentPriceRequest(
        @NotNull(message = "Тип инвентаря обязателен")
        Long inventoryTypeId,
        @NotNull(message = "Размер обязателен")
        @DecimalMin(value = "0.0", inclusive = false, message = "Размер должен быть больше 0")
        Float size,
        @NotNull(message = "Цена обязательна")
        @DecimalMin(value = "0.0", message = "Цена не может быть отрицательной")
        BigDecimal amount) {
}