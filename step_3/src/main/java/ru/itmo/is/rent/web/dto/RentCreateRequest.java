package ru.itmo.is.rent.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** FR-RNT-1 (PLAYBOOK §8.3). */
public record RentCreateRequest(@NotNull Long clientId,
                                @NotNull Long inventoryId,
                                @NotNull Long spotId,
                                @Min(1) int durationHours) {
}