package ru.itmo.is.employee.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.db.EmployeePositionDb;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.mapper.EmployeeMapper;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.employee.repository.EmployeeSpecifications;
import ru.itmo.is.employee.web.dto.EmployeeCreateRequest;
import ru.itmo.is.employee.web.dto.EmployeeResponse;
import ru.itmo.is.employee.web.dto.EmployeeUpdateRequest;
import ru.itmo.is.employee.web.dto.ResetPasswordRequest;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** FR-EMP-1 ... FR-EMP-6 (PLAYBOOK §8/M2 and §14.3/M9). */
@Service
public class EmployeeService {

    private static final int PASSWORD_MIN_BYTES = 8;
    private static final int PASSWORD_MAX_BYTES = 72;
    private static final int NAME_MAX_LENGTH = 150;
    private static final int EMAIL_MAX_LENGTH = 150;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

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
            throw emailTaken();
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

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> list(EmployeePositionApi position, Long spotId,
                                               String search, Pageable pageable) {
        EmployeePositionDb dbPosition = EnumBridge.toDb(position, EmployeePositionDb.class);
        Specification<Employee> specification = (root, query, criteriaBuilder) ->
                criteriaBuilder.conjunction();
        specification = specification
                .and(EmployeeSpecifications.positionIs(dbPosition))
                .and(EmployeeSpecifications.spotIs(spotId))
                .and(EmployeeSpecifications.searchMatches(search));

        Page<Employee> page = employeeRepository.findAll(specification, pageable);

        Set<Long> spotIds = page.getContent().stream()
                .map(Employee::getRentalSpotId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> addresses = spotIds.isEmpty()
                ? Map.of()
                : rentalSpotRepository.findAllByIdIn(spotIds).stream()
                        .collect(Collectors.toMap(RentalSpot::getId, RentalSpot::getAddress));

        return PageResponse.of(page.map(employee ->
                employeeMapper.toResponse(employee,
                        addresses.get(employee.getRentalSpotId()))));
    }

    @Transactional(readOnly = true)
    public EmployeeResponse get(long id) {
        Employee employee = find(id);
        return employeeMapper.toResponse(employee, spotAddress(employee.getRentalSpotId()));
    }

    @Transactional
    public EmployeeResponse update(long id, EmployeeUpdateRequest request) {
        if (request == null || request.isEmpty()) {
            throw validationError("body", "Тело запроса должно содержать хотя бы одно поле");
        }

        Employee employee = find(id);

        if (request.isNamePresent()) {
            String name = request.getName();
            if (name == null || name.isBlank()) {
                throw validationError("name", "Имя обязательно");
            }
            if (name.length() > NAME_MAX_LENGTH) {
                throw validationError("name", "Длина имени не должна превышать "
                        + NAME_MAX_LENGTH + " символов");
            }
            employee.setName(name);
        }

        if (request.isEmailPresent()) {
            String email = request.getEmail();
            if (email == null || email.isBlank()
                    || email.length() > EMAIL_MAX_LENGTH
                    || !EMAIL_PATTERN.matcher(email).matches()) {
                throw validationError("email", "Email должен быть корректным адресом длиной не более "
                        + EMAIL_MAX_LENGTH + " символов");
            }
            if (employeeRepository.existsByEmailIgnoreCaseAndIdNot(email, id)
                    || clientRepository.existsByEmailIgnoreCase(email)) {
                throw emailTaken();
            }
            employee.setEmail(email);
        }

        if (request.isPositionPresent()) {
            if (request.getPosition() == null) {
                throw validationError("position", "Должность обязательна");
            }
            employee.setPosition(EnumBridge.toDb(request.getPosition(), EmployeePositionDb.class));
        }

        Long rentalSpotId = employee.getRentalSpotId();
        if (request.isSpotIdPresent()) {
            Long requestedSpotId = request.getSpotId();
            if (requestedSpotId == null) {
                rentalSpotId = null;
            } else {
                RentalSpot spot = rentalSpotRepository.findById(requestedSpotId)
                        .orElseThrow(() -> validationError("spotId", "Точка проката не найдена"));
                rentalSpotId = spot.getId();
            }
        }
        employee.setRentalSpotId(rentalSpotId);

        Employee saved = employeeRepository.saveAndFlush(employee);
        return employeeMapper.toResponse(saved, spotAddress(rentalSpotId));
    }

    @Transactional
    public void delete(long id) {
        Employee employee = find(id);
        employeeRepository.delete(employee);
        employeeRepository.flush();
    }

    @Transactional
    public void resetPassword(long id, ResetPasswordRequest request) {
        Employee employee = find(id);
        validateNewPassword(request.newPassword());
        employee.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        employee.setRefreshTokenHash(null);
        employee.setRefreshTokenExpiresAt(null);
        employeeRepository.saveAndFlush(employee);
    }

    private Employee find(long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "Сотрудник с id " + id + " не найден"));
    }

    private String spotAddress(Long spotId) {
        if (spotId == null) {
            return null;
        }
        return rentalSpotRepository.findById(spotId)
                .map(RentalSpot::getAddress)
                .orElse(null);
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

    private static void validateNewPassword(String password) {
        if (password == null) {
            throw newPasswordValidationError();
        }
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < PASSWORD_MIN_BYTES || bytes > PASSWORD_MAX_BYTES) {
            throw newPasswordValidationError();
        }
    }

    private static ApiException passwordValidationError() {
        return validationError("password",
                "Пароль должен содержать от 8 до 72 байт UTF-8");
    }

    private static ApiException newPasswordValidationError() {
        return validationError("newPassword",
                "Пароль должен содержать от 8 до 72 байт UTF-8");
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_TAKEN, "Email уже используется");
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}