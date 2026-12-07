package ru.itmo.is.rent.web.dto;

import ru.itmo.is.common.api.RentStateApi;

import java.time.LocalDateTime;

/** Ответ по аренде (PLAYBOOK §8.4). */
public record RentResponse(Long id, Long clientId, String clientName, Long inventoryId,
                           String typeName, Float size, Long employeeId, String employeeName,
                           Long spotId, String spotAddress, int durationHours,
                           RentStateApi state, LocalDateTime startAt, LocalDateTime dueAt,
                           Float price) {
}