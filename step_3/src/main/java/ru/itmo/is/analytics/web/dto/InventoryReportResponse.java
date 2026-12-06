package ru.itmo.is.analytics.web.dto;

import java.time.LocalDate;
import java.util.List;

/** Inventory report (PLAYBOOK §14.8, FR-ANL-3). */
public record InventoryReportResponse(LocalDate from, LocalDate to, Long spotId,
                                      List<InventoryReportRowResponse> rows) {
}