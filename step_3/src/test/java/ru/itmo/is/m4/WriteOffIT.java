package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-4, AC-INV-4, OQ-8, Module M4 (PLAYBOOK §8.2 Inventory, §8.3, §9/M4, §6.2).
 *
 * <p>Списание — JPA-вставка {@code WriteOff}; эффект (state {@code written_off}, удаление
 * {@code InStock} и будущих броней) делает триггер {@code trg_process_writeoff}.
 */
class WriteOffIT extends AbstractIntegrationTest {

    // Covers AC-INV-4: 204 + state written_off + удалён InStock + удалена будущая бронь.
    @Test
    void writeOffRemovesPlacementAndFutureBookings() {
        var response = api().withToken(manager())
                .post("/inventory/2/write-off", Map.of("reason", "OVER_WORN", "exploitationDays", 400), 204);

        assertThat(response.getBody()).as("204 без тела").isNullOrEmpty();

        assertThat(text("SELECT state::text FROM inventory WHERE id = 2")).isEqualTo("written_off");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE inventoryid = 2")).isZero();
        assertThat(count("SELECT COUNT(*) FROM booking WHERE inventoryid = 2"))
                .as("триггер удаляет будущие брони предмета")
                .isZero();
        assertThat(count("SELECT COUNT(*) FROM booking WHERE inventoryid = 3"))
                .as("брони других предметов не трогаются")
                .isEqualTo(1L);

        assertThat(count("SELECT COUNT(*) FROM writeoff WHERE inventoryid = 2")).isEqualTo(1L);
        assertThat(text("SELECT reason::text FROM writeoff WHERE inventoryid = 2")).isEqualTo("over_worn");
        assertThat(jdbc().queryForObject(
                "SELECT exploitationduration = INTERVAL '400 days' FROM writeoff WHERE inventoryid = 2",
                Boolean.class))
                .as("exploitationDays=400 → INTERVAL '400 days'")
                .isTrue();
    }

    // Covers FR-INV-4 / §8.3: exploitationDays необязателен → NULL в БД.
    @Test
    void writeOffWithoutExploitationDaysLeavesNull() {
        api().withToken(manager()).post("/inventory/5/write-off",
                Map.of("reason", "BROKEN_BEYOND_REPAIR"), 204);

        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("written_off");
        assertThat(text("SELECT reason::text FROM writeoff WHERE inventoryid = 5"))
                .isEqualTo("broken_beyond_repair");
        assertThat(jdbc().queryForObject(
                "SELECT exploitationduration IS NULL FROM writeoff WHERE inventoryid = 5", Boolean.class))
                .isTrue();
    }

    // Covers FR-INV-4 / OQ-8: предмет в аренде списывать нельзя.
    @Test
    void rentedItemCannotBeWrittenOff() {
        var response = api().withToken(manager()).post("/inventory/1/write-off",
                Map.of("reason", "EXPIRED"), 409);

        ProblemAssertions.problem(response, 409, "INVENTORY_NOT_AVAILABLE");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 1")).isEqualTo("rented");
        assertThat(count("SELECT COUNT(*) FROM writeoff WHERE inventoryid = 1")).isZero();
    }

    // Covers FR-INV-4 / OQ-8: повторное списание → 409 INVENTORY_NOT_AVAILABLE.
    @Test
    void alreadyWrittenOffItemIsRejected() {
        api().withToken(manager()).post("/inventory/2/write-off", Map.of("reason", "LOST"), 204);

        var response = api().withToken(manager()).post("/inventory/2/write-off", Map.of("reason", "LOST"), 409);

        ProblemAssertions.problem(response, 409, "INVENTORY_NOT_AVAILABLE");
        assertThat(count("SELECT COUNT(*) FROM writeoff WHERE inventoryid = 2")).isEqualTo(1L);
    }

    // Covers FR-INV-4: несуществующий предмет → 404 NOT_FOUND.
    @Test
    void unknownItemIsNotFound() {
        var response = api().withToken(manager()).post("/inventory/999999/write-off",
                Map.of("reason", "LOST"), 404);

        ProblemAssertions.problem(response, 404, "NOT_FOUND");
    }

    // Covers FR-INV-4 / §6.1: списание — MANAGER-only.
    @Test
    void writeOffIsManagerOnly() {
        Map<String, Object> body = Map.of("reason", "LOST");

        ProblemAssertions.problem(api().withToken(api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD))
                .post("/inventory/2/write-off", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD))
                .post("/inventory/2/write-off", body, 403), 403, "FORBIDDEN");

        assertThat(text("SELECT state::text FROM inventory WHERE id = 2")).isEqualTo("booked");
    }

    // Covers §8.3/§7.2: неизвестный reason → 400 VALIDATION_ERROR.
    @Test
    void invalidReasonIsValidationError() {
        var response = api().withToken(manager()).post("/inventory/2/write-off", Map.of("reason", "BOGUS"), 400);

        ProblemAssertions.validationError(response);
        assertThat(count("SELECT COUNT(*) FROM writeoff WHERE inventoryid = 2")).isZero();
    }

    // Covers §8.3: reason обязателен.
    @Test
    void missingReasonIsValidationError() {
        var response = api().withToken(manager()).post("/inventory/2/write-off", Map.of(), 400);

        ProblemAssertions.validationError(response, "reason");
    }

    // Covers §8.3: exploitationDays >= 0.
    @Test
    void negativeExploitationDaysIsValidationError() {
        var response = api().withToken(manager()).post("/inventory/2/write-off",
                Map.of("reason", "LOST", "exploitationDays", -1), 400);

        ProblemAssertions.validationError(response, "exploitationDays");
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}