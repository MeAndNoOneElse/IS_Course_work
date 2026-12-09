package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-REP-3, AC-REP-2, AC-REP-3, C-07/§8.3 (presence-aware DTO), Module M6.
 *
 * <p>{@code PATCH /repair-requests/{id}}: отсутствие поля не меняет значение, явный {@code null}
 * для {@code price}/{@code status} → 400, для {@code repairCenterId} — очистка. Переходы:
 * {@code PENDING→IN_PROGRESS→COMPLETED} (только через {@code /complete}) либо {@code →CANCELLED}.
 */
class RepairUpdateIT extends AbstractIntegrationTest {

    // Covers AC-REP-2: price + IN_PROGRESS, Inventory.State = in_repair.
    @Test
    void updatePriceAndMoveToInProgress() {
        var response = api().withToken(manager()).patch("/repair-requests/1",
                Map.of("price", 3000.0, "status", "IN_PROGRESS"), 200);

        JsonBody request = JsonBody.of(response);
        assertThat(request.doubleValue("$.price")).isEqualTo(3000.0);
        assertThat(request.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"price\"\\s*:\\s*3000\\.00(?![0-9])");
        assertThat(request.text("$.status")).as("AC-CROSS-4").isEqualTo("IN_PROGRESS");

        assertThat(((Number) jdbc().queryForObject(
                "SELECT price FROM repairrequest WHERE id = 1", Float.class)).doubleValue()).isEqualTo(3000.0);
        assertThat(text("SELECT status::text FROM repairrequest WHERE id = 1")).isEqualTo("in_progress");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 4"))
                .as("AC-REP-2: IN_PROGRESS ставит Inventory.State = in_repair")
                .isEqualTo("in_repair");
    }

    // Covers OQ-8: отмена из PENDING не меняет инвентарь.
    @Test
    void cancelFromPendingKeepsInventoryUnchanged() {
        JsonBody request = JsonBody.of(api().withToken(manager()).patch("/repair-requests/1",
                Map.of("status", "CANCELLED"), 200));

        assertThat(request.text("$.status")).isEqualTo("CANCELLED");
        assertThat(text("SELECT status::text FROM repairrequest WHERE id = 1")).isEqualTo("cancelled");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 4"))
                .as("отмена ремонта не меняет Inventory")
                .isEqualTo("needs_repair");
    }

    // Covers OQ-8: IN_PROGRESS → CANCELLED разрешён.
    @Test
    void cancelFromInProgressIsAllowed() {
        String manager = manager();
        api().withToken(manager).patch("/repair-requests/1", Map.of("status", "IN_PROGRESS"), 200);

        JsonBody request = JsonBody.of(api().withToken(manager)
                .patch("/repair-requests/1", Map.of("status", "CANCELLED"), 200));

        assertThat(request.text("$.status")).isEqualTo("CANCELLED");
    }

    // Covers AC-REP-3: COMPLETED только через /complete → PATCH даёт 409.
    @Test
    void completedViaPatchIsRejected() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/repair-requests/1", Map.of("status", "COMPLETED"), 409), 409, "REPAIR_INVALID_STATE");

        assertThat(text("SELECT status::text FROM repairrequest WHERE id = 1")).isEqualTo("pending");
    }

    // Covers C-07/OI-8: повтор того же статуса — недопустимый переход → 409.
    @Test
    void sameStatusTransitionIsRejected() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/repair-requests/1", Map.of("status", "PENDING"), 409), 409, "REPAIR_INVALID_STATE");
    }

    // Covers §8.3: пустое тело → 400 VALIDATION_ERROR (field=body).
    @Test
    void emptyBodyIsRejected() {
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/repair-requests/1", Map.of(), 400), "body");
    }

    // Covers §8.3: явный null для price/status → 400 (отличается от отсутствия поля).
    @Test
    void explicitNullsAreRejected() {
        String manager = manager();

        Map<String, Object> nullPrice = new HashMap<>();
        nullPrice.put("price", null);
        ProblemAssertions.validationError(api().withToken(manager).patch("/repair-requests/1", nullPrice, 400),
                "price");

        Map<String, Object> nullStatus = new HashMap<>();
        nullStatus.put("status", null);
        ProblemAssertions.validationError(api().withToken(manager).patch("/repair-requests/1", nullStatus, 400),
                "status");
    }

    // Covers §8.3: repairCenterId — absent = не менять, null = очистить.
    @Test
    void repairCenterIdPresenceSemantics() {
        String manager = manager();

        JsonBody unchanged = JsonBody.of(api().withToken(manager)
                .patch("/repair-requests/1", Map.of("price", 1000.0), 200));
        assertThat(unchanged.longValue("$.repairCenterId"))
                .as("отсутствие поля не меняет RepairCenterID")
                .isEqualTo(1L);
        assertThat(unchanged.text("$.repairCenterAddress")).isEqualTo("Промзона, ангар 4");

        Map<String, Object> clear = new HashMap<>();
        clear.put("repairCenterId", null);
        JsonBody cleared = JsonBody.of(api().withToken(manager).patch("/repair-requests/1", clear, 200));

        assertThat(cleared.value("$.repairCenterId")).as("явный null очищает RepairCenterID").isNull();
        assertThat(cleared.value("$.repairCenterAddress")).isNull();
        assertThat(jdbc().queryForObject(
                "SELECT repaircenterid FROM repairrequest WHERE id = 1", Long.class)).isNull();
    }

    // Covers §8.3: repairCenterId должен существовать → 400 (field=repairCenterId).
    @Test
    void unknownRepairCenterIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/repair-requests/1", Map.of("repairCenterId", 999999), 400), "repairCenterId");
    }

    // Covers §8.3: price < 0 → 400 (field=price).
    @Test
    void negativePriceIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager())
                .patch("/repair-requests/1", Map.of("price", -1.0), 400), "price");
    }

    // Covers FR-REP-3: заявка вне своей точки → 403.
    @Test
    void updateOutsideOwnSpotIsForbidden() {
        ProblemAssertions.problem(api().withToken(cashier())
                .patch("/repair-requests/1", Map.of("price", 100.0), 403), 403, "FORBIDDEN");
    }

    // Covers FR-REP-3: несуществующая заявка → 404.
    @Test
    void unknownRequestIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager())
                .patch("/repair-requests/999999", Map.of("price", 100.0), 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: PATCH требует аутентификации.
    @Test
    void updateRequiresAuthentication() {
        ProblemAssertions.problem(api().patch("/repair-requests/1", Map.of("price", 100.0), 401),
                401, "UNAUTHORIZED");
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}