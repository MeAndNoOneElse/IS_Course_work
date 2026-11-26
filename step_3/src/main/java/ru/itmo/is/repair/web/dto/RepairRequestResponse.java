package ru.itmo.is.repair.web.dto;

import ru.itmo.is.common.api.RequestStatusApi;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Ответ по заявке на ремонт (PLAYBOOK §8.4; shared contract M1, C-02). */
public record RepairRequestResponse(Long id, Long inventoryId, String typeName, Float size,
                                    Long spotId, Long repairCenterId, String repairCenterAddress,
                                    BigDecimal price, RequestStatusApi status, String description,
                                    LocalDateTime createdAt, LocalDateTime completedAt) {
}