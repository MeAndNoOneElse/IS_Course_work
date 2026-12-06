package ru.itmo.is.inventory.web.dto;

import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;

/** Attention item for GET /inventory/attention (PLAYBOOK §14.5, OI-P1-4). */
public record AttentionItemResponse(Long inventoryId, String typeName, Float size,
                                    Long spotId, String spotAddress,
                                    InventoryStateApi state, InventoryConditionApi condition,
                                    Float wearPercent, String reason) {
}