package ru.itmo.is.m7;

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
 * Covers FR-TRF-5, FR-TRF-6, AC-TRF-3, OQ-8, Module M7 (PLAYBOOK §8.2 Transfers, §9/M7, §6.2).
 *
 * <p>{@code ship}: {@code CREATED → IN_TRANSIT}, пустая посылка → 409. {@code deliver}:
 * {@code IN_TRANSIT → DELIVERED}; триггер {@code trg_transfer_status_change} переносит предметы
 * в {@code InStock} получателя и ставит {@code available}.
 */
class TransferFlowIT extends AbstractIntegrationTest {

    // Covers AC-TRF-3: ship переводит CREATED → IN_TRANSIT, повтор → 409.
    @Test
    void shipMovesTransferToInTransit() {
        long transferId = createTransfer(1L, 2L, 5L);
        String manager = manager();

        JsonBody shipped = JsonBody.of(api().withToken(manager)
                .post("/transfers/" + transferId + "/ship", null, 200));
        assertThat(shipped.text("$.status")).as("AC-CROSS-4").isEqualTo("IN_TRANSIT");
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("in_transit");

        ProblemAssertions.problem(api().withToken(manager).post("/transfers/" + transferId + "/ship", null, 409),
                409, "TRANSFER_INVALID_STATE");
    }

    // Covers AC-TRF-3 / OQ-8: пустую посылку отправить нельзя.
    @Test
    void emptyPackageCannotBeShipped() {
        long transferId = createTransfer(1L, 2L);

        ProblemAssertions.problem(api().withToken(manager()).post("/transfers/" + transferId + "/ship", null, 409),
                409, "TRANSFER_INVALID_STATE");
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("created");
    }

    // Covers AC-TRF-3: deliver только из IN_TRANSIT, триггер переносит предмет на точку получателя.
    @Test
    void deliverMovesItemsToRecipientSpot() {
        long transferId = createTransfer(1L, 2L, 5L);
        String manager = manager();

        ProblemAssertions.problem(api().withToken(manager).post("/transfers/" + transferId + "/deliver", null, 409),
                409, "TRANSFER_INVALID_STATE");

        api().withToken(manager).post("/transfers/" + transferId + "/ship", null, 200);

        JsonBody delivered = JsonBody.of(api().withToken(manager)
                .post("/transfers/" + transferId + "/deliver", null, 200));
        assertThat(delivered.text("$.status")).isEqualTo("DELIVERED");
        assertThat(delivered.maps("$.items")).hasSize(1);

        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 2 AND inventoryid = 5"))
                .as("AC-TRF-3: предмет появился на точке получателя")
                .isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5"))
                .as("с точки отправителя снят")
                .isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-TRF-3: State = available")
                .isEqualTo("available");
        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", transferId))
                .as("история посылки сохраняется")
                .isEqualTo(1L);

        ProblemAssertions.problem(api().withToken(manager)
                .post("/transfers/" + transferId + "/deliver", null, 409), 409, "TRANSFER_INVALID_STATE");
    }

    // Covers FR-TRF-5: ship доступен только точке-отправителю (не-MANAGER) → 403.
    @Test
    void nonSenderCannotShip() {
        long transferId = createTransfer(2L, 1L, 3L);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers/" + transferId + "/ship", null, 403),
                403, "FORBIDDEN");
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("created");
    }

    // Covers FR-TRF-6: deliver доступен только точке-получателю (не-MANAGER) → 403.
    @Test
    void nonRecipientCannotDeliver() {
        long transferId = createTransfer(1L, 2L, 5L);
        String manager = manager();
        String cashier = cashier();
        api().withToken(manager).post("/transfers/" + transferId + "/ship", null, 200);

        ProblemAssertions.problem(api().withToken(cashier)
                .post("/transfers/" + transferId + "/deliver", null, 403), 403, "FORBIDDEN");
        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transferId)).isEqualTo("in_transit");
    }

    // Covers FR-TRF-5/6: несуществующая перевозка → 404 NOT_FOUND.
    @Test
    void unknownTransferIsNotFound() {
        String manager = manager();

        ProblemAssertions.problem(api().withToken(manager).post("/transfers/999999/ship", null, 404),
                404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager).post("/transfers/999999/deliver", null, 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: ship/deliver требуют аутентификации.
    @Test
    void flowRequiresAuthentication() {
        long transferId = createTransfer(1L, 2L, 5L);

        ProblemAssertions.problem(api().post("/transfers/" + transferId + "/ship", null, 401),
                401, "UNAUTHORIZED");
        ProblemAssertions.problem(api().post("/transfers/" + transferId + "/deliver", null, 401),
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