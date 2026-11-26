package ru.itmo.is.inventory.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Запрос фиксации повреждения (PLAYBOOK §8.3, FR-INV-5). */
public record DamageRequest(@NotBlank String description, Long repairCenterId) {
}