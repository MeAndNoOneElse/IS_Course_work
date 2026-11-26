package ru.itmo.is.availability.web.dto;

import ru.itmo.is.common.api.InventoryConditionApi;

import java.math.BigDecimal;

/** Элемент доступности (PLAYBOOK §8.4, FR-AVL-1). */
public record AvailabilityItemResponse(Long inventoryId, InventoryConditionApi condition,
                                       Float wearPercent, BigDecimal price) {
}