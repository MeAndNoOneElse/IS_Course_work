package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;

/** Financial report row (PLAYBOOK §14.8, FR-ANL-2). */
public record FinancialRowResponse(String category, BigDecimal amount) {
}