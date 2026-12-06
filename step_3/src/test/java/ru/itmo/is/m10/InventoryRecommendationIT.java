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
 * Covers FR-INV-9, PLAYBOOK §14.5 (Repair recommendation), §15 M10 (критерий 5), OI-P1-5, OQ-15,
 * Module M10.
 *
 * <p>Правила по порядку: (1) {@code written_off} → WRITE_OFF; (2) {@code repairCost > 0.6*newItemPrice}
 * → WRITE_OFF; (3) {@code remainingDurabilityDays == 0} → WRITE_OFF; (4) {@code damaged} или
 * {@code needs_repair/in_repair} → REPAIR; (5) иначе DEFER.
 */
class InventoryRecommendationIT extends AbstractIntegrationTest {

    // Covers правило 1: списанный предмет → WRITE_OFF.
    @Test
    void writtenOffItemRecommendsWriteOff() {
        api().withToken(manager()).post("/inventory/5/write-off", Map.of("reason", "OVER_WORN"), 204);

        JsonBody recommendation = recommendation(5L);

        assertThat(recommendation.text("$.recommendedAction")).as("AC-CROSS-4").isEqualTo("WRITE_OFF");
        assertThat(recommendation.list("$.reasons")).as("reasons[] непуст").isNotEmpty();
    }

    // Covers правило 2: дорогой ремонт (>0.6 цены нового) → WRITE_OFF.
    @Test
    void expensiveRepairRecommendsWriteOff() {
        long inventoryId = purchase(190.0, 20000.0);
        long repairId = damage(inventoryId, "Трещина");
        api().withToken(manager()).patch("/repair-requests/" + repairId, Map.of("price", 15000.0), 200);

        JsonBody recommendation = recommendation(inventoryId);

        assertThat(recommendation.longValue("$.inventoryId")).isEqualTo(inventoryId);
        assertThat(recommendation.text("$.recommendedAction")).isEqualTo("WRITE_OFF");
        assertThat(recommendation.doubleValue("$.repairCost")).isEqualTo(15000.0);
        assertThat(recommendation.doubleValue("$.newItemPrice")).isEqualTo(20000.0);
        assertThat(recommendation.intValue("$.remainingDurabilityDays"))
                .as("durability 730 - usedDays 0").isEqualTo(730);
        assertThat(recommendation.list("$.reasons")).isNotEmpty();
        assertThat(recommendation.raw())
                .as("REQ §3.1: деньги — ровно 2 знака")
                .containsPattern("\"repairCost\"\\s*:\\s*15000\\.00(?![0-9])")
                .containsPattern("\"newItemPrice\"\\s*:\\s*20000\\.00(?![0-9])");
    }

    // Covers правило 3: исчерпанный ресурс → WRITE_OFF.
    @Test
    void wornOutResourceRecommendsWriteOff() {
        long inventoryId = purchase(191.0, 10000.0);
        jdbc().update("UPDATE purchase SET date = CURRENT_DATE - 800 WHERE inventoryid = ?", inventoryId);

        JsonBody recommendation = recommendation(inventoryId);

        assertThat(recommendation.text("$.recommendedAction")).isEqualTo("WRITE_OFF");
        assertThat(recommendation.intValue("$.remainingDurabilityDays"))
                .as("730 - 800 = 0").isZero();
        assertThat(recommendation.value("$.repairCost")).as("заявок с ценой нет").isNull();
    }

    // Covers правило 4: повреждённый предмет с дешёвым ремонтом → REPAIR.
    @Test
    void damagedItemWithCheapRepairRecommendsRepair() {
        long inventoryId = purchase(192.0, 20000.0);
        long repairId = damage(inventoryId, "Царапина");
        api().withToken(manager()).patch("/repair-requests/" + repairId, Map.of("price", 1000.0), 200);

        JsonBody recommendation = recommendation(inventoryId);

        assertThat(recommendation.text("$.recommendedAction"))
                .as("1000 < 0.6 * 20000 → REPAIR").isEqualTo("REPAIR");
        assertThat(recommendation.doubleValue("$.repairCost")).isEqualTo(1000.0);
        assertThat(recommendation.list("$.reasons")).isNotEmpty();
    }

    // Covers правило 5: обычный предмет без показаний → DEFER.
    @Test
    void normalItemDefers() {
        JsonBody recommendation = recommendation(5L);

        assertThat(recommendation.text("$.recommendedAction")).isEqualTo("DEFER");
        assertThat(recommendation.value("$.newItemPrice")).as("покупок нет").isNull();
        assertThat(recommendation.value("$.repairCost")).isNull();
        assertThat(recommendation.value("$.remainingDurabilityDays")).isNull();
        assertThat(recommendation.list("$.reasons")).isNotEmpty();
        assertThat(recommendation.raw()).contains("\"newItemPrice\":null");
    }

    // Covers OQ-15: condition = NULL трактуется как GOOD (DEFER, а не REPAIR).
    @Test
    void nullConditionIsTreatedAsGood() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 193.0, 'available', NULL, 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);

        JsonBody recommendation = recommendation(inventoryId);

        assertThat(recommendation.text("$.recommendedAction"))
                .as("NULL-состояние не считается повреждением").isEqualTo("DEFER");
    }

    // Covers FR-INV-9: несуществующий предмет → 404.
    @Test
    void unknownItemIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager())
                .get("/inventory/999999/repair-recommendation", 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: рекомендация — только MANAGER.
    @Test
    void recommendationIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier())
                .get("/inventory/5/repair-recommendation", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client())
                .get("/inventory/5/repair-recommendation", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/inventory/5/repair-recommendation", 401),
                401, "UNAUTHORIZED");
    }

    private JsonBody recommendation(long inventoryId) {
        return api().withToken(manager()).getJson("/inventory/" + inventoryId + "/repair-recommendation", 200);
    }

    private long purchase(double size, double price) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", 1L);
        item.put("size", size);
        item.put("bookingPercent", 0.0);
        item.put("purchasePrice", price);
        item.put("source", "TestShop");
        item.put("spotId", 1L);
        item.put("rentalPrice", 1500.0);

        JsonBody response = JsonBody.of(api().withToken(manager())
                .post("/inventory/purchases", Map.of("items", List.of(item)), 201));
        return ((Number) response.maps("$.items").get(0).get("inventoryId")).longValue();
    }

    private long damage(long inventoryId, String description) {
        return JsonBody.of(api().withToken(cashier())
                .post("/inventory/" + inventoryId + "/damage", Map.of("description", description), 201))
                .longValue("$.id");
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