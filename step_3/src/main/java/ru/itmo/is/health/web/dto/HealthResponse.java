package ru.itmo.is.health.web.dto;

import java.time.LocalDateTime;

/** Ответ {@code GET /health} (FR-SYS-1, PLAYBOOK §8.4). */
public record HealthResponse(String status, String version, LocalDateTime timestamp) {
}