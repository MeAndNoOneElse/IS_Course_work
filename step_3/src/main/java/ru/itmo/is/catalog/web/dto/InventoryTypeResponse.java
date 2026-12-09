package ru.itmo.is.catalog.web.dto;

/** Тип инвентаря в ответе (PLAYBOOK §8.4, FR-CAT-6). */
public record InventoryTypeResponse(Long id, String name, Integer durabilityDays) {
}