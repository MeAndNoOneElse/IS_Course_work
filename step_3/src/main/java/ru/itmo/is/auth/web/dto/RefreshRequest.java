package ru.itmo.is.auth.web.dto;

import jakarta.validation.constraints.NotBlank;

/** FR-AUTH-3/FR-AUTH-4 (PLAYBOOK §8.3). */
public record RefreshRequest(@NotBlank String refreshToken) {
}