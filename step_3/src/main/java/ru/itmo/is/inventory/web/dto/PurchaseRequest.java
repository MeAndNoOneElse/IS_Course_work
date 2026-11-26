package ru.itmo.is.inventory.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** Запрос закупки (PLAYBOOK §8.3, FR-INV-3). */
public record PurchaseRequest(@NotEmpty @Valid List<PurchaseItemRequest> items) {
}