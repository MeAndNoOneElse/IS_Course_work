package ru.itmo.is.inventory.web.dto;

import java.util.List;

/** Ответ POST /inventory/purchases (PLAYBOOK §8.4). */
public record PurchaseResponse(List<PurchaseResultResponse> items) {
}