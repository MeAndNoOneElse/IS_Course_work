package ru.itmo.is.notification.web.dto;

/** Счётчик непрочитанных (PLAYBOOK §8.4). */
public record UnreadCountResponse(long count) {
}