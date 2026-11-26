package ru.itmo.is.booking.web.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** FR-BKG-1 (PLAYBOOK §8.3). */
public record BookingCreateRequest(@NotNull Long inventoryId,
                                    @NotNull LocalDateTime start,
                                    @NotNull LocalDateTime end) {
}