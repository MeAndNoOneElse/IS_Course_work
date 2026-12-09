package ru.itmo.is.notification.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Body for POST /notifications (PLAYBOOK §14.7, FR-NTF-5). */
public record NotificationCreateRequest(
        @NotEmpty(message = "Список получателей обязателен")
        List<@NotNull(message = "Получатель обязателен") Long> employeeIds,
        @NotBlank(message = "Сообщение обязательно") String message) {
}