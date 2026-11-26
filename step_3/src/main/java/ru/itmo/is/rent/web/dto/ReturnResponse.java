package ru.itmo.is.rent.web.dto;

import ru.itmo.is.common.api.InventoryStateApi;
import ru.itmo.is.common.api.RentStateApi;

/** Ответ POST /rents/{id}/return (PLAYBOOK §8.4). */
public record ReturnResponse(Long id, RentStateApi state, InventoryStateApi inventoryState,
                             Long repairRequestId) {
}