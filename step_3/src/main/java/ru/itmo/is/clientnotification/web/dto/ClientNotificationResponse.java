package ru.itmo.is.clientnotification.web.dto;

import java.time.LocalDateTime;

/** Уведомление клиенту (fixes round-3 #4). */
public record ClientNotificationResponse(Long id, String message, boolean isRead,
                                         LocalDateTime createdAt, LocalDateTime readAt) {
}
