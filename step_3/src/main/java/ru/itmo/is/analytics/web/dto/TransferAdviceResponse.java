package ru.itmo.is.analytics.web.dto;

import java.math.BigDecimal;

/** Transfer advice row (PLAYBOOK §14.9, FR-ANL-7). */
public record TransferAdviceResponse(Long senderSpotId, Long recipientSpotId, Long typeId,
                                     String typeName, Float size, long amount,
                                     BigDecimal estimatedTransferCost,
                                     BigDecimal expectedRevenue,
                                     boolean profitable, String reason) {
}