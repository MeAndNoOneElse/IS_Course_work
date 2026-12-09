package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-5, AC-INV-5, OQ-8, Module M4 (PLAYBOOK §8.4, §9/M4, §6.3 п.4/п.6).
 *
 * <p>Заявка создаётся сервисом: {@code Price=0} («цена не оценена»), {@code Status=pending},
 * {@code CreatedAt} — из DEFAULT БД; инвентарь переходит в {@code needs_repair}/{@code damaged}.
 */
class DamageIT extends AbstractIntegrationTest {

    // Covers AC-INV-5: 201 RepairRequest + эффект на Inventory.
    @Test
    void damageCreatesRepairRequest() {
        String cashier = cashier();

        var response = api().withToken(cashier).post("/inventory/5/damage",
                Map.of("description", "Трещина на канте"), 201);

        JsonBody body = JsonBody.of(response);
        assertThat(body.longValue("$.id")).isPositive();
        assertThat(body.longValue("$.inventoryId")).isEqualTo(5L);
        assertThat(body.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(body.doubleValue("$.size")).isEqualTo(155.0);
        assertThat(body.longValue("$.spotId")).isEqualTo(1L);
        assertThat(body.value("$.repairCenterId")).as("RepairCenterID = null").isNull();
        assertThat(body.value("$.repairCenterAddress")).isNull();
        assertThat(body.doubleValue("$.price")).as("AC-INV-5: price = 0").isZero();
        assertThat(body.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"price\"\\s*:\\s*0\\.00(?![0-9])");
        assertThat(body.text("$.status")).as("AC-CROSS-4: UPPERCASE").isEqualTo("PENDING");
        assertThat(body.text("$.description")).isEqualTo("Трещина на канте");
        assertThat(body.text("$.createdAt"))
                .as("AC-INV-5: createdAt заполнен")
                .isNotNull()
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?");
        assertThat(body.text("$.createdAt")).doesNotEndWith("Z");
        assertThat(body.value("$.completedAt")).isNull();

        Map<String, Object> inventory = jdbc().queryForMap(
                "SELECT state::text AS state, condition::text AS condition FROM inventory WHERE id = 5");
        assertThat(inventory.get("state")).isEqualTo("needs_repair");
        assertThat(inventory.get("condition")).isEqualTo("damaged");

        Map<String, Object> request = jdbc().queryForMap(
                "SELECT price, status::text AS status, description, repaircenterid "
                        + "FROM repairrequest WHERE inventoryid = 5");
        assertThat(((Number) request.get("price")).doubleValue()).isZero();
        assertThat(request.get("status")).isEqualTo("pending");
        assertThat(request.get("description")).isEqualTo("Трещина на канте");
        assertThat(request.get("repaircenterid")).isNull();
        assertThat(jdbc().queryForObject(
                "SELECT createdat IS NOT NULL FROM repairrequest WHERE inventoryid = 5", Boolean.class)).isTrue();
    }

    // Covers AC-INV-5: повторная фиксация по тому же предмету → 409 REPAIR_INVALID_STATE.
    @Test
    void repeatedDamageIsRejected() {
        String cashier = cashier();
        api().withToken(cashier).post("/inventory/5/damage", Map.of("description", "Трещина"), 201);

        var response = api().withToken(cashier).post("/inventory/5/damage",
                Map.of("description", "Ещё раз"), 409);

        ProblemAssertions.problem(response, 409, "REPAIR_INVALID_STATE");
        assertThat(count("SELECT COUNT(*) FROM repairrequest WHERE inventoryid = 5")).isEqualTo(1L);
    }

    // Covers FR-INV-5 / OQ-8: у предмета уже есть открытая заявка (inventory 4, repairrequest 1).
    @Test
    void itemWithOpenRequestIsRejected() {
        var response = api().withToken(manager()).post("/inventory/4/damage",
                Map.of("description", "Повторная фиксация"), 409);

        ProblemAssertions.problem(response, 409, "REPAIR_INVALID_STATE");
    }

    // Covers FR-INV-5 / OQ-8: rented-предмет нельзя перевести в ремонт.
    @Test
    void rentedItemIsRejected() {
        var response = api().withToken(manager()).post("/inventory/1/damage",
                Map.of("description", "Царапина"), 409);

        ProblemAssertions.problem(response, 409, "REPAIR_INVALID_STATE");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 1")).isEqualTo("rented");
    }

    // Covers FR-INV-5 / OQ-8: in_transfer и written_off → 409 REPAIR_INVALID_STATE.
    @Test
    void inTransferAndWrittenOffItemsAreRejected() {
        long inTransfer = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 193.0, 'in_transfer', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inTransfer);

        long writtenOff = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 194.0, 'written_off', 'good', 0.0) RETURNING id", Long.class);

        ProblemAssertions.problem(api().withToken(cashier()).post("/inventory/" + inTransfer + "/damage",
                Map.of("description", "В перевозке"), 409), 409, "REPAIR_INVALID_STATE");
        ProblemAssertions.problem(api().withToken(manager()).post("/inventory/" + writtenOff + "/damage",
                Map.of("description", "Списан"), 409), 409, "REPAIR_INVALID_STATE");

        assertThat(text("SELECT state::text FROM inventory WHERE id = ?", inTransfer)).isEqualTo("in_transfer");
        assertThat(text("SELECT state::text FROM inventory WHERE id = ?", writtenOff)).isEqualTo("written_off");
    }

    // Covers REQ A-2: не-менеджер фиксирует повреждение только на своей точке.
    @Test
    void foreignSpotItemIsForbidden() {
        var response = api().withToken(cashier()).post("/inventory/3/damage",
                Map.of("description", "Повреждение"), 403);

        ProblemAssertions.problem(response, 403, "FORBIDDEN");
    }

    // Covers FR-INV-5: несуществующий предмет → 404 NOT_FOUND.
    @Test
    void unknownItemIsNotFound() {
        var response = api().withToken(manager()).post("/inventory/999999/damage",
                Map.of("description", "Повреждение"), 404);

        ProblemAssertions.problem(response, 404, "NOT_FOUND");
    }

    // Covers FR-INV-5: repairCenterId должен существовать → 400 (field=repairCenterId).
    @Test
    void unknownRepairCenterIsValidationError() {
        var response = api().withToken(manager()).post("/inventory/5/damage",
                Map.of("description", "Повреждение", "repairCenterId", 999999), 400);

        ProblemAssertions.validationError(response, "repairCenterId");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("available");
    }

    // Covers §8.3: description обязателен и не может быть пустым.
    @Test
    void blankDescriptionIsValidationError() {
        ProblemAssertions.validationError(api().withToken(cashier())
                .post("/inventory/5/damage", Map.of("description", ""), 400), "description");
        ProblemAssertions.validationError(api().withToken(cashier())
                .post("/inventory/5/damage", Map.of("description", "   "), 400), "description");
    }

    // Covers §8.4: repairCenterAddress заполняется, если заявка привязана к ремонтному пункту.
    @Test
    void damageWithRepairCenterReturnsItsAddress() {
        JsonBody body = api().withToken(cashier()).postJson("/inventory/5/damage",
                Map.of("description", "Сломан крепёж", "repairCenterId", 1), 201);

        assertThat(body.longValue("$.repairCenterId")).isEqualTo(1L);
        assertThat(body.text("$.repairCenterAddress")).isEqualTo("Промзона, ангар 4");
    }

    // Covers §6.1: фиксация повреждения требует аутентификации.
    @Test
    void damageRequiresAuthentication() {
        ProblemAssertions.problem(api().post("/inventory/5/damage",
                Map.of("description", "Повреждение"), 401), 401, "UNAUTHORIZED");
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }
}