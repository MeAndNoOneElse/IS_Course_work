package ru.itmo.is.booking.web.dto;

import ru.itmo.is.common.api.BookingStatusApi;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Ответ по брони (PLAYBOOK §8.4). */
public record BookingResponse(Long id, Long clientId, String clientName, Long inventoryId,
                              String typeName, Float size, Long spotId, String spotAddress,
                              LocalDateTime start, LocalDateTime end, BigDecimal price,
                              BookingStatusApi status) {
}