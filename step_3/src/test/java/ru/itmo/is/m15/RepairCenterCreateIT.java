package ru.itmo.is.m15;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-11, PLAYBOOK §19.5, §20 M15 (критерий 2–3), Module M15.
 */
class RepairCenterCreateIT extends AbstractIntegrationTest {

    // Covers FR-CAT-11: 201, адрес триммится, строка в БД.
    @Test
    void managerCreatesRepairCenter() {
        var response = api().withToken(manager())
                .post("/repair-centers", Map.of("address", "  Промзона, ангар 5  "), 201);

        JsonBody center = JsonBody.of(response);
        long id = center.longValue("$.id");
        assertThat(id).isPositive();
        assertThat(center.text("$.address")).as("trim").isEqualTo("Промзона, ангар 5");
        assertThat(center.text("$.address")).doesNotStartWith(" ");
        assertThat(text("SELECT address FROM repaircenter WHERE id = ?", id))
                .isEqualTo("Промзона, ангар 5");
    }

    // Covers §19.5 / P2-13: @Valid на RepairCenterRequest → 400 + errors[].
    @Test
    void createValidation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/repair-centers", Map.of("address", ""), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/repair-centers", Map.of("address", "   "), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/repair-centers", Map.of("address", "a".repeat(256)), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/repair-centers", Map.of(), 400), "address");

        assertThat(count("SELECT COUNT(*) FROM repaircenter")).as("ничего не создано").isEqualTo(1L);
    }

    // Covers §6.1: создание ремонтного пункта — только MANAGER.
    @Test
    void createIsManagerOnly() {
        Map<String, Object> body = Map.of("address", "Промзона, ангар 6");

        ProblemAssertions.problem(api().withToken(cashier()).post("/repair-centers", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post("/repair-centers", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/repair-centers", body, 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM repaircenter")).isEqualTo(1L);
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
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