package ru.itmo.is.inventory.repository;

/** Текущее размещение предмета и тариф точки (PLAYBOOK §5.7). */
public record PlacementRow(long inventoryId, long spotId, String spotAddress, Float price) {
}