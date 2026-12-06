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
 * Covers FR-CAT-3/4/5, PLAYBOOK §14.4 / §15 M9 (критерии 6–7), OQ-9, OI-P1-1/OI-P1-13, Module M9.
 *
 * <p>{@code DELETE /spots/{id}} блокируется при {@code InStock}/{@code Rent}/{@code Transfer}/
 * {@code Pricing} → {@code 409 ENTITY_IN_USE}; {@code Employee.RentalSpot} и
 * {@code DemandForecast} не блокируют.
 */
class SpotCrudIT extends AbstractIntegrationTest {

    // Covers FR-CAT-3: создание точки → 201.
    @Test
    void managerCreatesSpot() {
        var response = api().withToken(manager()).post("/spots", Map.of("address", "ул. Новая, 1"), 201);

        JsonBody spot = JsonBody.of(response);
        assertThat(spot.longValue("$.id")).isPositive();
        assertThat(spot.text("$.address")).isEqualTo("ул. Новая, 1");
        assertThat(text("SELECT address FROM rentalspot WHERE id = ?", spot.longValue("$.id")))
                .isEqualTo("ул. Новая, 1");
    }

    // Covers OI-P1-13: адрес триммится.
    @Test
    void addressIsTrimmed() {
        JsonBody spot = JsonBody.of(api().withToken(manager())
                .post("/spots", Map.of("address", "   ул. Пробная, 9   "), 201));

        assertThat(spot.text("$.address")).isEqualTo("ул. Пробная, 9");
    }

    // Covers FR-CAT-3 / P1-04: @Valid на SpotRequest → 400 + errors[].
    @Test
    void createSpotValidation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/spots", Map.of("address", ""), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/spots", Map.of("address", "   "), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/spots", Map.of("address", "a".repeat(256)), 400), "address");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/spots", Map.of(), 400), "address");
    }

    // Covers FR-CAT-4: обновление адреса.
    @Test
    void managerUpdatesSpot() {
        JsonBody spot = JsonBody.of(api().withToken(manager())
                .patch("/spots/3", Map.of("address", "ул. Обновлённая, 3"), 200));

        assertThat(spot.longValue("$.id")).isEqualTo(3L);
        assertThat(spot.text("$.address")).isEqualTo("ул. Обновлённая, 3");
        assertThat(text("SELECT address FROM rentalspot WHERE id = 3")).isEqualTo("ул. Обновлённая, 3");
    }

    // Covers FR-CAT-4: 404 и 400.
    @Test
    void updateSpotErrors() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/spots/999999", Map.of("address", "ул. Новая, 2"), 404), 404, "NOT_FOUND");
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/spots/3", Map.of("address", ""), 400), "address");
    }

    // Covers FR-CAT-5: удаление свободной точки → 204.
    @Test
    void deleteFreeSpot() {
        var response = api().withToken(manager()).delete("/spots/3", 204);

        assertThat(response.getBody()).isNullOrEmpty();
        assertThat(count("SELECT COUNT(*) FROM rentalspot WHERE id = 3")).isZero();
    }

    // Covers FR-CAT-5 / OQ-9 / OI-P1-1: занятая точка → 409 ENTITY_IN_USE.
    @Test
    void deleteSpotInUseIsConflict() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/spots/1", 409), 409, "ENTITY_IN_USE");
        ProblemAssertions.problem(api().withToken(manager()).delete("/spots/2", 409), 409, "ENTITY_IN_USE");

        assertThat(count("SELECT COUNT(*) FROM rentalspot WHERE id = 1")).isEqualTo(1L);
    }

    // Covers FR-CAT-5: перевозка с точкой в роли отправителя тоже блокирует удаление.
    @Test
    void deleteSpotReferencedByTransferIsConflict() {
        api().withToken(manager()).post("/transfers",
                Map.of("senderSpotId", 3L, "recipientSpotId", 1L, "price", 100.0), 201);

        ProblemAssertions.problem(api().withToken(manager()).delete("/spots/3", 409), 409, "ENTITY_IN_USE");
    }

    // Covers FR-CAT-5: несуществующая точка → 404.
    @Test
    void deleteUnknownSpotIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/spots/999999", 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: CRUD точек — только MANAGER.
    @Test
    void crudIsManagerOnly() {
        Map<String, Object> body = new HashMap<>();
        body.put("address", "ул. Чужая, 1");

        ProblemAssertions.problem(api().withToken(cashier()).post("/spots", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post("/spots", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier()).patch("/spots/3", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier()).delete("/spots/3", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/spots", body, 401), 401, "UNAUTHORIZED");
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