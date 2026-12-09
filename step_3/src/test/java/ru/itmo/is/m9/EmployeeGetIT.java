package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-3, PLAYBOOK §14.3, Module M9.
 */
class EmployeeGetIT extends AbstractIntegrationTest {

    // Covers FR-EMP-3: карточка сотрудника (EmployeeResponse, без пароля).
    @Test
    void managerReadsEmployee() {
        JsonBody employee = api().withToken(manager()).getJson("/employees/1", 200);

        assertThat(employee.longValue("$.id")).isEqualTo(1L);
        assertThat(employee.text("$.name")).isEqualTo("Петр Васильев");
        assertThat(employee.text("$.email")).isEqualTo("cashier@demo.ru");
        assertThat(employee.text("$.position")).as("AC-CROSS-4").isEqualTo("CASHIER");
        assertThat(employee.longValue("$.spotId")).isEqualTo(1L);
        assertThat(employee.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(employee.raw()).as("NFR-6: пароль/хэш не отдаются")
                .doesNotContain("$2")
                .doesNotContain("password");
    }

    // Covers FR-EMP-3: несуществующий сотрудник → 404 NOT_FOUND.
    @Test
    void unknownEmployeeIsNotFound() {
        var response = api().withToken(manager()).get("/employees/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/employees/999999");
    }

    // Covers §14.3 / §6.1: карточка — только MANAGER.
    @Test
    void getIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/employees/1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/employees/1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/employees/1", 401), 401, "UNAUTHORIZED");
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