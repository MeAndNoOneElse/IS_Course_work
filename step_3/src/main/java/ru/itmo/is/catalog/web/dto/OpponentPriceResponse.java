package ru.itmo.is.catalog.web.dto;

import java.math.BigDecimal;

/** Opponent price response (PLAYBOOK §19.4, D-P2-06). */
public record OpponentPriceResponse(Long id, Long inventoryTypeId, Float size, BigDecimal amount) {
}