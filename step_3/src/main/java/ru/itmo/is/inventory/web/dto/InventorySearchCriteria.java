package ru.itmo.is.inventory.web.dto;

import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;

/** Фильтры GET /inventory (PLAYBOOK §8.6). */
public record InventorySearchCriteria(Long spotId, Long typeId, Float itemSize,
                                      InventoryStateApi state, InventoryConditionApi condition,
                                      String search) {
}