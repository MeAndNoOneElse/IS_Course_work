package ru.itmo.is.m14;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-18/19, PLAYBOOK §19.4 (P2-04, D-P2-06/09), §20 M14 (критерий 5), OI-P2-4/8,
 * Module M14.
 *
 * <p>Фикстура: opponent 1 — цены (type 1, size 160, 2000) и (type 2, size 170, 3000).
 * {@code amount} в БД {@code INT}, в API — {@code BigDecimal} scale 2, целое `>= 0`.
 */
class OpponentPricesIT extends AbstractIntegrationTest {

    // Covers FR-CAT-18: список цен с сортировкой id asc и money scale 2.
    @Test
    void listsPricesSortedById() {
        JsonBody body = api().withToken(manager()).getJson("/opponents/1/prices", 200);

        List<Map<String, Object>> prices = body.maps("$");
        assertThat(prices).hasSize(2);
        assertThat(prices.stream().map(price -> ((Number) price.get("id")).longValue()).toList())
                .containsExactly(1L, 2L);
        assertThat(prices.get(0).keySet()).containsExactlyInAnyOrder("id", "inventoryTypeId", "size",
                "amount");
        assertThat(((Number) prices.get(0).get("inventoryTypeId")).longValue()).isEqualTo(1L);
        assertThat(((Number) prices.get(0).get("size")).doubleValue()).isEqualTo(160.0);
        assertThat(((Number) prices.get(0).get("amount")).doubleValue()).isEqualTo(2000.0);
        assertThat(((Number) prices.get(1).get("amount")).doubleValue()).isEqualTo(3000.0);
        assertThat(body.raw())
                .as("REQ §3.1/D-26: INT в БД → 2 знака в API")
                .containsPattern("\"amount\"\\s*:\\s*2000\\.00(?![0-9])")
                .containsPattern("\"amount\"\\s*:\\s*3000\\.00(?![0-9])");
    }

    // Covers FR-CAT-19 / D-P2-09: PUT полностью заменяет список.
    @Test
    void replaceReplacesAllPrices() {
        var response = api().withToken(manager()).put("/opponents/1/prices",
                List.of(price(1L, 160f, 2500), price(3L, 180f, 1000)), 200);

        List<Map<String, Object>> prices = JsonBody.of(response).maps("$");
        assertThat(prices).hasSize(2);
        assertThat(prices.stream().map(price -> ((Number) price.get("inventoryTypeId")).longValue()).toList())
                .containsExactly(1L, 3L);

        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1")).isEqualTo(2L);
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1 "
                + "AND inventorytype = 1 AND size = 160 AND amount = 2500")).isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1 "
                + "AND inventorytype = 3 AND size = 180 AND amount = 1000")).isEqualTo(1L);
    }

    // Covers §19.4: пустой массив очищает все цены и возвращает [].
    @Test
    void emptyListClearsPrices() {
        JsonBody body = JsonBody.of(api().withToken(manager())
                .put("/opponents/1/prices", List.of(), 200));

        assertThat(body.maps("$")).isEmpty();
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1")).isZero();
    }

    // Covers OI-P2-8: дубликаты (inventoryTypeId,size) → 400 (field=items), список не меняется.
    @Test
    void duplicatePairsAreRejected() {
        var response = api().withToken(manager()).put("/opponents/1/prices",
                List.of(price(1L, 160f, 100), price(1L, 160f, 200)), 400);

        ProblemAssertions.validationError(response, "items");
        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1"))
                .as("прежние цены сохранены").isEqualTo(2L);
    }

    // Covers P2-04 / P2-17 / OI-P2-4: невалидные элементы списка → 400 с field=items[i][.field].
    @Test
    void invalidItemsAreRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", Collections.singletonList(null), 400), "items[0]");
        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", List.of(priceWithoutType()), 400),
                "items[0].inventoryTypeId");
        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", List.of(price(1L, 160f, 2000.5)), 400),
                "items[0].amount");
        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", List.of(price(1L, 160f, -1)), 400),
                "items[0].amount");
        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", List.of(price(1L, 0f, 100)), 400),
                "items[0].size");
        ProblemAssertions.validationError(api().withToken(manager)
                .put("/opponents/1/prices", List.of(price(999_999L, 160f, 100)), 400),
                "items[0].inventoryTypeId");

        assertThat(count("SELECT COUNT(*) FROM opponentprices WHERE opspotid = 1")).isEqualTo(2L);
    }

    // Covers FR-CAT-18/19: несуществующий конкурент → 404 для GET и PUT.
    @Test
    void unknownOpponentIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).get("/opponents/999999/prices", 404),
                404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager())
                .put("/opponents/999999/prices", List.of(price(1L, 160f, 100)), 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: цены конкурентов — только MANAGER.
    @Test
    void pricesAreManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/opponents/1/prices", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(cashier())
                .put("/opponents/1/prices", List.of(price(1L, 160f, 1)), 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/opponents/1/prices", 401), 401, "UNAUTHORIZED");
    }

    private static Map<String, Object> price(long inventoryTypeId, float size, Number amount) {
        Map<String, Object> item = new HashMap<>();
        item.put("inventoryTypeId", inventoryTypeId);
        item.put("size", size);
        item.put("amount", amount);
        return item;
    }

    private static Map<String, Object> priceWithoutType() {
        Map<String, Object> item = new HashMap<>();
        item.put("inventoryTypeId", null);
        item.put("size", 160f);
        item.put("amount", 100);
        return item;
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