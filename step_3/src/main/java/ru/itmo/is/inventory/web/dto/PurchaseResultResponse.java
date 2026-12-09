package ru.itmo.is.inventory.web.dto;

/** Результат закупки одной позиции (PLAYBOOK §8.4). */
public record PurchaseResultResponse(Long inventoryId, Long purchaseId) {
}