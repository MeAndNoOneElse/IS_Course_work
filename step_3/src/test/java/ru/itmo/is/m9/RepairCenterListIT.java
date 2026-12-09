package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-10, PLAYBOOK §14.4, Module M9.
 */
class RepairCenterListIT extends AbstractIntegrationTest {

    // Covers FR-CAT-10: массив без пагинации, сортировка по id.
    @Test
    void employeeListsRepairCentersSortedById() {
        jdbc().update("INSERT INTO repaircenter (address) VALUES ('Промзона, ангар 5')");

        JsonBody body = api().withToken(cashier()).getJson("/repair-centers", 200);

        List<Map<String, Object>> centers = body.maps("$");
        assertThat(centers).hasSize(2);
        assertThat(centers.stream().map(center -> ((Number) center.get("id")).longValue()).toList())
                .as("сортировка по id asc").containsExactly(1L, 2L);
        assertThat(centers.get(0).get("address")).isEqualTo("Промзона, ангар 4");
        assertThat(centers.get(1).get("address")).isEqualTo("Промзона, ангар 5");
        assertThat(centers.get(0).keySet()).containsExactlyInAnyOrder("id", "address");
    }

    // Covers FR-CAT-10 / A-1: менеджер тоже имеет доступ (ROLE_EMPLOYEE).
    @Test
    void managerCanListRepairCenters() {
        assertThat(api().withToken(manager()).getJson("/repair-centers", 200).maps("$")).hasSize(1);
    }

    // Covers FR-CAT-10: CLIENT → 403, без токена → 401.
    @Test
    void listIsEmployeeOnly() {
        ProblemAssertions.problem(api().withToken(client()).get("/repair-centers", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/repair-centers", 401), 401, "UNAUTHORIZED");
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