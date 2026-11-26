package ru.itmo.is.auth.web.dto;

/** Пара токенов (PLAYBOOK §8.4). tokenType всегда "Bearer". */
public record TokenResponse(String accessToken, String refreshToken, String tokenType,
                            int expiresIn, UserResponse user) {
}