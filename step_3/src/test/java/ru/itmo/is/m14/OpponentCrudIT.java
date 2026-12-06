package ru.itmo.is.m14;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-14…17, PLAYBOOK §19.4 (D-P2-01/07/10), §20 M14 (критерий 4), OI-P2-5/7/9,
 * Module M14.
 *
 * <p>Фикстура {@code reset.sql}: opponent 1 «SnowRent Competitor» + 2 цены (см. {@code OpponentPricesIT}).
 */
class OpponentCrudIT extends AbstractIntegrationTest {

    // Covers FR-CAT-14: список конкурентов (массив без пагинации).
    @Test
    void managerListsOpponents() {
        JsonBody body = api().withToken(manager()).getJson("/opponents", 200);

        List<Map<String, Object>> items = body.maps("$");
        assertThat(items).hasSize(1);
        Map<String, Object> opponent = items.get(0);
        assertThat(opponent.keySet()).containsExactlyInAnyOrder("id", "orgName", "address");
        assertThat(((Number) opponent.get("id")).longValue()).isEqualTo(1L);
        assertThat(opponent.get("orgName")).isEqualTo("SnowRent Competitor");
        assertThat(opponent.get("address")).isEqualTo("ул. Горная, 17");
    }

    // Covers FR-CAT-15: создание с триммингом; nullable-поля.
    @Test
    void managerCreatesOpponent() {
        JsonBody opponent = JsonBody.of(api().withToken(manager()).post("/opponents",
                Map.of("orgName", "  ООО Конкурент  ", "address", "  ул. Тестовая, 1  "), 201));

        long id = opponent.longValue("$.id");
        assertThat(id).isPositive();
        assertThat(opponent.text("$.orgName")).as("тримминг").isEqualTo("ООО Конкурент");
        assertThat(opponent.text("$.address")).isEqualTo("ул. Тестовая, 1");
        assertThat(text("SELECT orgname FROM opponents WHERE id = ?", id)).isEqualTo("ООО Конкурент");

        JsonBody onlyOrg = JsonBody.of(api().withToken(manager())
                .post("/opponents", Map.of("orgName", "Только имя"), 201));
        assertThat(onlyOrg.value("$.address")).as("address nullable").isNull();
        assertThat(onlyOrg.raw()).contains("\"address\":null");
    }

    // Covers OI-P2-7 / P2-13: невалидные тела → 400 (+ errors[]).
    @Test
    void createValidation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).post("/opponents", Map.of(), 400), "body");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/opponents", Map.of("orgName", "   ", "address", "   "), 400), "body");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/opponents", Map.of("orgName", "n".repeat(151)), 400), "orgName");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/opponents", Map.of("address", "a".repeat(256)), 400), "address");
    }

    // Covers FR-CAT-16 / D-P2-10: PATCH — полная замена полей (null очищает).
    @Test
    void patchReplacesFields() {
        JsonBody updated = JsonBody.of(api().withToken(manager())
                .patch("/opponents/1", Map.of("orgName", "Обновлённый"), 200));

        assertThat(updated.longValue("$.id")).isEqualTo(1L);
        assertThat(updated.text("$.orgName")).isEqualTo("Обновлённый");
        assertThat(updated.value("$.address")).as("отсутствующее поле очищается").isNull();
        assertThat(jdbc().queryForObject("SELECT address FROM opponents WHERE id = 1", String.class))
                .isNull();

        Map<String, Object> empty = new HashMap<>();
        empty.put("orgName", null);
        empty.put("address", null);
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/opponents/1", empty, 400), "body");

        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/opponents/1", Map.of("orgName", "n".repeat(151)), 400), "orgName");
    }

    // Covers FR-CAT-16/17: несуществующий конкурент → 404 NOT_FOUND.
    @Test
    void unknownOpponentIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/opponents/999999", Map.of("orgName", "X"), 404), 404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager())
                .delete("/opponents/999999", 404), 404, "NOT_FOUND");
    }

    // Covers FR-CAT-17 / D-P2-07: DELETE → 204, цены удаляются каскадом (409 не продуцируется).
    @Test
    void deleteRemovesOpponentAndPrices() {
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1")).isEqualTo(2L);

        api().withToken(manager()).delete("/opponents/1", 204);

        assertThat(count("SELECT COUNT(*) FROM opponents WHERE id = 1")).isZero();
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1"))
                .as("FK ON DELETE CASCADE").isZero();

        ProblemAssertions.problem(api().withToken(manager()).delete("/opponents/1", 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: CRUD конкурентов — только MANAGER.
    @Test
    void crudIsManagerOnly() {
        Map<String, Object> body = Map.of("orgName", "X");
        String cashier = cashier();
        String client = client();

        ProblemAssertions.problem(api().withToken(cashier).get("/opponents", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier).post("/opponents", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier).patch("/opponents/1", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier).delete("/opponents/1", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client).get("/opponents", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/opponents", body, 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM opponents WHERE id = 1")).isEqualTo(1L);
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