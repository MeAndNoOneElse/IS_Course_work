package ru.itmo.is.inventory.web.dto;

import ru.itmo.is.common.api.RepairActionApi;

import java.math.BigDecimal;
import java.util.List;

/** Repair recommendation for GET /inventory/{id}/repair-recommendation (PLAYBOOK §14.5). */
public record RepairRecommendationResponse(Long inventoryId,
                                           RepairActionApi recommendedAction,
                                           BigDecimal repairCost,
                                           BigDecimal newItemPrice,
                                           Integer remainingDurabilityDays,
                                           List<String> reasons) {
}