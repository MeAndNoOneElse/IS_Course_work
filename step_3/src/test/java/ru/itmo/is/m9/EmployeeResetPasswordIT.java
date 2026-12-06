package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestCrypto;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-6, PLAYBOOK §14.3 / §15 M9 (критерий 5), Module M9.
 *
 * <p>{@code POST /employees/{id}/reset-password}: BCrypt, 8…72 байта, обнуление текущей
 * refresh-сессии сотрудника.
 */
class EmployeeResetPasswordIT extends AbstractIntegrationTest {

    // Covers §15 M9: новый пароль работает, старый отозван, refresh очищен.
    @Test
    void resetPasswordChangesLoginAndRevokesRefresh() {
        JsonBody login = api().loginJson(TestTokens.TECHNICIAN_EMAIL, TestTokens.PASSWORD);
        String oldRefresh = login.text("$.refreshToken");
        assertThat(TestCrypto.looksLikeSha256Hex(text(
                "SELECT refreshtokenhash FROM employee WHERE id = 3"))).isTrue();

        api().withToken(manager()).post("/employees/3/reset-password",
                Map.of("newPassword", "NewPassword1!"), 204);

        assertThat(text("SELECT refreshtokenhash FROM employee WHERE id = 3"))
                .as("refresh-сессия обнулена").isNull();
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenexpiresat FROM employee WHERE id = 3", Object.class)).isNull();

        ProblemAssertions.problem(api().post("/auth/login",
                Map.of("email", TestTokens.TECHNICIAN_EMAIL, "password", TestTokens.PASSWORD), 401),
                401, "INVALID_CREDENTIALS");

        JsonBody newLogin = api().loginJson(TestTokens.TECHNICIAN_EMAIL, "NewPassword1!");
        assertThat(newLogin.text("$.user.position")).isEqualTo("TECHNICIAN");
        assertThat(newLogin.longValue("$.user.spotId")).isEqualTo(1L);

        ProblemAssertions.problem(api().post("/auth/refresh",
                Map.of("refreshToken", oldRefresh), 401), 401, "REFRESH_TOKEN_INVALID");
    }

    // Covers FR-EMP-6: пароль 8…72 байта UTF-8.
    @Test
    void passwordLengthIsValidated() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/employees/3/reset-password", Map.of("newPassword", "Short1!"), 400), "newPassword");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/employees/3/reset-password", Map.of("newPassword", "a".repeat(73)), 400), "newPassword");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/employees/3/reset-password", Map.of("newPassword", ""), 400), "newPassword");

        api().withToken(manager).post("/employees/3/reset-password",
                Map.of("newPassword", "12345678"), 204);
        assertThat(api().loginJson(TestTokens.TECHNICIAN_EMAIL, "12345678").longValue("$.user.id"))
                .as("нижняя граница 8 байт принимается").isEqualTo(3L);
    }

    // Covers FR-EMP-6: несуществующий сотрудник → 404.
    @Test
    void unknownEmployeeIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).post("/employees/999999/reset-password",
                Map.of("newPassword", "Password1!"), 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: reset-password — только MANAGER.
    @Test
    void resetIsManagerOnly() {
        Map<String, Object> body = Map.of("newPassword", "Password1!");

        ProblemAssertions.problem(api().withToken(cashier()).post("/employees/3/reset-password", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post("/employees/3/reset-password", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/employees/3/reset-password", body, 401),
                401, "UNAUTHORIZED");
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