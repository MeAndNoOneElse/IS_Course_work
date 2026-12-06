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
 * Covers FR-CAT-7/8/9, PLAYBOOK §14.4 / §15 M9 (критерии 6–7), OI-P1-11, Module M9.
 *
 * <p>{@code durabilityDays}: {@code null} → {@code Durability = NULL}; {@code 0..36500} →
 * {@code Duration.ofDays(n)}; {@code PATCH} — полная замена, {@code null} очищает значение.
 */
class InventoryTypeCrudIT extends AbstractIntegrationTest {

    // Covers FR-CAT-7: создание типа, round-trip durabilityDays.
    @Test
    void managerCreatesInventoryType() {
        var response = api().withToken(manager()).post("/inventory-types",
                Map.of("name", "Палки", "durabilityDays", 730), 201);

        JsonBody type = JsonBody.of(response);
        long id = type.longValue("$.id");
        assertThat(id).isPositive();
        assertThat(type.text("$.name")).isEqualTo("Палки");
        assertThat(type.intValue("$.durabilityDays")).as("round-trip 730").isEqualTo(730);
        assertThat(jdbc().queryForObject(
                "SELECT durability = INTERVAL '730 days' FROM inventorytype WHERE id = ?", Boolean.class, id))
                .isTrue();
    }

    // Covers FR-CAT-7: durabilityDays = null → Durability = NULL.
    @Test
    void durabilityIsOptional() {
        JsonBody type = JsonBody.of(api().withToken(manager()).post("/inventory-types",
                Map.of("name", "Без срока"), 201));

        assertThat(type.value("$.durabilityDays")).isNull();
        assertThat(jdbc().queryForObject(
                "SELECT durability IS NULL FROM inventorytype WHERE id = ?", Boolean.class, type.longValue("$.id")))
                .isTrue();
    }

    // Covers FR-CAT-7: durabilityDays = 0 допустим.
    @Test
    void zeroDurabilityIsAllowed() {
        JsonBody type = JsonBody.of(api().withToken(manager()).post("/inventory-types",
                Map.of("name", "Нулевой", "durabilityDays", 0), 201));

        assertThat(type.intValue("$.durabilityDays")).isZero();
    }

    // Covers FR-CAT-7 / P1-04: @Valid на InventoryTypeRequest → 400 + errors[].
    @Test
    void createValidation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of("name", ""), 400), "name");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of("name", "   "), 400), "name");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of("name", "n".repeat(51)), 400), "name");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of("name", "Тип", "durabilityDays", -1), 400), "durabilityDays");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of("name", "Тип", "durabilityDays", 36_501), 400),
                "durabilityDays");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/inventory-types", Map.of(), 400), "name");
    }

    // Covers FR-CAT-8: PATCH обновляет name и durabilityDays.
    @Test
    void managerUpdatesInventoryType() {
        JsonBody type = JsonBody.of(api().withToken(manager()).patch("/inventory-types/3",
                Map.of("name", "Шлем обновлённый", "durabilityDays", 1095), 200));

        assertThat(type.longValue("$.id")).isEqualTo(3L);
        assertThat(type.text("$.name")).isEqualTo("Шлем обновлённый");
        assertThat(type.intValue("$.durabilityDays")).isEqualTo(1095);
        assertThat(text("SELECT name FROM inventorytype WHERE id = 3")).isEqualTo("Шлем обновлённый");
        assertThat(jdbc().queryForObject(
                "SELECT durability = INTERVAL '1095 days' FROM inventorytype WHERE id = 3", Boolean.class))
                .isTrue();
    }

    // Covers OI-P1-11: PATCH с durabilityDays=null очищает Durability.
    @Test
    void patchWithNullDurabilityClearsIt() {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Шлем защитный");
        body.put("durabilityDays", null);

        JsonBody type = JsonBody.of(api().withToken(manager()).patch("/inventory-types/3", body, 200));

        assertThat(type.value("$.durabilityDays")).as("durabilityDays = null").isNull();
        assertThat(jdbc().queryForObject(
                "SELECT durability IS NULL FROM inventorytype WHERE id = 3", Boolean.class))
                .as("OI-P1-11: null очищает Durability")
                .isTrue();
    }

    // Covers FR-CAT-8: 404 и 400.
    @Test
    void updateInventoryTypeErrors() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/inventory-types/999999", Map.of("name", "Тип"), 404), 404, "NOT_FOUND");
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/inventory-types/3", Map.of("name", ""), 400), "name");
    }

    // Covers FR-CAT-9: удаление неиспользуемого типа → 204.
    @Test
    void deleteUnusedType() {
        api().withToken(manager()).delete("/inventory-types/3", 204);

        assertThat(count("SELECT COUNT(*) FROM inventorytype WHERE id = 3")).isZero();
    }

    // Covers FR-CAT-9 / OI-P1-1: тип, на который ссылается Inventory, → 409 ENTITY_IN_USE.
    @Test
    void deleteTypeInUseIsConflict() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/inventory-types/1", 409),
                409, "ENTITY_IN_USE");
        ProblemAssertions.problem(api().withToken(manager()).delete("/inventory-types/2", 409),
                409, "ENTITY_IN_USE");

        assertThat(count("SELECT COUNT(*) FROM inventorytype WHERE id = 1")).isEqualTo(1L);
    }

    // Covers FR-CAT-9: несуществующий тип → 404.
    @Test
    void deleteUnknownTypeIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/inventory-types/999999", 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: CRUD типов — только MANAGER.
    @Test
    void crudIsManagerOnly() {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Тип");

        ProblemAssertions.problem(api().withToken(cashier()).post("/inventory-types", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier()).patch("/inventory-types/3", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier()).delete("/inventory-types/3", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/inventory-types", body, 401), 401, "UNAUTHORIZED");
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

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}