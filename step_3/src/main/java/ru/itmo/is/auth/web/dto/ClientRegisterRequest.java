package ru.itmo.is.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** FR-AUTH-1 (PLAYBOOK §8.3). Длина пароля в байтах проверяется в сервисе. */
public record ClientRegisterRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank String password) {
}