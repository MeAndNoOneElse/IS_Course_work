package ru.itmo.is.transfer.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** FR-TRF-3 (PLAYBOOK §8.3). */
public record TransferCreateRequest(@NotNull Long senderSpotId,
                                    @NotNull Long recipientSpotId,
                                    @NotNull @DecimalMin("0.0") Float price,
                                    List<Long> inventoryIds) {
}