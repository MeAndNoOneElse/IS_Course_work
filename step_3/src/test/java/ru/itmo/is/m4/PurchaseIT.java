package ru.itmo.is.m4;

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
 * Covers FR-INV-3, AC-INV-3, OQ-7, Module M4 (PLAYBOOK §8.2 Inventory, §8.3, §9/M4, §5.6).
 *
 * <p>Каждый элемент — отдельный вызов {@code register_inventory_purchase}; результат в порядке
 * элементов запроса; валидация входных данных → {@code 400}, не {@code 409} (OI-4).
 */
class PurchaseIT extends AbstractIntegrationTest {

    // Covers AC-INV-3: два элемента → два Inventory + два Purchase + InStock/Pricing по запросу.
    @Test
    void managerPurchasesSeveralItems() {
        String manager = manager();

        Map<String, Object> first = item(1L, 190.0, 10.0, 5000.0, "TestSupplier", 1L, 1800.0);
        Map<String, Object> second = item(2L, 185.0, 0.0, 7000.0, "TestSupplier", null, null);

        JsonBody body = api().withToken(manager)
                .postJson("/inventory/purchases", Map.of("items", List.of(first, second)), 201);

        List<Map<String, Object>> results = body.maps("$.items");
        assertThat(results).hasSize(2);
        assertThat(results).allSatisfy(result ->
                assertThat(result.keySet()).containsExactlyInAnyOrder("inventoryId", "purchaseId"));

        long firstInventoryId = number(results.get(0), "inventoryId");
        long firstPurchaseId = number(results.get(0), "purchaseId");
        long secondInventoryId = number(results.get(1), "inventoryId");
        long secondPurchaseId = number(results.get(1), "purchaseId");

        assertThat(firstInventoryId).isPositive();
        assertThat(secondInventoryId).isPositive().isNotEqualTo(firstInventoryId);
        assertThat(firstPurchaseId).isPositive();
        assertThat(secondPurchaseId).isPositive().isNotEqualTo(firstPurchaseId);

        // порядок результата = порядок запроса
        assertThat(typeOf(firstInventoryId)).as("первый элемент — typeId 1").isEqualTo(1L);
        assertThat(typeOf(secondInventoryId)).as("второй элемент — typeId 2").isEqualTo(2L);

        // AC-INV-3: Inventory(state=available, condition=good)
        Map<String, Object> firstRow = jdbc().queryForMap(
                "SELECT type, size, state::text AS state, condition::text AS condition, bookingpercent "
                        + "FROM inventory WHERE id = ?", firstInventoryId);
        assertThat(((Number) firstRow.get("type")).longValue()).isEqualTo(1L);
        assertThat(((Number) firstRow.get("size")).doubleValue()).isEqualTo(190.0);
        assertThat(firstRow.get("state")).isEqualTo("available");
        assertThat(firstRow.get("condition")).isEqualTo("good");
        assertThat(((Number) firstRow.get("bookingpercent")).doubleValue()).isEqualTo(10.0);

        Map<String, Object> firstPurchase = jdbc().queryForMap(
                "SELECT inventoryid, typeid, price, source FROM purchase WHERE id = ?", firstPurchaseId);
        assertThat(((Number) firstPurchase.get("inventoryid")).longValue()).isEqualTo(firstInventoryId);
        assertThat(((Number) firstPurchase.get("typeid")).longValue()).isEqualTo(1L);
        assertThat(((Number) firstPurchase.get("price")).doubleValue()).isEqualTo(5000.0);
        assertThat(firstPurchase.get("source")).isEqualTo("TestSupplier");

        // spotId/rentalPrice заданы → InStock + Pricing
        assertThat(count("SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = ?", firstInventoryId))
                .isEqualTo(1L);
        assertThat(jdbc().queryForObject(
                "SELECT price FROM pricing WHERE spotid = 1 AND inventoryid = ?", Float.class, firstInventoryId))
                .isEqualTo(1800f);

        // spotId не задан → без размещения и тарифа
        assertThat(count("SELECT COUNT(*) FROM instock WHERE inventoryid = ?", secondInventoryId)).isZero();
        assertThat(count("SELECT COUNT(*) FROM pricing WHERE inventoryid = ?", secondInventoryId)).isZero();
        assertThat(count("SELECT COUNT(*) FROM purchase WHERE id IN (?, ?)", firstPurchaseId, secondPurchaseId))
                .isEqualTo(2L);
    }

    // Covers FR-INV-3 / §8.3: все нарушения входных данных → 400 VALIDATION_ERROR с точным field.
    @Test
    void invalidItemsAreRejectedWithFieldErrors() {
        String manager = manager();

        // rentalPrice без spotId
        expectInvalid(manager, item(1L, 195.0, 5.0, 1000.0, "Supplier", null, 900.0), "items[0].rentalPrice");
        // несуществующие typeId/spotId
        expectInvalid(manager, item(999_999L, 195.0, 5.0, 1000.0, "Supplier", null, null), "items[0].typeId");
        expectInvalid(manager, item(1L, 195.0, 5.0, 1000.0, "Supplier", 999_999L, 900.0), "items[0].spotId");
        // size <= 0
        expectInvalid(manager, item(1L, 0.0, 5.0, 1000.0, "Supplier", null, null), "items[0].size");
        expectInvalid(manager, item(1L, -5.0, 5.0, 1000.0, "Supplier", null, null), "items[0].size");
        // bookingPercent вне 0..100
        expectInvalid(manager, item(1L, 195.0, -1.0, 1000.0, "Supplier", null, null), "items[0].bookingPercent");
        expectInvalid(manager, item(1L, 195.0, 101.0, 1000.0, "Supplier", null, null), "items[0].bookingPercent");
        // purchasePrice < 0
        expectInvalid(manager, item(1L, 195.0, 5.0, -1.0, "Supplier", null, null), "items[0].purchasePrice");
        // пустой source
        expectInvalid(manager, item(1L, 195.0, 5.0, 1000.0, "", null, null), "items[0].source");
        // rentalPrice < 0
        expectInvalid(manager, item(1L, 195.0, 5.0, 1000.0, "Supplier", 1L, -1.0), "items[0].rentalPrice");
        // typeId отсутствует
        expectInvalid(manager, item(null, 195.0, 5.0, 1000.0, "Supplier", null, null), "items[0].typeId");
        // пустой список
        ProblemAssertions.validationError(
                api().withToken(manager).post("/inventory/purchases", Map.of("items", List.of()), 400), "items");

        assertThat(count("SELECT COUNT(*) FROM inventory"))
                .as("AC-CROSS-6: отклонённые запросы не создают Inventory")
                .isEqualTo(6L);
    }

    // Covers FR-INV-3 / §6.1: MANAGER-only.
    @Test
    void purchaseIsManagerOnly() {
        Map<String, Object> body = Map.of("items", List.of(item(1L, 196.0, 5.0, 1000.0, "S", null, null)));

        ProblemAssertions.problem(api().withToken(api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD))
                .post("/inventory/purchases", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD))
                .post("/inventory/purchases", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/inventory/purchases", body, 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM inventory")).isEqualTo(6L);
    }

    private void expectInvalid(String manager, Map<String, Object> item, String expectedField) {
        var response = api().withToken(manager)
                .post("/inventory/purchases", Map.of("items", List.of(item)), 400);
        ProblemAssertions.validationError(response, expectedField);
    }

    /** Элемент запроса; {@code null} в любом поле присутствует в JSON как null. */
    private static Map<String, Object> item(Long typeId, Double size, Double bookingPercent,
                                            Double purchasePrice, String source,
                                            Long spotId, Double rentalPrice) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", typeId);
        item.put("size", size);
        item.put("bookingPercent", bookingPercent);
        item.put("purchasePrice", purchasePrice);
        item.put("source", source);
        item.put("spotId", spotId);
        item.put("rentalPrice", rentalPrice);
        return item;
    }

    private long number(Map<String, Object> item, String field) {
        return ((Number) item.get(field)).longValue();
    }

    private long typeOf(long inventoryId) {
        return jdbc().queryForObject("SELECT type FROM inventory WHERE id = ?", Long.class, inventoryId);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}