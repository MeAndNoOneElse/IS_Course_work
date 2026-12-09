package ru.itmo.is.inventory.web.dto;

import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;

import java.math.BigDecimal;

/** Карточка/строка инвентаря (PLAYBOOK §8.4, FR-INV-1/2). */
public record InventoryItemResponse(Long id, Long typeId, String typeName, Float size,
                                    InventoryStateApi state, InventoryConditionApi condition,
                                    Float wearPercent, Long spotId, String spotAddress,
                                    BigDecimal price) {
}