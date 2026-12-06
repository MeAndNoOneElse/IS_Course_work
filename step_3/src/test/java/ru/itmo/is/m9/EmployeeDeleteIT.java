package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-5, PLAYBOOK §14.3 / §15 M9 (критерий 4), OQ-19, Module M9.
 */
class EmployeeDeleteIT extends AbstractIntegrationTest {

    // Covers FR-EMP-5: физическое удаление → 204.
    @Test
    void managerDeletesEmployee() {
        var response = api().withToken(manager()).delete("/employees/3", 204);

        assertThat(response.getBody()).as("204 без тела").isNullOrEmpty();
        assertThat(count("SELECT COUNT(*) FROM employee WHERE id = 3")).isZero();
    }

    // Covers §15 M9 (критерий 4): Rent.EmployeeID становится NULL (ON DELETE SET NULL).
    @Test
    void deleteSetsRentEmployeeToNull() {
        long rentId = jdbc().queryForObject(
                "INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                        + "VALUES (3, 5, 3, 1, INTERVAL '4 hours', 'active', "
                        + "LOCALTIMESTAMP - INTERVAL '1 hour') RETURNING id", Long.class);

        api().withToken(manager()).delete("/employees/3", 204);

        assertThat(jdbc().queryForObject(
                "SELECT employeeid FROM rent WHERE id = ?", Long.class, rentId))
                .as("EmployeeID обнулён силами БД")
                .isNull();
        assertThat(count("SELECT COUNT(*) FROM rent WHERE id = ?", rentId)).isEqualTo(1L);
    }

    // Covers OQ-19: удалять самого себя разрешено.
    @Test
    void managerCanDeleteHimself() {
        api().withToken(manager()).delete("/employees/" + TestTokens.MANAGER_ID, 204);

        assertThat(count("SELECT COUNT(*) FROM employee WHERE id = ?", TestTokens.MANAGER_ID)).isZero();
    }

    // Covers FR-EMP-5: несуществующий сотрудник → 404.
    @Test
    void unknownEmployeeIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/employees/999999", 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: DELETE — только MANAGER.
    @Test
    void deleteIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).delete("/employees/3", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).delete("/employees/3", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().delete("/employees/3", 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM employee WHERE id = 3")).isEqualTo(1L);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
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