package ru.itmo.is.m11;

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
 * Covers FR-TRF-7, PLAYBOOK §14.6 (Remove item), §15 M11 (критерий 2), Module M11.
 *
 * <p>Компенсация §6.3 п.3: строка {@code Package} удаляется, предмет возвращается в
 * {@code InStock(sender)} и переводится в {@code available} (BookingPercent/Condition не меняются).
 */
class TransferRemoveItemIT extends AbstractIntegrationTest {

    // Covers FR-TRF-7: сотрудник точки-отправителя снимает предмет из посылки.
    @Test
    void employeeRemovesItemFromCreatedTransfer() {
        long transferId = createTransfer(1L, 2L, 5L);

        var response = api().withToken(cashier())
                .delete("/transfers/" + transferId + "/inventory/5", 200);

        JsonBody transfer = JsonBody.of(response);
        assertThat(transfer.longValue("$.id")).isEqualTo(transferId);
        assertThat(transfer.text("$.status")).isEqualTo("CREATED");
        assertThat(transfer.maps("$.items")).as("предмет убран из посылки").isEmpty();

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 5", transferId))
                .as("строка Package удалена").isZero();
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5"))
                .as("предмет снова на точке-отправителе").isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("available");
        assertThat(((Number) jdbc().queryForObject(
                "SELECT bookingpercent FROM inventory WHERE id = 5", Float.class)).doubleValue())
                .as("BookingPercent не меняется").isEqualTo(5.0);
        assertThat(text("SELECT condition::text FROM inventory WHERE id = 5")).isEqualTo("good");
    }

    // Covers FR-TRF-7: менеджер снимает предмет из чужой для него посылки.
    @Test
    void managerCanRemoveAnyItem() {
        long transferId = createTransfer(1L, 2L, 2L);

        api().withToken(manager()).delete("/transfers/" + transferId + "/inventory/2", 200);

        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 2")).isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 2")).isEqualTo("available");
    }

    // Covers FR-TRF-7: порядок проверок — 404 transfer, 409 по статусу, 404 по строке Package.
    @Test
    void removeItemErrors() {
        long transferId = createTransfer(1L, 2L, 5L);

        ProblemAssertions.problem(api().withToken(manager())
                .delete("/transfers/999999/inventory/5", 404), 404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager())
                .delete("/transfers/" + transferId + "/inventory/2", 404), 404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager())
                .delete("/transfers/" + transferId + "/inventory/999999", 404), 404, "NOT_FOUND");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", transferId))
                .as("ничего не удалено").isEqualTo(1L);
    }

    // Covers FR-TRF-7: статус уже не CREATED → 409 TRANSFER_INVALID_STATE.
    @Test
    void removeFromShippedTransferIsRejected() {
        long transferId = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + transferId + "/ship", null, 200);

        ProblemAssertions.problem(api().withToken(manager())
                .delete("/transfers/" + transferId + "/inventory/5", 409), 409, "TRANSFER_INVALID_STATE");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 5", transferId))
                .isEqualTo(1L);
    }

    // Covers FR-TRF-7: не-MANAGER вне точки-отправителя → 403.
    @Test
    void nonSenderEmployeeIsForbidden() {
        long transferId = createTransfer(2L, 1L, 3L);

        ProblemAssertions.problem(api().withToken(cashier())
                .delete("/transfers/" + transferId + "/inventory/3", 403), 403, "FORBIDDEN");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 3", transferId))
                .isEqualTo(1L);
    }

    // Covers §6.1: снятие предмета требует аутентификации.
    @Test
    void removeRequiresAuthentication() {
        long transferId = createTransfer(1L, 2L, 5L);

        ProblemAssertions.problem(api().delete("/transfers/" + transferId + "/inventory/5", 401),
                401, "UNAUTHORIZED");
    }

    private long createTransfer(long senderSpotId, long recipientSpotId, Long... inventoryIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("senderSpotId", senderSpotId);
        body.put("recipientSpotId", recipientSpotId);
        body.put("price", 1000.0);
        if (inventoryIds != null && inventoryIds.length > 0) {
            body.put("inventoryIds", List.of(inventoryIds));
        }
        return JsonBody.of(api().withToken(manager()).post("/transfers", body, 201)).longValue("$.id");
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