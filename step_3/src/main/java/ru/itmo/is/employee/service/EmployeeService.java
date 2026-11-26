package ru.itmo.is.employee.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.mapper.EmployeeMapper;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.employee.web.dto.EmployeeCreateRequest;
import ru.itmo.is.employee.web.dto.EmployeeResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** FR-EMP-1 (PLAYBOOK §9/M2). */
@Service
public class EmployeeService {

    private static final int PASSWORD_MIN_BYTES = 8;
    private static final int PASSWORD_MAX_BYTES = 72;

    private final EmployeeRepository employeeRepository;
    private final ClientRepository clientRepository;
    private final RentalSpotRepository rentalSpotRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeMapper employeeMapper;

    public EmployeeService(EmployeeRepository employeeRepository,
                           ClientRepository clientRepository,
                           RentalSpotRepository rentalSpotRepository,
                           PasswordEncoder passwordEncoder,
                           EmployeeMapper employeeMapper) {
        this.employeeRepository = employeeRepository;
        this.clientRepository = clientRepository;
        this.rentalSpotRepository = rentalSpotRepository;
        this.passwordEncoder = passwordEncoder;
        this.employeeMapper = employeeMapper;
    }

    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest request) {
        validatePassword(request.password());
        if (request.position() == null) {
            throw validationError("position", "Должность обязательна");
        }
        if (request.spotId() == null) {
            throw validationError("spotId", "Точка проката обязательна");
        }

        if (employeeRepository.existsByEmailIgnoreCase(request.email())
                || clientRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ApiException(ErrorCode.EMAIL_TAKEN, "Email уже используется");
        }

        RentalSpot spot = rentalSpotRepository.findById(request.spotId())
                .orElseThrow(() -> validationError("spotId", "Точка проката не найдена"));

        Employee employee = new Employee();
        employee.setName(request.name());
        employee.setEmail(request.email());
        employee.setPosition(EnumBridge.toDb(request.position(), EmployeePositionDb.class));
        employee.setRentalSpotId(spot.getId());
        employee.setPasswordHash(passwordEncoder.encode(request.password()));

        Employee saved = employeeRepository.saveAndFlush(employee);
        return employeeMapper.toResponse(saved, spot.getAddress());
    }

    private static void validatePassword(String password) {
        if (password == null) {
            throw passwordValidationError();
        }
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < PASSWORD_MIN_BYTES || bytes > PASSWORD_MAX_BYTES) {
            throw passwordValidationError();
        }
    }

    private static ApiException passwordValidationError() {
        return validationError("password", "Пароль должен содержать от 8 до 72 байт UTF-8");
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}