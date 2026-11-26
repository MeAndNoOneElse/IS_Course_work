package ru.itmo.is.common.security;

import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;

import java.security.Principal;

/** Аутентифицированный пользователь (PLAYBOOK §6.3). */
public record AppPrincipal(Long id, UserType type, String email, UserRole role,
                           EmployeePositionApi position, Long spotId) implements Principal {

    @Override
    public String getName() {
        return type + ":" + id;
    }
}