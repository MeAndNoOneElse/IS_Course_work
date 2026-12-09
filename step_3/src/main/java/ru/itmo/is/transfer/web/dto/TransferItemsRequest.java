package ru.itmo.is.transfer.web.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** FR-TRF-4 (PLAYBOOK §8.3). */
public record TransferItemsRequest(@NotEmpty List<@NotNull Long> inventoryIds) {
}