package ru.itmo.is.auth.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.auth.web.dto.UserResponse;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.domain.Employee;

/** Маппер пользователя в UserResponse (PLAYBOOK §8.4, A-4). */
@Component
public class UserMapper {

    public UserResponse toClientResponse(Client client) {
        return new UserResponse(
                client.getId(),
                UserType.CLIENT,
                client.getName(),
                client.getEmail(),
                UserRole.CLIENT,
                null,
                null,
                null);
    }

    public UserResponse toEmployeeResponse(Employee employee, String spotAddress) {
        EmployeePositionApi position = EnumBridge.toApi(employee.getPosition(), EmployeePositionApi.class);
        return new UserResponse(
                employee.getId(),
                UserType.EMPLOYEE,
                employee.getName(),
                employee.getEmail(),
                roleOf(employee.getPosition()),
                position,
                employee.getRentalSpotId(),
                spotAddress);
    }

    public static UserRole roleOf(EmployeePositionDb position) {
        return position == EmployeePositionDb.manager ? UserRole.MANAGER : UserRole.EMPLOYEE;
    }
}