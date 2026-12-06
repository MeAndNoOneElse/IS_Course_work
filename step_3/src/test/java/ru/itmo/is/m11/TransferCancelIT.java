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
 * Covers FR-TRF-8, PLAYBOOK §14.6 (Cancel), §15 M11 (критерий 3), OQ-8, Module M11.
 *
 * <p>Отмена: {@code created|in_transit → cancelled}; все предметы посылки возвращаются на точку
 * отправителя и в {@code available}; строки {@code Package} сохраняются как история; триггер
 * {@code trg_transfer_status_change} на {@code cancelled} не срабатывает (получателю ничего не уезжает).
 */
class TransferCancelIT extends AbstractIntegrationTest {

    // Covers FR-TRF-8: отмена из CREATED возвращает все предметы, Package сохраняется.
    @Test
    void cancelCreatedTransferReturnsAllItems() {
        long transferId = createTransfer(1L, 2L, 5L, 2L);

        var response = api().withToken(manager()).post("/transfers/" + transferId + "/cancel", null, 200);

        JsonBody transfer = JsonBody.of(response);
        assertThat(transfer.longValue("$.id")).isEqualTo(transferId);
        assertThat(transfer.text("$.status")).as("AC-CROSS-4").isEqualTo("CANCELLED");
        assertThat(transfer.maps("$.items")).as("Package сохраняются как история").hasSize(2);

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", transferId))
                .as("строки Package не удалены").isEqualTo(2L);
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5")).isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 2")).isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("available");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 2")).isEqualTo("available");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 2 AND inventoryid IN (2, 5)"))
                .as("получателю ничего не уехало").isZero();
    }

    // Covers FR-TRF-8: отмена из IN_TRANSIT разрешена и возвращает предметы отправителю.
    @Test
    void cancelInTransitTransferReturnsItems() {
        long transferId = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + transferId + "/ship", null, 200);
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("in_transit");

        JsonBody transfer = JsonBody.of(api().withToken(manager())
                .post("/transfers/" + transferId + "/cancel", null, 200));

        assertThat(transfer.text("$.status")).isEqualTo("CANCELLED");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5")).isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 2 AND inventoryid = 5"))
                .as("trg_transfer_status_change не срабатывает для cancelled").isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("available");
    }

    // Covers FR-TRF-8: DELIVERED/CANCELLED нельзя отменить повторно → 409.
    @Test
    void cancelFinishedTransferIsRejected() {
        long delivered = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + delivered + "/ship", null, 200);
        api().withToken(manager()).post("/transfers/" + delivered + "/deliver", null, 200);

        ProblemAssertions.problem(api().withToken(manager())
                .post("/transfers/" + delivered + "/cancel", null, 409), 409, "TRANSFER_INVALID_STATE");
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", delivered)).isEqualTo("delivered");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 2 AND inventoryid = 5"))
                .as("доставленный предмет остаётся у получателя").isEqualTo(1L);

        long cancelled = createTransfer(1L, 3L);
        api().withToken(manager()).post("/transfers/" + cancelled + "/cancel", null, 200);
        ProblemAssertions.problem(api().withToken(manager())
                .post("/transfers/" + cancelled + "/cancel", null, 409), 409, "TRANSFER_INVALID_STATE");
    }

    // Covers FR-TRF-8: пустая посылка тоже отменяется (компенсировать нечего).
    @Test
    void cancelEmptyTransfer() {
        long transferId = createTransfer(1L, 2L);

        JsonBody transfer = JsonBody.of(api().withToken(manager())
                .post("/transfers/" + transferId + "/cancel", null, 200));

        assertThat(transfer.text("$.status")).isEqualTo("CANCELLED");
        assertThat(transfer.list("$.items")).isEmpty();
    }

    // Covers FR-TRF-8: несуществующая перевозка → 404 NOT_FOUND.
    @Test
    void cancelUnknownTransferIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).post("/transfers/999999/cancel", null, 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1 / FR-TRF-8: отмена — только MANAGER.
    @Test
    void cancelIsManagerOnly() {
        long transferId = createTransfer(1L, 2L, 5L);

        ProblemAssertions.problem(api().withToken(cashier())
                .post("/transfers/" + transferId + "/cancel", null, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client())
                .post("/transfers/" + transferId + "/cancel", null, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/transfers/" + transferId + "/cancel", null, 401),
                401, "UNAUTHORIZED");

        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("created");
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

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}