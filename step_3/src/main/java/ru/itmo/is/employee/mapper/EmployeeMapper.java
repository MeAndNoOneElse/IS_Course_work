package ru.itmo.is.employee.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.web.dto.EmployeeResponse;

/** Маппер сотрудника (PLAYBOOK §8.4). */
@Component
public class EmployeeMapper {

    public EmployeeResponse toResponse(Employee employee, String spotAddress) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getName(),
                employee.getEmail(),
                EnumBridge.toApi(employee.getPosition(), EmployeePositionApi.class),
                employee.getRentalSpotId(),
                spotAddress);
    }
}