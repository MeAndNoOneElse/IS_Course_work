package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Dashboard (PLAYBOOK §8.4, D-ANL). */
public record DashboardResponse(LocalDate from, LocalDate to, Long spotId,
                                 BigDecimal revenue, BigDecimal expenses, BigDecimal profit,
                                 long rentsCount, long bookingsCount, long returnsCount,
                                 long damagesCount, long writeOffsCount, long purchasesCount,
                                 long repairsCount, long transfersCount,
                                 BigDecimal utilizationPercent) {
}