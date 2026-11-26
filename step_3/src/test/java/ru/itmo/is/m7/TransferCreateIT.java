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
 * Covers FR-TRF-3, AC-TRF-1, OQ-8, Module M7 (PLAYBOOK §8.2 Transfers, §8.3, §9/M7, §6.2).
 */
class TransferCreateIT extends AbstractIntegrationTest {

    // Covers AC-TRF-1: 201, status CREATED, адреса точек, price scale 2, пустая посылка.
    @Test
    void managerCreatesEmptyTransfer() {
        var response = api().withToken(manager()).post("/transfers", body(1L, 2L, 5000.0), 201);

        JsonBody transfer = JsonBody.of(response);
        assertThat(transfer.longValue("$.id")).isPositive();
        assertThat(transfer.longValue("$.senderSpotId")).isEqualTo(1L);
        assertThat(transfer.text("$.senderAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(transfer.longValue("$.recipientSpotId")).isEqualTo(2L);
        assertThat(transfer.text("$.recipientAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(transfer.text("$.status")).as("AC-CROSS-4").isEqualTo("CREATED");
        assertThat(transfer.doubleValue("$.price")).isEqualTo(5000.0);
        assertThat(transfer.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"price\"\\s*:\\s*5000\\.00(?![0-9])");
        assertThat(transfer.list("$.items")).as("AC-TRF-1: items = []").isEmpty();

        assertThat(text("SELECT status::text FROM transfer WHERE id = ?", transfer.longValue("$.id")))
                .isEqualTo("created");
    }

    // Covers AC-TRF-1: inventoryIds упаковываются сразу (Package + триггер trg_package_add_item).
    @Test
    void managerCreatesTransferWithItems() {
        JsonBody transfer = JsonBody.of(api().withToken(manager())
                .post("/transfers", body(1L, 2L, 5000.0, 5L), 201));

        long transferId = transfer.longValue("$.id");
        List<Map<String, Object>> items = transfer.maps("$.items");
        assertThat(items).hasSize(1);
        assertThat(((Number) items.get(0).get("inventoryId")).longValue()).isEqualTo(5L);
        assertThat(items.get(0).get("typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(((Number) items.get(0).get("size")).doubleValue()).isEqualTo(155.0);

        assertThat(count("SELECT COUNT(*) FROM package WHERE transferid = ? AND inventoryid = 5", transferId))
                .as("AC-TRF-1: строка Package создана")
                .isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-TRF-1: предмет в in_transfer")
                .isEqualTo("in_transfer");
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5"))
                .as("AC-TRF-1: снят с точки отправителя")
                .isZero();
    }

    // Covers §8.3: sender == recipient → 400 VALIDATION_ERROR.
    @Test
    void sameSenderAndRecipientIsRejected() {
        var response = api().withToken(manager()).post("/transfers", body(1L, 1L, 100.0), 400);

        ProblemAssertions.validationError(response);
        assertThat(count("SELECT COUNT(*) FROM transfer")).isZero();
    }

    // Covers FR-TRF-3: несуществующая точка → 400 VALIDATION_ERROR.
    @Test
    void unknownSpotIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/transfers", body(999_999L, 2L, 100.0), 400));
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/transfers", body(1L, 999_999L, 100.0), 400));

        assertThat(count("SELECT COUNT(*) FROM transfer")).isZero();
    }

    // Covers §8.3: price >= 0 → иначе 400 (field=price).
    @Test
    void negativePriceIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager())
                .post("/transfers", body(1L, 2L, -1.0), 400), "price");
    }

    // Covers §8.3: дубликаты в inventoryIds → 400 (field=inventoryIds).
    @Test
    void duplicateInventoryIdsAreRejected() {
        Map<String, Object> body = body(1L, 2L, 100.0, 5L, 5L);

        ProblemAssertions.validationError(api().withToken(manager()).post("/transfers", body, 400),
                "inventoryIds");
        assertThat(count("SELECT COUNT(*) FROM transfer")).isZero();
    }

    // Covers AC-CROSS-6: сбой упаковки откатывает весь запрос (Transfer не создаётся).
    @Test
    void packagingFailureRollsBackWholeRequest() {
        // item 3 числится на точке 2, а отправитель — точка 1
        var response = api().withToken(manager()).post("/transfers", body(1L, 2L, 100.0, 3L), 409);

        ProblemAssertions.problem(response, 409, "INVENTORY_NOT_ON_SPOT");
        assertThat(count("SELECT COUNT(*) FROM transfer"))
                .as("AC-CROSS-6: транзакция откатывается целиком")
                .isZero();
        assertThat(count("SELECT COUNT(*) FROM package")).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 3")).isEqualTo("booked");
    }

    // Covers §6.1: создание перевозки — только MANAGER.
    @Test
    void createRequiresManagerRole() {
        Map<String, Object> body = body(1L, 2L, 100.0);

        ProblemAssertions.problem(api().withToken(cashier()).post("/transfers", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post("/transfers", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/transfers", body, 401), 401, "UNAUTHORIZED");
    }

    private static Map<String, Object> body(long senderSpotId, long recipientSpotId, double price,
                                            Long... inventoryIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("senderSpotId", senderSpotId);
        body.put("recipientSpotId", recipientSpotId);
        body.put("price", price);
        if (inventoryIds != null && inventoryIds.length > 0) {
            body.put("inventoryIds", List.of(inventoryIds));
        }
        return body;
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