package ru.itmo.is.m13;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-7, PLAYBOOK §14.9 (Transfer advice), §15 M13 (критерий 4), OI-P1-7, Module M13.
 *
 * <p>Фикстура P1-6: 12 закупок {@code (type 2, size 170)} на точку 1; прогноз по (2,170):
 * точка 1 — 9, точка 2 — 15 за 3 дня. Дефицит точки 2 покрывается излишком точки 1:
 * {@code amount = min(deficit 15, surplus 3) = 3}; экономика не определена (OI-P1-7) —
 * {@code estimatedTransferCost/expectedRevenue = null}, {@code profitable = amount > 0}.
 */
class AnalyticsTransferAdviceIT extends AbstractIntegrationTest {

    private static final String ADVICE = "/analytics/transfer-advice";

    // Covers §14.9: совет излишек→дефицит, amount = min(deficit, surplus).
    @Test
    void advisesTransferFromSurplusToDeficit() {
        purchaseMany(12);

        JsonBody body = adviceBody("?horizonDays=3");
        List<Map<String, Object>> rows = body.maps("$");

        assertThat(rows).as("единственный дефицит покрывается излишком").hasSize(1);
        Map<String, Object> row = rows.get(0);
        assertThat(row.keySet()).contains("senderSpotId", "recipientSpotId", "typeId", "typeName",
                "size", "amount", "estimatedTransferCost", "expectedRevenue", "profitable", "reason");
        assertThat(((Number) row.get("senderSpotId")).longValue()).isEqualTo(1L);
        assertThat(((Number) row.get("recipientSpotId")).longValue()).isEqualTo(2L);
        assertThat(((Number) row.get("typeId")).longValue()).isEqualTo(2L);
        assertThat(row.get("typeName")).isEqualTo("Лыжи горные");
        assertThat(((Number) row.get("size")).doubleValue()).isEqualTo(170.0);
        assertThat(((Number) row.get("amount")).longValue())
                .as("min(15, 12 - 9 = 3)").isEqualTo(3L);
        assertThat(row.get("estimatedTransferCost")).as("OI-P1-7: экономика не определена").isNull();
        assertThat(row.get("expectedRevenue")).isNull();
        assertThat(row.get("profitable")).isEqualTo(Boolean.TRUE);
        assertThat(String.valueOf(row.get("reason"))).isNotBlank();

        assertThat(body.raw())
                .contains("\"estimatedTransferCost\":null")
                .contains("\"expectedRevenue\":null");
    }

    // Covers §14.9: default horizonDays = 3.
    @Test
    void defaultHorizonIsThreeDays() {
        purchaseMany(12);

        assertThat(adviceBody("").maps("$")).hasSize(1);
        assertThat(((Number) adviceRow("", 2L, 170.0).get("amount")).longValue()).isEqualTo(3L);
    }

    // Covers §14.9: окно [today, today+horizonDays] меняет спрос и величину совета.
    @Test
    void horizonChangesDemandWindow() {
        purchaseMany(12);

        // horizonDays=1: спрос (2,170) spot1 = 3, spot2 = 6; излишек 9, дефицит 6 → amount 6
        assertThat(((Number) adviceRow("?horizonDays=1", 2L, 170.0).get("amount")).longValue())
                .as("однодневное окно").isEqualTo(6L);

        // horizonDays=30 включает все строки прогноза → как при 3 днях
        assertThat(((Number) adviceRow("?horizonDays=30", 2L, 170.0).get("amount")).longValue())
                .isEqualTo(3L);
    }

    // Covers §14.9: horizonDays вне 1..30 → 400 VALIDATION_ERROR (field=horizonDays).
    @Test
    void horizonBoundsAreValidated() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get(ADVICE + "?horizonDays=0", 400),
                "horizonDays");
        ProblemAssertions.validationError(api().withToken(manager).get(ADVICE + "?horizonDays=31", 400),
                "horizonDays");

        assertThat(api().withToken(manager).get(ADVICE + "?horizonDays=1", 200).getStatusCode().value())
                .isEqualTo(200);
        assertThat(api().withToken(manager).get(ADVICE + "?horizonDays=30", 200).getStatusCode().value())
                .isEqualTo(200);
    }

    // Covers §14.9: без излишков советов нет (пустой массив, не 404).
    @Test
    void noAdviceWithoutSurplus() {
        assertThat(adviceBody("").maps("$")).isEmpty();
    }

    // Covers §6.1 / §14.9: советы доступны только MANAGER.
    @Test
    void adviceIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(ADVICE, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(ADVICE, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(ADVICE, 401), 401, "UNAUTHORIZED");
    }

    private JsonBody adviceBody(String query) {
        return api().withToken(manager()).getJson(ADVICE + query, 200);
    }

    private Map<String, Object> adviceRow(String query, long typeId, double size) {
        return adviceBody(query).maps("$").stream()
                .filter(row -> ((Number) row.get("typeId")).longValue() == typeId)
                .filter(row -> ((Number) row.get("size")).doubleValue() == size)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет совета по типу " + typeId + "/" + size));
    }

    private void purchaseMany(int count) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("typeId", 2L);
            item.put("size", 170.0);
            item.put("bookingPercent", 10.0);
            item.put("purchasePrice", 20000.0);
            item.put("source", "TestShop");
            item.put("spotId", 1L);
            item.put("rentalPrice", 2000.0);
            items.add(item);
        }

        api().withToken(manager()).post("/inventory/purchases", Map.of("items", items), 201);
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