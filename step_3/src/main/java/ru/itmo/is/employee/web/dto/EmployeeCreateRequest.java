package ru.itmo.is.employee.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.itmo.is.common.api.EmployeePositionApi;

/** FR-EMP-1 (PLAYBOOK §8.3). Длина пароля в байтах проверяется в сервисе. */
public record EmployeeCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank String password,
        @NotNull EmployeePositionApi position,
        @NotNull Long spotId) {
}