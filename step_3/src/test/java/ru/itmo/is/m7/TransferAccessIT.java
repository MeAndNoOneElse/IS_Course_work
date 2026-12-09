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
 * Covers AC-TRF-4, OQ-11, Module M7 (PLAYBOOK §8.2 Transfers, §9/M7).
 *
 * <p>Третья точка {@code rentalspot 3} берётся из {@code db/reset.sql}; сотрудник на точке 3
 * создаётся через SQL с тем же BCrypt-хэшем, что и демо-учётки ({@code Password1!}).
 */
class TransferAccessIT extends AbstractIntegrationTest {

    private static final String BCRYPT = "$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK";

    // Covers AC-TRF-4: перевозка 1→2 не видна сотруднику точки 3, карточка → 403.
    @Test
    void thirdSpotEmployeeCannotSeeForeignTransfer() {
        long transferOneToTwo = createTransfer(1L, 2L);
        long transferOneToThree = createTransfer(1L, 3L);
        String spotThree = spotThreeEmployeeToken();

        JsonBody list = api().withToken(spotThree).getJson("/transfers?size=100", 200);
        assertThat(ids(list)).as("точка 3 — только получатель перевозки 1→3")
                .containsExactly(transferOneToThree)
                .doesNotContain(transferOneToTwo);

        ProblemAssertions.problem(api().withToken(spotThree).get("/transfers/" + transferOneToTwo, 403),
                403, "FORBIDDEN");
        assertThat(api().withToken(spotThree).getJson("/transfers/" + transferOneToThree, 200)
                .longValue("$.id")).isEqualTo(transferOneToThree);

        assertThat(ids(api().withToken(manager()).getJson("/transfers?size=100", 200)))
                .as("MANAGER видит обе")
                .containsExactlyInAnyOrder(transferOneToTwo, transferOneToThree);
    }

    // Covers AC-TRF-4: точка 3 может отправлять (ship) свою перевозку.
    @Test
    void thirdSpotEmployeeCanShipOwnTransfer() {
        long spotThreeItem = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 195.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (3, ?)", spotThreeItem);

        long transfer = createTransfer(3L, 1L, spotThreeItem);
        String spotThree = spotThreeEmployeeToken();

        JsonBody shipped = JsonBody.of(api().withToken(spotThree).post("/transfers/" + transfer + "/ship", null, 200));

        assertThat(shipped.text("$.status")).isEqualTo("IN_TRANSIT");
        assertThat(shipped.longValue("$.senderSpotId")).isEqualTo(3L);
    }

    private String spotThreeEmployeeToken() {
        jdbc().update("INSERT INTO employee (name, position, rentalspot, email, passwordhash) "
                + "VALUES ('Сотрудник Точки 3', 'cashier', 3, 'spot3@example.com', ?)", BCRYPT);

        return api().login("spot3@example.com", TestTokens.PASSWORD);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(transfer -> ((Number) transfer.get("id")).longValue())
                .toList();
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

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}