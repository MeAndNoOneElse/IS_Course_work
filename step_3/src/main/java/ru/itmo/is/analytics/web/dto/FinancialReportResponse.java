package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Financial report (PLAYBOOK §14.8, FR-ANL-2). */
public record FinancialReportResponse(LocalDate from, LocalDate to, Long spotId,
                                      List<FinancialRowResponse> rows,
                                      BigDecimal income, BigDecimal expenses, BigDecimal profit) {
}