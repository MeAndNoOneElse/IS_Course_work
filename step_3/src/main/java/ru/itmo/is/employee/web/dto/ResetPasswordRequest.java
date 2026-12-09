package ru.itmo.is.employee.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body for POST /employees/{id}/reset-password (PLAYBOOK §14.3). */
public record ResetPasswordRequest(
        @NotBlank(message = "Пароль обязателен") String newPassword) {
}