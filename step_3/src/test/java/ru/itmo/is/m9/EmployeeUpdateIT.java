package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-4, PLAYBOOK §14.3 (D-P1-04 — presence-aware DTO), OQ-1, Module M9.
 *
 * <p>{@code PATCH /employees/{id}}: absent ≠ {@code null}; явный {@code null} допустим только
 * для {@code spotId} (снять точку), для {@code name}/{@code email}/{@code position} — 400.
 */
class EmployeeUpdateIT extends AbstractIntegrationTest {

    // Covers FR-EMP-4: частичное обновление name не меняет остальные поля.
    @Test
    void updateNameKeepsOtherFields() {
        JsonBody employee = patch(3L, Map.of("name", "Новый Техник"));

        assertThat(employee.text("$.name")).isEqualTo("Новый Техник");
        assertThat(employee.text("$.email")).isEqualTo("technician@demo.ru");
        assertThat(employee.text("$.position")).isEqualTo("TECHNICIAN");
        assertThat(employee.longValue("$.spotId")).isEqualTo(1L);
        assertThat(text("SELECT name FROM employee WHERE id = 3")).isEqualTo("Новый Техник");
    }

    // Covers FR-EMP-4: обновление email.
    @Test
    void updateEmail() {
        JsonBody employee = patch(3L, Map.of("email", "tech.new@example.com"));

        assertThat(employee.text("$.email")).isEqualTo("tech.new@example.com");
        assertThat(text("SELECT email FROM employee WHERE id = 3")).isEqualTo("tech.new@example.com");
    }

    // Covers FR-EMP-4 / A-4: position в JSON UPPERCASE, в БД lowercase.
    @Test
    void updatePositionWritesDbEnum() {
        JsonBody employee = patch(3L, Map.of("position", "CASHIER"));

        assertThat(employee.text("$.position")).isEqualTo("CASHIER");
        assertThat(text("SELECT position::text FROM employee WHERE id = 3")).isEqualTo("cashier");
    }

    // Covers FR-EMP-4: spotId меняется, адрес точки подгружается.
    @Test
    void updateSpotChangesAddress() {
        JsonBody employee = patch(3L, Map.of("spotId", 2));

        assertThat(employee.longValue("$.spotId")).isEqualTo(2L);
        assertThat(employee.text("$.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(jdbc().queryForObject(
                "SELECT rentalspot FROM employee WHERE id = 3", Long.class)).isEqualTo(2L);
    }

    // Covers D-P1-04: явный null в spotId снимает точку.
    @Test
    void explicitNullSpotClearsAssignment() {
        Map<String, Object> body = new HashMap<>();
        body.put("spotId", null);

        JsonBody employee = patch(3L, body);

        assertThat(employee.value("$.spotId")).as("точка снята").isNull();
        assertThat(employee.value("$.spotAddress")).isNull();
        assertThat(employee.raw()).contains("\"spotId\":null");
        assertThat(jdbc().queryForObject(
                "SELECT rentalspot FROM employee WHERE id = 3", Long.class)).isNull();
    }

    // Covers AC-EMP-3 / OQ-1: email занят сотрудником (другой регистр) → 409 EMAIL_TAKEN.
    @Test
    void emailTakenByEmployeeIsConflict() {
        var response = api().withToken(manager()).patch("/employees/3",
                Map.of("email", "CASHIER@DEMO.RU"), 409);

        ProblemAssertions.problem(response, 409, "EMAIL_TAKEN");
        assertThat(text("SELECT email FROM employee WHERE id = 3")).isEqualTo("technician@demo.ru");
    }

    // Covers OQ-1: email занят клиентом (другой регистр) → 409 EMAIL_TAKEN.
    @Test
    void emailTakenByClientIsConflict() {
        var response = api().withToken(manager()).patch("/employees/3",
                Map.of("email", "Client@Demo.RU"), 409);

        ProblemAssertions.problem(response, 409, "EMAIL_TAKEN");
    }

    // Covers §14.3: свой email (в другом регистре) не считается занятым.
    @Test
    void ownEmailIsAllowed() {
        JsonBody employee = patch(1L, Map.of("email", "CASHIER@DEMO.RU"));

        assertThat(employee.text("$.email")).isEqualToIgnoringCase("cashier@demo.ru");
        assertThat(text("SELECT email FROM employee WHERE id = 1")).isEqualToIgnoringCase("cashier@demo.ru");
    }

    // Covers D-P1-04: явный null для name/email/position → 400 VALIDATION_ERROR.
    @Test
    void explicitNullsForRequiredFieldsAreRejected() {
        assertValidationErrorField(mapWith("name", null), "name");
        assertValidationErrorField(mapWith("email", null), "email");
        assertValidationErrorField(mapWith("position", null), "position");
    }

    // Covers D-P1-04: пустое тело → 400 (field=body).
    @Test
    void emptyBodyIsRejected() {
        var response = api().withToken(manager()).patch("/employees/3", Map.of(), 400);

        ProblemAssertions.validationError(response, "body");
    }

    // Covers §14.3: несуществующая точка → 400 (field=spotId).
    @Test
    void unknownSpotIsRejected() {
        var response = api().withToken(manager()).patch("/employees/3",
                Map.of("spotId", 999_999), 400);

        ProblemAssertions.validationError(response, "spotId");
    }

    // Covers §14.3: невалидные значения полей → 400.
    @Test
    void invalidValuesAreRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/employees/3", Map.of("name", "   "), 400), "name");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/employees/3", Map.of("name", "n".repeat(151)), 400), "name");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/employees/3", Map.of("email", "not-an-email"), 400), "email");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/employees/3", Map.of("position", "BOSS"), 400));
    }

    // Covers FR-EMP-4: несуществующий сотрудник → 404.
    @Test
    void unknownEmployeeIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/employees/999999", Map.of("name", "Никто"), 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: PATCH — только MANAGER.
    @Test
    void updateIsManagerOnly() {
        Map<String, Object> body = Map.of("name", "Кто-то");

        ProblemAssertions.problem(api().withToken(cashier()).patch("/employees/3", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).patch("/employees/3", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().patch("/employees/3", body, 401), 401, "UNAUTHORIZED");
    }

    private JsonBody patch(long employeeId, Map<String, Object> body) {
        var response = api().withToken(manager()).patch("/employees/" + employeeId, body, 200);
        return JsonBody.of(response);
    }

    private void assertValidationErrorField(Map<String, Object> body, String expectedField) {
        var response = api().withToken(manager()).patch("/employees/3", body, 400);
        ProblemAssertions.validationError(response, expectedField);
    }

    private static Map<String, Object> mapWith(String key, Object value) {
        Map<String, Object> body = new HashMap<>();
        body.put(key, value);
        return body;
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}