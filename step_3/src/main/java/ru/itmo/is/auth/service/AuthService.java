package ru.itmo.is.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.auth.mapper.UserMapper;
import ru.itmo.is.auth.web.dto.ClientRegisterRequest;
import ru.itmo.is.auth.web.dto.LoginRequest;
import ru.itmo.is.auth.web.dto.RefreshRequest;
import ru.itmo.is.auth.web.dto.TokenResponse;
import ru.itmo.is.auth.web.dto.UserResponse;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.JwtService;
import ru.itmo.is.common.security.RefreshTokenService;
import ru.itmo.is.common.security.UserDirectory;
import ru.itmo.is.employee.domain.Client;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.ClientRepository;
import ru.itmo.is.employee.repository.EmployeeRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** FR-AUTH-1…FR-AUTH-5 (PLAYBOOK §9/M2, REQ §4.1). */
@Service
public class AuthService {

    private static final String BEARER = "Bearer";
    private static final int PASSWORD_MIN_BYTES = 8;
    private static final int PASSWORD_MAX_BYTES = 72;

    private final ClientRepository clientRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final DbClock dbClock;
    private final UserDirectory userDirectory;
    private final UserMapper userMapper;

    public AuthService(ClientRepository clientRepository,
                       EmployeeRepository employeeRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       RefreshTokenService refreshTokenService,
                       DbClock dbClock,
                       UserDirectory userDirectory,
                       UserMapper userMapper) {
        this.clientRepository = clientRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.dbClock = dbClock;
        this.userDirectory = userDirectory;
        this.userMapper = userMapper;
    }

    /** FR-AUTH-1. */
    @Transactional
    public TokenResponse registerClient(ClientRegisterRequest request) {
        validatePassword(request.password());

        if (clientRepository.existsByEmailIgnoreCase(request.email())
                || employeeRepository.existsByEmailIgnoreCase(request.email())) {
            throw emailTaken();
        }

        Client client = new Client();
        client.setName(request.name());
        client.setEmail(request.email());
        client.setPassword(passwordEncoder.encode(request.password()));

        RefreshTokenService.Generated generated = refreshTokenService.generate();
        client.setRefreshTokenHash(generated.sha256Hex());
        client.setRefreshTokenExpiresAt(generated.expiresAt());

        Client saved = clientRepository.saveAndFlush(client);
        return tokenResponse(clientPrincipal(saved), generated, userMapper.toClientResponse(saved));
    }

    /** FR-AUTH-2. Сотрудник имеет приоритет над клиентом (OQ-1). */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        if (request.password() == null
                || byteLength(request.password()) > PASSWORD_MAX_BYTES) {
            throw invalidCredentials();
        }

        Optional<Employee> employee =
                employeeRepository.findByEmailIgnoreCaseAndPasswordHashIsNotNull(request.email());
        if (employee.isPresent()) {
            Employee found = employee.get();
            if (!passwordEncoder.matches(request.password(), found.getPasswordHash())) {
                throw invalidCredentials();
            }
            RefreshTokenService.Generated generated = refreshTokenService.generate();
            found.setRefreshTokenHash(generated.sha256Hex());
            found.setRefreshTokenExpiresAt(generated.expiresAt());
            Employee saved = employeeRepository.save(found);
            return tokenResponse(employeePrincipal(saved), generated,
                    userMapper.toEmployeeResponse(saved, spotAddress(saved)));
        }

        Optional<Client> client = clientRepository.findByEmailIgnoreCase(request.email());
        if (client.isPresent()) {
            Client found = client.get();
            if (!passwordEncoder.matches(request.password(), found.getPassword())) {
                throw invalidCredentials();
            }
            RefreshTokenService.Generated generated = refreshTokenService.generate();
            found.setRefreshTokenHash(generated.sha256Hex());
            found.setRefreshTokenExpiresAt(generated.expiresAt());
            Client saved = clientRepository.save(found);
            return tokenResponse(clientPrincipal(saved), generated, userMapper.toClientResponse(saved));
        }

        throw invalidCredentials();
    }

    /** FR-AUTH-3. */
    @Transactional
    public TokenResponse refresh(RefreshRequest request) {
        String hash = refreshTokenService.sha256Hex(request.refreshToken());

        Optional<Employee> employee = employeeRepository.findByRefreshTokenHash(hash);
        if (employee.isPresent()) {
            Employee found = employee.get();
            if (!isRefreshActive(found.getRefreshTokenExpiresAt())) {
                throw refreshTokenInvalid();
            }
            RefreshTokenService.Generated generated = refreshTokenService.generate();
            found.setRefreshTokenHash(generated.sha256Hex());
            found.setRefreshTokenExpiresAt(generated.expiresAt());
            Employee saved = employeeRepository.save(found);
            return tokenResponse(employeePrincipal(saved), generated,
                    userMapper.toEmployeeResponse(saved, spotAddress(saved)));
        }

        Optional<Client> client = clientRepository.findByRefreshTokenHash(hash);
        if (client.isPresent()) {
            Client found = client.get();
            if (!isRefreshActive(found.getRefreshTokenExpiresAt())) {
                throw refreshTokenInvalid();
            }
            RefreshTokenService.Generated generated = refreshTokenService.generate();
            found.setRefreshTokenHash(generated.sha256Hex());
            found.setRefreshTokenExpiresAt(generated.expiresAt());
            Client saved = clientRepository.save(found);
            return tokenResponse(clientPrincipal(saved), generated, userMapper.toClientResponse(saved));
        }

        throw refreshTokenInvalid();
    }

    /** FR-AUTH-4. Идемпотентно (OQ-2): несовпавший refresh не меняет сессию. */
    @Transactional
    public void logout(AppPrincipal principal, RefreshRequest request) {
        if (principal == null || principal.id() == null || principal.type() == null
                || request == null || request.refreshToken() == null
                || request.refreshToken().isBlank()) {
            return;
        }
        String hash = refreshTokenService.sha256Hex(request.refreshToken());

        switch (principal.type()) {
            case EMPLOYEE -> employeeRepository.findById(principal.id()).ifPresent(employee -> {
                if (Objects.equals(employee.getRefreshTokenHash(), hash)) {
                    employee.setRefreshTokenHash(null);
                    employee.setRefreshTokenExpiresAt(null);
                    employeeRepository.save(employee);
                }
            });
            case CLIENT -> clientRepository.findById(principal.id()).ifPresent(client -> {
                if (Objects.equals(client.getRefreshTokenHash(), hash)) {
                    client.setRefreshTokenHash(null);
                    client.setRefreshTokenExpiresAt(null);
                    clientRepository.save(client);
                }
            });
        }
    }

    /** FR-AUTH-5: пользователь перечитывается из БД по sub. */
    @Transactional(readOnly = true)
    public UserResponse currentUser(AppPrincipal principal) {
        if (principal == null || principal.id() == null || principal.type() == null) {
            throw unauthorized();
        }
        return switch (principal.type()) {
            case CLIENT -> clientRepository.findById(principal.id())
                    .map(userMapper::toClientResponse)
                    .orElseThrow(AuthService::unauthorized);
            case EMPLOYEE -> employeeRepository.findById(principal.id())
                    .map(employee -> userMapper.toEmployeeResponse(employee, spotAddress(employee)))
                    .orElseThrow(AuthService::unauthorized);
        };
    }

    private TokenResponse tokenResponse(AppPrincipal principal, RefreshTokenService.Generated generated,
                                        UserResponse user) {
        String accessToken = jwtService.issueAccessToken(principal);
        return new TokenResponse(accessToken, generated.rawToken(), BEARER,
                (int) jwtService.accessTtlSeconds(), user);
    }

    private AppPrincipal clientPrincipal(Client client) {
        return new AppPrincipal(client.getId(), UserType.CLIENT, client.getEmail(),
                UserRole.CLIENT, null, null);
    }

    private AppPrincipal employeePrincipal(Employee employee) {
        UserRole role = UserMapper.roleOf(employee.getPosition());
        EmployeePositionApi position = EnumBridge.toApi(employee.getPosition(), EmployeePositionApi.class);
        return new AppPrincipal(employee.getId(), UserType.EMPLOYEE, employee.getEmail(),
                role, position, employee.getRentalSpotId());
    }

    private String spotAddress(Employee employee) {
        return userDirectory.findSpotAddress(employee.getRentalSpotId()).orElse(null);
    }

    private boolean isRefreshActive(LocalDateTime expiresAt) {
        if (expiresAt == null) {
            return false;
        }
        return expiresAt.isAfter(dbClock.now());
    }

    private static void validatePassword(String password) {
        if (password == null) {
            throw passwordValidationError();
        }
        int bytes = byteLength(password);
        if (bytes < PASSWORD_MIN_BYTES || bytes > PASSWORD_MAX_BYTES) {
            throw passwordValidationError();
        }
    }

    private static int byteLength(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }

    private static ApiException passwordValidationError() {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный пароль",
                List.of(new FieldErrorItem("password",
                        "Пароль должен содержать от 8 до 72 байт UTF-8")));
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_TAKEN, "Email уже используется");
    }

    private static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, "Неверный email или пароль");
    }

    private static ApiException refreshTokenInvalid() {
        return new ApiException(ErrorCode.REFRESH_TOKEN_INVALID, "Refresh-токен недействителен");
    }

    private static ApiException unauthorized() {
        return new ApiException(ErrorCode.UNAUTHORIZED, "Требуется аутентификация");
    }
}