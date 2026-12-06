package ru.itmo.is.inventory.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** History entry for GET /inventory/{id}/history (PLAYBOOK §14.5). */
public record HistoryEntryResponse(String type, LocalDateTime date, String description,
                                   BigDecimal amount, Long referenceId) {
}