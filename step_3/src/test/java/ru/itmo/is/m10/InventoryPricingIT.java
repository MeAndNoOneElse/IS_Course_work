package ru.itmo.is.m10;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-7, PLAYBOOK §14.5 (Pricing), §15 M10 (критерий 3), Module M10.
 */
class InventoryPricingIT extends AbstractIntegrationTest {

    // Covers §14.5: upsert по (inventoryId, spotId) — обновление и вставка.
    @Test
    void pricingUpsertsByCompositeKey() {
        String manager = manager();

        api().withToken(manager).put("/inventory/5/pricing", Map.of("spotId", 1L, "price", 1800.0), 204);
        assertThat(price(5L, 1L)).as("существующий тариф обновлён").isEqualTo(1800f);

        api().withToken(manager).put("/inventory/5/pricing", Map.of("spotId", 2L, "price", 2000.0), 204);
        assertThat(price(5L, 2L)).as("новый тариф вставлен").isEqualTo(2000f);
        assertThat(count("SELECT COUNT(*) FROM pricing WHERE inventoryid = 5 AND spotid = 2")).isEqualTo(1L);

        api().withToken(manager).put("/inventory/5/pricing", Map.of("spotId", 2L, "price", 2100.0), 204);
        assertThat(price(5L, 2L)).as("повторный upsert обновляет строку").isEqualTo(2100f);
        assertThat(count("SELECT COUNT(*) FROM pricing WHERE inventoryid = 5 AND spotid = 2")).isEqualTo(1L);
    }

    // Covers §14.5: price = 0 допустим.
    @Test
    void zeroPriceIsAllowed() {
        api().withToken(manager()).put("/inventory/5/pricing", Map.of("spotId", 1L, "price", 0.0), 204);

        assertThat(price(5L, 1L)).isZero();
    }

    // Covers §14.5 / P1-04: price < 0 → 400 (field=price).
    @Test
    void negativePriceIsRejected() {
        var response = api().withToken(manager())
                .put("/inventory/5/pricing", Map.of("spotId", 1L, "price", -1.0), 400);

        ProblemAssertions.validationError(response, "price");
        assertThat(price(5L, 1L)).as("тариф не изменён").isEqualTo(1500f);
    }

    // Covers §14.5 / P1-04: обязательные поля PricingRequest → 400.
    @Test
    void missingFieldsAreRejected() {
        Map<String, Object> withoutSpot = new HashMap<>();
        withoutSpot.put("price", 100.0);
        ProblemAssertions.validationError(api().withToken(manager())
                .put("/inventory/5/pricing", withoutSpot, 400), "spotId");

        Map<String, Object> withoutPrice = new HashMap<>();
        withoutPrice.put("spotId", 1L);
        ProblemAssertions.validationError(api().withToken(manager())
                .put("/inventory/5/pricing", withoutPrice, 400), "price");
    }

    // Covers §14.5: 404 на несуществующий предмет и на несуществующую точку.
    @Test
    void unknownItemOrSpotIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager())
                .put("/inventory/999999/pricing", Map.of("spotId", 1L, "price", 100.0), 404),
                404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager())
                .put("/inventory/5/pricing", Map.of("spotId", 999_999L, "price", 100.0), 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: тарифы — только MANAGER.
    @Test
    void pricingIsManagerOnly() {
        Map<String, Object> body = Map.of("spotId", 1L, "price", 100.0);

        ProblemAssertions.problem(api().withToken(cashier()).put("/inventory/5/pricing", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).put("/inventory/5/pricing", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().put("/inventory/5/pricing", body, 401), 401, "UNAUTHORIZED");

        assertThat(price(5L, 1L)).isEqualTo(1500f);
    }

    private Float price(long inventoryId, long spotId) {
        return jdbc().queryForObject(
                "SELECT price FROM pricing WHERE inventoryid = ? AND spotid = ?",
                Float.class, inventoryId, spotId);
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