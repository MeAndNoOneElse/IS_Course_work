package ru.itmo.is.availability.web.dto;

/** Строка остатков (PLAYBOOK §8.4, FR-AVL-2). */
public record StockSummaryItemResponse(Long spotId, String spotAddress, Long typeId,
                                        String typeName, Float size, long availableCount) {
}