package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestCrypto;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AUTH-1, AC-AUTH-1, AC-AUTH-2, Module M2 (PLAYBOOK §9/M2, §8.2, §8.4, §7.2).
 */
class AuthRegisterIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");
    private static final String NEW_EMAIL = "new.client@example.com";
    private static final String NEW_PASSWORD = "Password1!";

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Covers FR-AUTH-1, AC-AUTH-1: 201 TokenResponse + клиент в БД с BCrypt-хэшем.
    @Test
    void registerReturnsClientTokenResponse() {
        JsonBody body = api().registerClient("Новый Клиент", NEW_EMAIL, NEW_PASSWORD);

        assertThat(body.text("$.tokenType")).as("tokenType").isEqualTo("Bearer");
        assertThat(body.intValue("$.expiresIn")).as("expiresIn (NFR-4)").isEqualTo(900);
        assertThat(body.text("$.accessToken")).isNotBlank();
        assertThat(body.text("$.refreshToken")).isNotBlank();

        assertThat(body.text("$.user.type")).isEqualTo("CLIENT");
        assertThat(body.text("$.user.role")).isEqualTo("CLIENT");
        assertThat(body.text("$.user.name")).isEqualTo("Новый Клиент");
        assertThat(body.text("$.user.email")).isEqualTo(NEW_EMAIL);
        assertThat(body.longValue("$.user.id")).isPositive();

        // null-поля присутствуют в JSON (REQ §3.1)
        assertThat(body.value("$.user.position")).as("у клиента нет position").isNull();
        assertThat(body.value("$.user.spotId")).as("у клиента нет spotId").isNull();
        assertThat(body.value("$.user.spotAddress")).as("у клиента нет spotAddress").isNull();

        // NFR-6: пароль не возвращается в теле
        assertThat(body.raw()).doesNotContain(NEW_PASSWORD);

        String hash = jdbc().queryForObject(
                "SELECT psswrd FROM client WHERE lower(email) = ?", String.class, NEW_EMAIL);
        assertThat(hash).as("пароль хранится только как BCrypt-хэш").isNotNull();
        assertThat(TestCrypto.looksLikeBcrypt(hash)).isTrue();
        assertThat(hash).isNotEqualTo(NEW_PASSWORD);
        assertThat(passwordEncoder.matches(NEW_PASSWORD, hash))
                .as("BCrypt-хэш соответствует отправленному паролю")
                .isTrue();

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE lower(email) = ?", String.class, NEW_EMAIL))
                .as("FR-AUTH-1: refresh-сессия сохранена как SHA-256 hex (NFR-5)")
                .isEqualTo(TestCrypto.sha256Hex(body.text("$.refreshToken")));
    }

    // Covers AC-AUTH-2: email занят клиентом (регистронезависимо).
    @Test
    void registerRejectsExistingClientEmailInOtherCase() {
        var response = api().post("/auth/client/register", registrationBody(
                "Дубль", "CLIENT@DEMO.RU", NEW_PASSWORD), 409);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("EMAIL_TAKEN");
        assertThat(body.intValue("$.status")).as("status в теле = HTTP (M-01)").isEqualTo(409);
        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM client WHERE lower(email) = 'client@demo.ru'", Long.class))
                .as("новый клиент не создан")
                .isEqualTo(1L);
    }

    // Covers AC-AUTH-2 / OQ-1: email занят сотрудником (регистронезависимо).
    @Test
    void registerRejectsExistingEmployeeEmailInOtherCase() {
        var response = api().post("/auth/client/register", registrationBody(
                "Дубль", "Cashier@Demo.RU", NEW_PASSWORD), 409);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("EMAIL_TAKEN");
        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM client WHERE lower(email) = 'cashier@demo.ru'", Long.class))
                .as("клиент с email сотрудника не создан")
                .isZero();
    }

    // Covers FR-AUTH-1: Bean Validation/сервисные проверки → 400 VALIDATION_ERROR + errors[].
    @Test
    void registerRejectsInvalidFields() {
        assertValidationError(api().post("/auth/client/register",
                registrationBody("", NEW_EMAIL, NEW_PASSWORD)), "name");
        assertValidationError(api().post("/auth/client/register",
                registrationBody("Клиент", "not-an-email", NEW_PASSWORD)), "email");
        assertValidationError(api().post("/auth/client/register",
                registrationBody("Клиент", NEW_EMAIL, "Short1!")), "password");
        assertValidationError(api().post("/auth/client/register",
                registrationBody("Клиент", NEW_EMAIL, "a".repeat(73))), "password");
    }

    // Covers FR-AUTH-1: нижняя граница длины пароля (8 байт UTF-8) допустима.
    @Test
    void registerAcceptsPasswordOfMinimumLength() {
        JsonBody body = api().registerClient("Клиент", "min.password@example.com", "12345678");

        assertThat(body.text("$.user.type")).isEqualTo("CLIENT");
        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM client WHERE lower(email) = 'min.password@example.com'", Long.class))
                .isEqualTo(1L);
    }

    private static Map<String, Object> registrationBody(String name, String email, String password) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("password", password);
        return body;
    }

    private static void assertValidationError(ResponseEntity<String> response, String expectedField) {
        assertThat(response.getStatusCode().value())
                .as("невалидный запрос должен давать 400; тело: %s", response.getBody())
                .isEqualTo(400);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON))
                .as("AC-CROSS-1: application/problem+json")
                .isTrue();

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("VALIDATION_ERROR");
        assertThat(body.intValue("$.status")).isEqualTo(400);
        assertThat(body.text("$.instance")).isEqualTo("/api/auth/client/register");
        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields)
                .as("errors[] содержит путь к невалидному полю")
                .anySatisfy(field -> assertThat(field).containsIgnoringCase(expectedField));
    }
}