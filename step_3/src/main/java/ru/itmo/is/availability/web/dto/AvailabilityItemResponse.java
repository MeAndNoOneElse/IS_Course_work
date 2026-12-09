package ru.itmo.is.availability.web.dto;

import ru.itmo.is.common.api.InventoryConditionApi;

import java.math.BigDecimal;

/**
 * Элемент доступности (PLAYBOOK §8.4, FR-AVL-1).
 *
 * Stage-4 fixes #13: ответ обогащён именем типа и размером предмета —
 * поиск показывает конкретный инвентарь клиенту.
 */
public record AvailabilityItemResponse(Long inventoryId, InventoryConditionApi condition,
                                       Float wearPercent, BigDecimal price,
                                       String typeName, Float size) {
}
