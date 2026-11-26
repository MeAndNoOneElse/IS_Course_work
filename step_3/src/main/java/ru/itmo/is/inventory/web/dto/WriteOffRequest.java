package ru.itmo.is.inventory.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import ru.itmo.is.common.api.WriteOffReasonApi;

/** Запрос списания (PLAYBOOK §8.3, FR-INV-4). */
public record WriteOffRequest(@NotNull WriteOffReasonApi reason,
                              @Min(0) Integer exploitationDays) {
}