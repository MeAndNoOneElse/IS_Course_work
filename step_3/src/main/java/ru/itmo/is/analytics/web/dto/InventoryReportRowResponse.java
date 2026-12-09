package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;

/** Inventory report row grouped by type/size (PLAYBOOK §14.8, FR-ANL-3). */
public record InventoryReportRowResponse(Long typeId, String typeName, Float size,
                                         long total, long rented, long available,
                                         long needsRepair, long writtenOff,
                                         BigDecimal utilizationPercent) {
}