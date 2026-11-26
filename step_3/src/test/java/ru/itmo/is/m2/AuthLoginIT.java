package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestCrypto;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AUTH-2, AC-AUTH-3, AC-AUTH-4, Module M2 (PLAYBOOK §9/M2, §8.4, §7.2).
 */
class AuthLoginIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    // Covers AC-AUTH-4: демо-клиент.
    @Test
    void clientLoginReturnsClientIdentity() {
        JsonBody body = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);

        assertThat(body.text("$.tokenType")).isEqualTo("Bearer");
        assertThat(body.intValue("$.expiresIn")).isEqualTo(900);
        assertThat(body.text("$.accessToken")).isNotBlank();
        assertThat(body.text("$.refreshToken")).isNotBlank();

        assertThat(body.longValue("$.user.id")).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(body.text("$.user.type")).isEqualTo("CLIENT");
        assertThat(body.text("$.user.role")).isEqualTo("CLIENT");
        assertThat(body.text("$.user.name")).isEqualTo("Демо Клиент");
        assertThat(body.text("$.user.email")).isEqualTo(TestTokens.CLIENT_EMAIL);
        assertThat(body.value("$.user.position")).isNull();
        assertThat(body.value("$.user.spotId")).isNull();
        assertThat(body.value("$.user.spotAddress")).isNull();

        assertThat(body.raw()).doesNotContain(TestTokens.PASSWORD);
    }

    // Covers AC-AUTH-4: кассир — EMPLOYEE/CASHIER, точка 1 и её адрес.
    @Test
    void cashierLoginReturnsEmployeeIdentity() {
        JsonBody body = api().loginJson(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);

        assertThat(body.longValue("$.user.id")).isEqualTo(TestTokens.CASHIER_ID);
        assertThat(body.text("$.user.type")).isEqualTo("EMPLOYEE");
        assertThat(body.text("$.user.role")).isEqualTo("EMPLOYEE");
        assertThat(body.text("$.user.position")).isEqualTo("CASHIER");
        assertThat(body.longValue("$.user.spotId")).isEqualTo(1L);
        assertThat(body.text("$.user.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
    }

    // Covers AC-AUTH-4 / A-1: менеджер — MANAGER, точка 2.
    @Test
    void managerLoginReturnsManagerRole() {
        JsonBody body = api().loginJson(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        assertThat(body.longValue("$.user.id")).isEqualTo(TestTokens.MANAGER_ID);
        assertThat(body.text("$.user.role")).isEqualTo("MANAGER");
        assertThat(body.text("$.user.position")).isEqualTo("MANAGER");
        assertThat(body.longValue("$.user.spotId")).isEqualTo(2L);
        assertThat(body.text("$.user.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
    }

    // Covers AC-AUTH-3: неверный пароль и несуществующий email неразличимы.
    @Test
    void wrongPasswordAndUnknownEmailAreIndistinguishable() {
        var wrongPassword = api().post("/auth/login",
                Map.of("email", TestTokens.CLIENT_EMAIL, "password", "WrongPassword1!"), 401);
        var unknownEmail = api().post("/auth/login",
                Map.of("email", "nobody@example.com", "password", TestTokens.PASSWORD), 401);

        JsonBody first = JsonBody.of(wrongPassword);
        JsonBody second = JsonBody.of(unknownEmail);

        assertThat(first.text("$.code")).isEqualTo("INVALID_CREDENTIALS");
        assertThat(second.text("$.code")).isEqualTo("INVALID_CREDENTIALS");
        assertThat(first.intValue("$.status")).isEqualTo(401);
        assertThat(second.intValue("$.status")).isEqualTo(401);
        assertThat(first.text("$.detail"))
                .as("ответ не раскрывает, что именно неверно (FR-AUTH-2)")
                .isEqualTo(second.text("$.detail"));
        assertThat(wrongPassword.getHeaders().getContentType()).isNotNull();
        assertThat(wrongPassword.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();
    }

    // Covers FR-AUTH-2: refresh перезаписывается — одна активная сессия (NFR-5).
    @Test
    void loginStoresSingleActiveRefreshSession() {
        JsonBody firstLogin = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String firstRefresh = firstLogin.text("$.refreshToken");

        String firstHash = jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID);
        assertThat(TestCrypto.looksLikeSha256Hex(firstHash))
                .as("в БД только SHA-256 hex из refresh-токена")
                .isTrue();
        assertThat(firstHash).isEqualTo(TestCrypto.sha256Hex(firstRefresh));
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenexpiresat > LOCALTIMESTAMP FROM client WHERE id = ?",
                Boolean.class, TestTokens.CLIENT_ID))
                .as("срок refresh-токена — 7 дней (NFR-5)")
                .isTrue();
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenexpiresat > LOCALTIMESTAMP + INTERVAL '6 days' FROM client WHERE id = ?",
                Boolean.class, TestTokens.CLIENT_ID))
                .isTrue();

        JsonBody secondLogin = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String secondHash = jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID);

        assertThat(secondHash).isEqualTo(TestCrypto.sha256Hex(secondLogin.text("$.refreshToken")));
        assertThat(secondHash).as("новая сессия вытесняет предыдущую")
                .isNotEqualTo(firstHash);
    }

    // Covers FR-AUTH-2: сотрудник тоже получает refresh-сессию (в Employee, не в Client).
    @Test
    void employeeLoginStoresRefreshSessionInEmployeeRow() {
        JsonBody login = api().loginJson(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        String hash = jdbc().queryForObject(
                "SELECT refreshtokenhash FROM employee WHERE id = ?", String.class, TestTokens.MANAGER_ID);

        assertThat(hash).isEqualTo(TestCrypto.sha256Hex(login.text("$.refreshToken")));
    }

    // Covers FR-AUTH-2: невалидное тело → 400 VALIDATION_ERROR (не 401).
    @Test
    void blankCredentialsAreValidationError() {
        var response = api().post("/auth/login", Map.of("email", "", "password", ""), 400);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("VALIDATION_ERROR");
        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields).contains("email", "password");
    }
}