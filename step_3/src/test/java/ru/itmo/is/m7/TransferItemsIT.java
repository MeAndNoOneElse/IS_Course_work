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
 * Covers FR-TRF-4, AC-TRF-2, Module M7 (PLAYBOOK §8.2 Transfers, §9/M7, §6.2).
 */
class TransferItemsIT extends AbstractIntegrationTest {

    // Covers AC-TRF-2: сотрудник точки-отправителя добавляет предмет → 200 + эффект триггера.
    @Test
    void cashierAddsItemFromOwnSpot() {
        long transferId = createTransfer(1L, 2L);

        var response = api().withToken(cashier()).post("/transfers/" + transferId + "/inventory",
                items(2L), 200);

        JsonBody transfer = JsonBody.of(response);
        assertThat(transfer.longValue("$.id")).isEqualTo(transferId);
        assertThat(transfer.text("$.status")).isEqualTo("CREATED");
        assertThat(transfer.maps("$.items")).hasSize(1);
        assertThat(((Number) transfer.maps("$.items").get(0).get("inventoryId")).longValue()).isEqualTo(2L);

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 2", transferId))
                .isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 2")).isEqualTo("in_transfer");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 2")).isZero();
    }

    // Covers AC-TRF-2: предмет не с точки отправителя → 409 INVENTORY_NOT_ON_SPOT.
    @Test
    void itemOnAnotherSpotIsRejected() {
        long transferId = createTransfer(1L, 2L);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers/" + transferId + "/inventory",
                items(3L), 409), 409, "INVENTORY_NOT_ON_SPOT");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", transferId)).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 3")).isEqualTo("booked");
    }

    // Covers AC-TRF-2: перевозка не в CREATED → 409 TRANSFER_INVALID_STATE.
    @Test
    void packedTransferCannotBeModified() {
        long transferId = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + transferId + "/ship", null, 200);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers/" + transferId + "/inventory",
                items(2L), 409), 409, "TRANSFER_INVALID_STATE");

        assertThat(count("SELECT COUNT(*) FROM package WHERE inventoryid = 2")).isZero();
    }

    // Covers §8.3: дубликаты в запросе → 400 (field=inventoryIds).
    @Test
    void duplicateIdsInRequestAreRejected() {
        long transferId = createTransfer(1L, 2L);

        ProblemAssertions.validationError(api().withToken(cashier())
                .post("/transfers/" + transferId + "/inventory", items(2L, 2L), 400), "inventoryIds");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", transferId)).isZero();
    }

    // Covers FR-TRF-4 / OI-9: предмет уже в этой посылке → 400.
    @Test
    void itemAlreadyInThisPackageIsRejected() {
        long transferId = createTransfer(1L, 2L);
        String cashier = cashier();

        api().withToken(cashier).post("/transfers/" + transferId + "/inventory", items(2L), 200);

        ProblemAssertions.validationError(api().withToken(cashier)
                .post("/transfers/" + transferId + "/inventory", items(2L), 400), "inventoryIds");
        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 2", transferId))
                .isEqualTo(1L);
    }

    // Covers FR-TRF-4: предмет уже в другой посылке → 409 INVENTORY_NOT_ON_SPOT.
    @Test
    void itemInAnotherPackageIsRejected() {
        createTransfer(1L, 2L, 5L);
        long secondTransfer = createTransfer(1L, 3L);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers/" + secondTransfer + "/inventory",
                items(5L), 409), 409, "INVENTORY_NOT_ON_SPOT");

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ?", secondTransfer)).isZero();
    }

    // Covers FR-TRF-4: неизвестный предмет/перевозка → 404.
    @Test
    void unknownItemOrTransferIsNotFound() {
        long transferId = createTransfer(1L, 2L);
        String cashier = cashier();

        ProblemAssertions.problem(api().withToken(cashier).post("/transfers/" + transferId + "/inventory",
                items(999_999L)), 404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(cashier).post("/transfers/999999/inventory",
                items(2L), 404), 404, "NOT_FOUND");
    }

    // Covers FR-TRF-4: не-MANAGER может менять только перевозку со своей точкой-отправителем → 403.
    @Test
    void nonSenderEmployeeIsForbidden() {
        long transferId = createTransfer(2L, 1L);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers/" + transferId + "/inventory",
                items(5L), 403), 403, "FORBIDDEN");
    }

    // Covers §6.1: добавление предметов требует аутентификации.
    @Test
    void addItemsRequiresAuthentication() {
        long transferId = createTransfer(1L, 2L);

        ProblemAssertions.problem(api().post("/transfers/" + transferId + "/inventory", items(2L), 401),
                401, "UNAUTHORIZED");
    }

    private static Map<String, Object> items(Long... inventoryIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryIds", List.of(inventoryIds));
        return body;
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