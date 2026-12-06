package ru.itmo.is.m15;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-12, PLAYBOOK §19.5, §20 M15 (критерий 2–3), Module M15.
 */
class RepairCenterUpdateIT extends AbstractIntegrationTest {

    // Covers FR-CAT-12: PATCH меняет адрес (trim); ссылка из заявки сохраняется.
    @Test
    void managerUpdatesRepairCenter() {
        JsonBody center = JsonBody.of(api().withToken(manager())
                .patch("/repair-centers/1", Map.of("address", "  Новый адрес, 1  "), 200));

        assertThat(center.longValue("$.id")).isEqualTo(1L);
        assertThat(center.text("$.address")).as("trim").isEqualTo("Новый адрес, 1");
        assertThat(text("SELECT address FROM repaircenter WHERE id = 1")).isEqualTo("Новый адрес, 1");
        assertThat(jdbc().queryForObject(
                "SELECT repaircenterid FROM repairrequest WHERE id = 1", Long.class))
                .as("PATCH не блокируется ссылками (блокируется только DELETE)")
                .isEqualTo(1L);
    }

    // Covers §19.5 / P2-13: невалидный адрес → 400, несуществующий пункт → 404.
    @Test
    void updateValidationAndNotFound() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/repair-centers/1", Map.of("address", ""), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/repair-centers/1", Map.of("address", "   "), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/repair-centers/1", Map.of("address", "a".repeat(256)), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .patch("/repair-centers/1", Map.of(), 400), "address");

        ProblemAssertions.problem(api().withToken(manager)
                .patch("/repair-centers/999999", Map.of("address", "Адрес"), 404), 404, "NOT_FOUND");

        assertThat(text("SELECT address FROM repaircenter WHERE id = 1")).isEqualTo("Промзона, ангар 4");
    }

    // Covers §6.1: PATCH — только MANAGER.
    @Test
    void updateIsManagerOnly() {
        Map<String, Object> body = Map.of("address", "Чужой адрес");

        ProblemAssertions.problem(api().withToken(cashier()).patch("/repair-centers/1", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).patch("/repair-centers/1", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().patch("/repair-centers/1", body, 401), 401, "UNAUTHORIZED");

        assertThat(text("SELECT address FROM repaircenter WHERE id = 1")).isEqualTo("Промзона, ангар 4");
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