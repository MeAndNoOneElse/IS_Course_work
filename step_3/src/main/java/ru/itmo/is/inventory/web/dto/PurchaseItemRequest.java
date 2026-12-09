package ru.itmo.is.inventory.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Элемент закупки (PLAYBOOK §8.3, FR-INV-3). */
public record PurchaseItemRequest(
        @NotNull Long typeId,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) Float size,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Float bookingPercent,
        @NotNull @DecimalMin("0.0") Float purchasePrice,
        @NotBlank @Size(max = 255) String source,
        Long spotId,
        @DecimalMin("0.0") Float rentalPrice,
        /** fixes round-3 #13: сколько единиц закупить (по умолчанию 1). */
        @DecimalMin(value = "1", message = "должно быть не меньше 1") @Max(100) Integer quantity) {
}