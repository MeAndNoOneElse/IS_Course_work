package ru.itmo.is.auth.web.dto;

import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;

/** Пользователь в TokenResponse и GET /auth/me (PLAYBOOK §8.4). */
public record UserResponse(Long id, UserType type, String name, String email, UserRole role,
                           EmployeePositionApi position, Long spotId, String spotAddress) {
}