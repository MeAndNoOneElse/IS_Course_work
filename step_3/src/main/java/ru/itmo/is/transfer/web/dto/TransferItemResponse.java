package ru.itmo.is.transfer.web.dto;

/** Элемент посылки (PLAYBOOK §8.4). */
public record TransferItemResponse(Long inventoryId, String typeName, Float size) {
}