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
 * Covers FR-TRF-2, Module M7 (PLAYBOOK §8.2 Transfers, §8.4).
 */
class TransferGetIT extends AbstractIntegrationTest {

    // Covers FR-TRF-2: карточка перевозки с посылкой.
    @Test
    void managerReadsTransferWithItems() {
        long transferId = createTransfer(1L, 2L, 5L);

        JsonBody transfer = api().withToken(manager()).getJson("/transfers/" + transferId, 200);

        assertThat(transfer.longValue("$.id")).isEqualTo(transferId);
        assertThat(transfer.longValue("$.senderSpotId")).isEqualTo(1L);
        assertThat(transfer.text("$.senderAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(transfer.longValue("$.recipientSpotId")).isEqualTo(2L);
        assertThat(transfer.text("$.recipientAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(transfer.text("$.status")).isEqualTo("CREATED");
        assertThat(transfer.doubleValue("$.price")).isEqualTo(1000.0);

        List<Map<String, Object>> items = transfer.maps("$.items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0).keySet()).containsExactlyInAnyOrder("inventoryId", "typeName", "size");
        assertThat(((Number) items.get(0).get("inventoryId")).longValue()).isEqualTo(5L);
        assertThat(items.get(0).get("typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(((Number) items.get(0).get("size")).doubleValue()).isEqualTo(155.0);
    }

    // Covers FR-TRF-2: сотрудник-отправитель видит перевозку, посторонний — 403.
    @Test
    void employeeAccessIsLimitedToHisSpots() {
        long senderIsSpotOne = createTransfer(1L, 2L);
        long unrelated = createTransfer(3L, 2L);

        JsonBody own = api().withToken(cashier()).getJson("/transfers/" + senderIsSpotOne, 200);
        assertThat(own.longValue("$.id")).isEqualTo(senderIsSpotOne);
        assertThat(own.list("$.items")).isEmpty();

        ProblemAssertions.problem(api().withToken(cashier()).get("/transfers/" + unrelated, 403),
                403, "FORBIDDEN");
    }

    // Covers FR-TRF-2: несуществующая перевозка → 404 NOT_FOUND.
    @Test
    void unknownTransferIsNotFound() {
        var response = api().withToken(manager()).get("/transfers/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/transfers/999999");
    }

    // Covers §6.1: карточка перевозки требует аутентификации.
    @Test
    void readingRequiresAuthentication() {
        long transferId = createTransfer(1L, 2L);

        ProblemAssertions.problem(api().get("/transfers/" + transferId, 401), 401, "UNAUTHORIZED");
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

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}