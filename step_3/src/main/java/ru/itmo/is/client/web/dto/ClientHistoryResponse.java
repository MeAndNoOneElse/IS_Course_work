package ru.itmo.is.client.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Client history (PLAYBOOK §19.3, FR-CLI-3). */
public record ClientHistoryResponse(Long clientId,
                                    int rentsCount, int completedRents, int overdueRents,
                                    int damagesCount, BigDecimal totalSpent,
                                    LocalDateTime lastRentAt, int reliabilityScore) {
}