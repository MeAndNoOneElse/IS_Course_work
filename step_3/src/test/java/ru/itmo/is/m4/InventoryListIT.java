package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-1, AC-INV-1, OQ-6, OQ-15, Module M4 (PLAYBOOK §8.2 Inventory, §8.4, §9/M4).
 *
 * <p>Фикстуры {@code db/reset.sql}: точка 1 — inventory 1 (type 1, 155, rented), 2 (type 1, 160,
 * booked), 5 (type 1, 155, available), 6 (type 2, 170, rented); точка 2 — 3 (type 2, 170, booked),
 * 4 (type 2, 175, needs_repair/damaged).
 */
class InventoryListIT extends AbstractIntegrationTest {

    // Covers AC-INV-1: кассир видит только предметы своей точки.
    @Test
    void cashierSeesOnlyOwnSpotItems() {
        String cashier = cashier();

        JsonBody body = list(cashier, "size=100");
        List<Map<String, Object>> content = body.maps("$.content");

        assertThat(ids(content)).containsExactlyInAnyOrder(1L, 2L, 5L, 6L);
        assertThat(content).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(1L));
        assertThat(body.intValue("$.page")).isZero();
        assertThat(body.intValue("$.size")).isEqualTo(100);
        assertThat(((Number) body.value("$.totalElements")).longValue()).isEqualTo(4L);
        assertThat(body.intValue("$.totalPages")).isEqualTo(1);
    }

    // Covers AC-INV-1 / REQ A-2: чужой spotId игнорируется, объекты других точек не возвращаются.
    @Test
    void cashierCannotWidenScopeWithForeignKeySpotId() {
        String cashier = cashier();

        JsonBody body = list(cashier, "spotId=2&size=100");

        assertThat(ids(body)).as("FR-INV-1: spotId принудительно = principal.spotId")
                .containsExactlyInAnyOrder(1L, 2L, 5L, 6L)
                .doesNotContain(3L, 4L);
        assertThat(body.maps("$.content")).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(1L));
    }

    // Covers AC-INV-1: менеджер не ограничен точкой.
    @Test
    void managerSeesAllInventory() {
        JsonBody body = list(manager(), "size=100");

        assertThat(ids(body)).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(body.maps("$.content").stream()
                .map(item -> ((Number) item.get("spotId")).longValue())
                .distinct()
                .toList())
                .containsExactlyInAnyOrder(1L, 2L);
    }

    // Covers FR-INV-1: фильтры typeId/itemSize/state/condition и их комбинация.
    @Test
    void filtersNarrowTheResult() {
        String manager = manager();

        assertThat(ids(list(manager, "typeId=1&size=100"))).containsExactlyInAnyOrder(1L, 2L, 5L);
        assertThat(ids(list(manager, "itemSize=160&size=100"))).containsExactly(2L);
        assertThat(ids(list(manager, "state=AVAILABLE&size=100"))).containsExactly(5L);
        assertThat(ids(list(manager, "state=RENTED&size=100"))).containsExactlyInAnyOrder(1L, 6L);
        assertThat(ids(list(manager, "condition=DAMAGED&size=100"))).containsExactly(4L);
        assertThat(ids(list(manager, "typeId=2&state=RENTED&size=100"))).containsExactly(6L);
        assertThat(ids(list(manager, "typeId=2&condition=DAMAGED&size=100"))).containsExactly(4L);
    }

    // Covers FR-INV-1 / OQ-6: search — ILIKE по InventoryType.Name.
    @Test
    void searchMatchesTypeNameIgnoringCase() {
        String manager = manager();

        assertThat(ids(list(manager, "search=Сноуборд&size=100")))
                .as("OQ-6: search по InventoryType.Name")
                .containsExactlyInAnyOrder(1L, 2L, 5L);
        assertThat(ids(list(manager, "search=сноуборд&size=100")))
                .as("ILIKE нечувствителен к регистру")
                .containsExactlyInAnyOrder(1L, 2L, 5L);
        assertThat(ids(list(manager, "search=Лыжи&size=100"))).containsExactlyInAnyOrder(3L, 4L, 6L);
        assertThat(ids(list(manager, "search=Шлем&size=100"))).as("нет типа с таким именем").isEmpty();
    }

    // Covers §8.4: поля InventoryItemResponse и money с двумя знаками.
    @Test
    void pageItemsContainContractFields() {
        JsonBody body = list(manager(), "size=100");
        List<Map<String, Object>> content = body.maps("$.content");

        Map<String, Object> available = item(content, 5L);
        assertThat(available.keySet()).contains("id", "typeId", "typeName", "size", "state",
                "condition", "wearPercent", "spotId", "spotAddress", "price");
        assertThat(((Number) available.get("typeId")).longValue()).isEqualTo(1L);
        assertThat(available.get("typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(((Number) available.get("size")).doubleValue()).isEqualTo(155.0);
        assertThat(available.get("state")).as("AC-CROSS-4").isEqualTo("AVAILABLE");
        assertThat(available.get("condition")).isEqualTo("GOOD");
        assertThat(((Number) available.get("wearPercent")).doubleValue())
                .as("wearPercent = Inventory.BookingPercent").isEqualTo(5.0);
        assertThat(((Number) available.get("spotId")).longValue()).isEqualTo(1L);
        assertThat(available.get("spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(((Number) available.get("price")).doubleValue()).isEqualTo(1500.0);

        Map<String, Object> damaged = item(content, 4L);
        assertThat(damaged.get("state")).isEqualTo("NEEDS_REPAIR");
        assertThat(damaged.get("condition")).isEqualTo("DAMAGED");
        assertThat(damaged.get("typeName")).isEqualTo("Лыжи горные");
        assertThat(((Number) damaged.get("spotId")).longValue()).isEqualTo(2L);
        assertThat(damaged.get("spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(((Number) damaged.get("price")).doubleValue()).isEqualTo(2200.0);
    }

    // Covers §8.4: предмет без размещения (нет InStock/Pricing) отдаёт null-поля, но они присутствуют.
    @Test
    void itemWithoutPlacementHasNullSnapshotFields() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 190.0, 'available', 'good', 0.0) RETURNING id", Long.class);

        List<Map<String, Object>> content = list(manager(), "size=100").maps("$.content");
        Map<String, Object> item = item(content, inventoryId);

        assertThat(item.keySet()).contains("spotId", "spotAddress", "price");
        assertThat(item.get("spotId")).as("нет InStock → spotId = null").isNull();
        assertThat(item.get("spotAddress")).isNull();
        assertThat(item.get("price")).as("нет Pricing → price = null (не 0.0)").isNull();
        assertThat(item.get("state")).isEqualTo("AVAILABLE");

        assertThat(ids(list(cashier(), "size=100")))
                .as("предмет без размещения не принадлежит точке 1")
                .doesNotContain(inventoryId);
    }

    // Covers REQ A-5 / FR-INV-1: список требует аутентификации.
    @Test
    void listingRequiresAuthentication() {
        var response = api().get("/inventory", 401);

        ru.itmo.is.support.ProblemAssertions.problem(response, 401, "UNAUTHORIZED");
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/inventory?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return ids(body.maps("$.content"));
    }

    private static List<Long> ids(List<Map<String, Object>> content) {
        return content.stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private static Map<String, Object> item(List<Map<String, Object>> content, long inventoryId) {
        return content.stream()
                .filter(item -> ((Number) item.get("id")).longValue() == inventoryId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("в ответе нет inventory id=" + inventoryId
                        + "; ids=" + content.stream().map(i -> i.get("id")).toList()));
    }
}