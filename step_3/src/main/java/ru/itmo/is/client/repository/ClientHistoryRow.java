package ru.itmo.is.client.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Native projection for client history (PLAYBOOK §19.3). */
public interface ClientHistoryRow {

    Long getRentsCount();

    Long getCompletedRents();

    Long getOverdueRents();

    Long getDamagesCount();

    BigDecimal getTotalSpent();

    LocalDateTime getLastRentAt();
}