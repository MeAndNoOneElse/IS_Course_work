package ru.itmo.is.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** FR-AUTH-2 (PLAYBOOK §8.3). */
public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password) {
}