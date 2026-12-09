package ru.itmo.is.m10;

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
 * Covers FR-INV-8, PLAYBOOK §14.5 (Attention), §15 M10 (критерий 4), OI-P1-4, OQ-15, Module M10.
 *
 * <p>Критерии (OR): {@code condition='damaged'}, {@code state IN (needs_repair,in_repair)},
 * {@code bookingpercent >= 70}. {@code reason} — совпавшие причины через запятую в порядке
 * {@code DAMAGED, NEEDS_REPAIR, IN_REPAIR, HIGH_WEAR}. Сортировка {@code inventoryId asc}.
 */
class InventoryAttentionIT extends AbstractIntegrationTest {

    // Covers §15 M10 (критерий 4): критерии, причины, OQ-15 и отсутствие «обычных» предметов.
    @Test
    void attentionIncludesOnlyProblematicItems() {
        long highWear = purchaseWithWear(85.0);
        long inRepair = createItem(200.0, "in_repair", "good", 0.0, 1L);
        long nullCondition = createItem(201.0, "needs_repair", null, 0.0, 1L);

        List<Map<String, Object>> items = attention("");

        Map<String, Object> damaged = byId(items, 4L);
        assertThat(damaged.keySet()).contains("inventoryId", "typeName", "size", "spotId",
                "spotAddress", "state", "condition", "wearPercent", "reason");
        assertThat(damaged.get("typeName")).isEqualTo("Лыжи горные");
        assertThat(((Number) damaged.get("size")).doubleValue()).isEqualTo(175.0);
        assertThat(((Number) damaged.get("spotId")).longValue()).isEqualTo(2L);
        assertThat(damaged.get("spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(damaged.get("state")).as("AC-CROSS-4").isEqualTo("NEEDS_REPAIR");
        assertThat(damaged.get("condition")).isEqualTo("DAMAGED");
        assertThat(damaged.get("reason")).as("порядок причин").isEqualTo("DAMAGED,NEEDS_REPAIR");

        Map<String, Object> worn = byId(items, highWear);
        assertThat(worn.get("reason")).isEqualTo("HIGH_WEAR");
        assertThat(((Number) worn.get("wearPercent")).doubleValue()).isEqualTo(85.0);
        assertThat(worn.get("state")).isEqualTo("AVAILABLE");
        assertThat(worn.get("condition")).isEqualTo("GOOD");

        assertThat(byId(items, inRepair).get("reason")).isEqualTo("IN_REPAIR");
        assertThat(byId(items, inRepair).get("state")).isEqualTo("IN_REPAIR");

        Map<String, Object> nullConditionItem = byId(items, nullCondition);
        assertThat(nullConditionItem.get("state")).isEqualTo("NEEDS_REPAIR");
        assertThat(nullConditionItem.get("condition")).as("OQ-15: NULL → GOOD").isEqualTo("GOOD");
        assertThat(nullConditionItem.get("reason")).as("NULL не считается damaged").isEqualTo("NEEDS_REPAIR");


        assertThat(rows(items)).as("обычный available-предмет не попадает")
                .doesNotContain(5L, 1L, 2L, 3L, 6L);
        assertThat(rows(items)).as("сортировка inventoryId asc").isSorted();
    }

    // Covers §14.5: фильтр spotId (MANAGER).
    @Test
    void spotFilterNarrowsResult() {
        long highWear = purchaseWithWear(85.0);
        long inRepair = createItem(202.0, "in_repair", "good", 0.0, 1L);

        List<Map<String, Object>> spotOne = attention("?spotId=1");
        assertThat(spotOne).isNotEmpty();
        assertThat(spotOne).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(1L));
        assertThat(rows(spotOne)).contains(highWear, inRepair).doesNotContain(4L);

        List<Map<String, Object>> spotTwo = attention("?spotId=2");
        assertThat(rows(spotTwo)).containsExactly(4L);
    }

    // Covers §14.5: предмет без InStock включается с null-полями и исключается фильтром spotId.
    @Test
    void unplacedItemIsIncludedWithoutSpotFields() {
        long unplaced = createItem(203.0, "needs_repair", "damaged", 0.0, null);

        Map<String, Object> item = byId(attention(""), unplaced);
        assertThat(item.get("spotId")).isNull();
        assertThat(item.get("spotAddress")).isNull();
        assertThat(item.get("reason")).isEqualTo("DAMAGED,NEEDS_REPAIR");

        assertThat(rows(attention("?spotId=1"))).doesNotContain(unplaced);
    }

    // Covers §6.1: attention — только MANAGER.
    @Test
    void attentionIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/inventory/attention", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/inventory/attention", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/inventory/attention", 401), 401, "UNAUTHORIZED");
    }

    private List<Map<String, Object>> attention(String query) {
        return api().withToken(manager()).getJson("/inventory/attention" + query, 200).maps("$");
    }

    private long purchaseWithWear(double bookingPercent) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", 1L);
        item.put("size", 160.0);
        item.put("bookingPercent", bookingPercent);
        item.put("purchasePrice", 20000.0);
        item.put("source", "TestShop");
        item.put("spotId", 1L);
        item.put("rentalPrice", 1500.0);

        JsonBody response = JsonBody.of(api().withToken(manager())
                .post("/inventory/purchases", Map.of("items", List.of(item)), 201));
        return ((Number) response.maps("$.items").get(0).get("inventoryId")).longValue();
    }

    private long createItem(double size, String state, String condition, double bookingPercent, Long spotId) {
        Long id;
        if (condition == null) {
            id = jdbc().queryForObject(
                    "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                            + "VALUES (1, ?, CAST(? AS inventory_state_enum), NULL, ?) RETURNING id",
                    Long.class, (float) size, state, (float) bookingPercent);
        } else {
            id = jdbc().queryForObject(
                    "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                            + "VALUES (1, ?, CAST(? AS inventory_state_enum), "
                            + "CAST(? AS inventory_condition_enum), ?) RETURNING id",
                    Long.class, (float) size, state, condition, (float) bookingPercent);
        }
        if (spotId != null) {
            jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (?, ?)", spotId, id);
        }
        return id;
    }

    private static Map<String, Object> byId(List<Map<String, Object>> items, long inventoryId) {
        return items.stream()
                .filter(item -> ((Number) item.get("inventoryId")).longValue() == inventoryId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет записи attention для inventoryId=" + inventoryId
                        + "; ids=" + rows(items)));
    }

    private static List<Long> rows(List<Map<String, Object>> items) {
        return items.stream()
                .map(item -> ((Number) item.get("inventoryId")).longValue())
                .toList();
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