package ru.itmo.is.employee.web.dto;

import ru.itmo.is.common.api.EmployeePositionApi;

/** Ответ POST /employees (PLAYBOOK §8.4). */
public record EmployeeResponse(Long id, String name, String email,
                               EmployeePositionApi position, Long spotId, String spotAddress) {
}