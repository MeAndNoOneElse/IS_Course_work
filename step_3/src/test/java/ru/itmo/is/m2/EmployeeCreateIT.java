package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestCrypto;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-1, AC-EMP-1…AC-EMP-3, Module M2 (PLAYBOOK §9/M2, §8.3, §7.2).
 */
class EmployeeCreateIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");
    private static final String NEW_EMPLOYEE_EMAIL = "new.cashier@example.com";
    private static final String NEW_EMPLOYEE_PASSWORD = "Password1!";

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Covers FR-EMP-1, AC-EMP-1: MANAGER создаёт сотрудника; пароль — BCrypt, position в БД lowercase.
    @Test
    void managerCreatesEmployee() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        JsonBody created = api().createEmployee(managerToken, employeeBody(
                "Новый Кассир", NEW_EMPLOYEE_EMAIL, NEW_EMPLOYEE_PASSWORD, "CASHIER", 1));

        assertThat(created.longValue("$.id")).isPositive();
        assertThat(created.text("$.name")).isEqualTo("Новый Кассир");
        assertThat(created.text("$.email")).isEqualTo(NEW_EMPLOYEE_EMAIL);
        assertThat(created.text("$.position")).isEqualTo("CASHIER");
        assertThat(created.longValue("$.spotId")).isEqualTo(1L);
        assertThat(created.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");

        Map<String, Object> row = jdbc().queryForMap(
                "SELECT position::text AS position, passwordhash FROM employee WHERE lower(email) = ?",
                NEW_EMPLOYEE_EMAIL);
        assertThat(row.get("position")).as("AC-EMP-1: Position в БД в lowercase").isEqualTo("cashier");
        String hash = (String) row.get("passwordhash");
        assertThat(TestCrypto.looksLikeBcrypt(hash)).isTrue();
        assertThat(passwordEncoder.matches(NEW_EMPLOYEE_PASSWORD, hash)).isTrue();

        // AC-EMP-1: созданный сотрудник может войти с указанным паролем.
        JsonBody login = api().loginJson(NEW_EMPLOYEE_EMAIL, NEW_EMPLOYEE_PASSWORD);
        assertThat(login.text("$.user.role")).isEqualTo("EMPLOYEE");
        assertThat(login.text("$.user.position")).isEqualTo("CASHIER");
        assertThat(login.longValue("$.user.spotId")).isEqualTo(1L);
        assertThat(login.text("$.user.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
    }

    // Covers AC-EMP-2: EMPLOYEE не может создавать сотрудников.
    @Test
    void employeeCannotCreateEmployee() {
        String cashierToken = api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(cashierToken).post("/employees",
                employeeBody("Некто", "forbidden@example.com", NEW_EMPLOYEE_PASSWORD, "CASHIER", 1), 403);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("FORBIDDEN");
        assertThat(countEmployees("forbidden@example.com")).isZero();
    }

    // Covers AC-EMP-2: CLIENT не может создавать сотрудников.
    @Test
    void clientCannotCreateEmployee() {
        String clientToken = api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(clientToken).post("/employees",
                employeeBody("Некто", "forbidden@example.com", NEW_EMPLOYEE_PASSWORD, "CASHIER", 1), 403);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("FORBIDDEN");
        assertThat(countEmployees("forbidden@example.com")).isZero();
    }

    // Covers AC-EMP-2: без токена → 401 UNAUTHORIZED.
    @Test
    void anonymousCannotCreateEmployee() {
        var response = api().post("/employees",
                employeeBody("Некто", "forbidden@example.com", NEW_EMPLOYEE_PASSWORD, "CASHIER", 1), 401);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("UNAUTHORIZED");
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();
    }

    // Covers AC-EMP-3: повторный email (другой регистр) → 409 EMAIL_TAKEN.
    @Test
    void duplicateEmailInOtherCaseIsRejected() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(managerToken).post("/employees", employeeBody(
                "Дубль", "CASHIER@DEMO.RU", NEW_EMPLOYEE_PASSWORD, "CASHIER", 1), 409);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("EMAIL_TAKEN");
        assertThat(countEmployees("cashier@demo.ru")).isEqualTo(1L);
    }

    // Covers AC-EMP-3: несуществующий spotId → 400 VALIDATION_ERROR (field=spotId).
    @Test
    void unknownSpotIsValidationError() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(managerToken).post("/employees", employeeBody(
                "Без Точки", "no.spot@example.com", NEW_EMPLOYEE_PASSWORD, "CASHIER", 999_999), 400);

        assertValidationError(response, "/employees", "spotId");
        assertThat(countEmployees("no.spot@example.com")).isZero();
    }

    // Covers FR-EMP-1 / §8.3: отсутствующий spotId → 400 (field=spotId).
    @Test
    void missingSpotIsValidationError() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        Map<String, Object> body = employeeBody(
                "Без Точки", "no.spot@example.com", NEW_EMPLOYEE_PASSWORD, "CASHIER", 1);
        body.remove("spotId");

        var response = api().withToken(managerToken).post("/employees", body, 400);

        assertValidationError(response, "/employees", "spotId");
    }

    // Covers FR-EMP-1: пароль короче 8 байт → 400 (field=password).
    @Test
    void shortPasswordIsValidationError() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(managerToken).post("/employees", employeeBody(
                "Короткий Пароль", "short@example.com", "Short1!", "CASHIER", 1), 400);

        assertValidationError(response, "/employees", "password");
        assertThat(countEmployees("short@example.com")).isZero();
    }

    // Covers FR-EMP-1: неизвестная position → 400 VALIDATION_ERROR.
    @Test
    void unknownPositionIsValidationError() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        var response = api().withToken(managerToken).post("/employees", employeeBody(
                "Неизвестная Должность", "position@example.com", NEW_EMPLOYEE_PASSWORD, "BOSS", 1), 400);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("VALIDATION_ERROR");
        assertThat(body.maps("$.errors")).isNotEmpty();
        assertThat(countEmployees("position@example.com")).isZero();
    }

    private static Map<String, Object> employeeBody(String name, String email, String password,
                                                    String position, long spotId) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("password", password);
        body.put("position", position);
        body.put("spotId", spotId);
        return body;
    }

    private long countEmployees(String email) {
        Long count = jdbc().queryForObject(
                "SELECT COUNT(*) FROM employee WHERE lower(email) = lower(?)", Long.class, email);
        return count == null ? 0L : count;
    }

    private static void assertValidationError(ResponseEntity<String> response, String path,
                                              String expectedField) {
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
        assertThat(body.text("$.instance")).isEqualTo("/api" + path);
        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields)
                .as("errors[] содержит путь к невалидному полю")
                .anySatisfy(field -> assertThat(field).containsIgnoringCase(expectedField));
    }
}