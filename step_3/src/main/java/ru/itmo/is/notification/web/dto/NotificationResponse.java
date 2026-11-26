package ru.itmo.is.notification.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/** Уведомление сотрудника (PLAYBOOK §8.4, M-03). */
public record NotificationResponse(Long id, String message, LocalDateTime createdAt,
                                   @JsonProperty("isRead") boolean isRead,
                                   LocalDateTime readAt) {
}