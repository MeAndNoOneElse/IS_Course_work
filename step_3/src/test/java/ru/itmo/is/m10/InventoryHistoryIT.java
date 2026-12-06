package ru.itmo.is.m10;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-6, PLAYBOOK §14.5 (Inventory extras, P1-03), §15 M10, Module M10.
 *
 * <p>История объединяет 4 источника по {@code inventoryId}: {@code PURCHASE} (Date 00:00, source,
 * price), {@code RENT} (startAt, «Аренда #id», без суммы), {@code REPAIR} (createdAt, description,
 * price; {@code 0} = «не оценено»), {@code WRITE_OFF} (Date 00:00, reason UPPERCASE, без суммы).
 * Сортировка: {@code date desc, type asc, referenceId desc}.
 */
class InventoryHistoryIT extends AbstractIntegrationTest {

    // Covers FR-INV-6: все четыре источника на одном предмете.
    @Test
    void historyContainsAllFourSources() {
        long inventoryId = purchase(190.0, 20000.0, 1L);
        long purchaseId = jdbc().queryForObject(
                "SELECT id FROM purchase WHERE inventoryid = ?", Long.class, inventoryId);

        long rentId = issueRent(inventoryId);
        api().withToken(cashier()).post("/rents/" + rentId + "/return", Map.of("damaged", false), 200);

        long repairId = JsonBody.of(api().withToken(cashier()).post("/inventory/" + inventoryId + "/damage",
                Map.of("description", "Трещина на канте"), 201)).longValue("$.id");
        api().withToken(manager()).patch("/repair-requests/" + repairId, Map.of("price", 3000.0), 200);

        api().withToken(manager()).post("/inventory/" + inventoryId + "/write-off",
                Map.of("reason", "OVER_WORN", "exploitationDays", 100), 204);
        long writeOffId = jdbc().queryForObject(
                "SELECT id FROM writeoff WHERE inventoryid = ?", Long.class, inventoryId);

        JsonBody body = api().withToken(manager()).getJson("/inventory/" + inventoryId + "/history", 200);
        List<Map<String, Object>> entries = body.maps("$");

        assertThat(entries).as("4 источника").hasSize(4);
        // §14.5: date desc, type asc, referenceId desc.
        // Фикстура: RENT.startAt < REPAIR.createdAt, а Purchase.Date и WriteOff.Date — 00:00
        // (равные даты → tie-break по type asc), поэтому порядок строго такой:
        assertThat(types(entries))
                .as("date desc, type asc: REPAIR → RENT → PURCHASE → WRITE_OFF")
                .containsExactly("REPAIR", "RENT", "PURCHASE", "WRITE_OFF");
        assertThat(entries).allSatisfy(entry ->
                assertThat(entry.keySet()).contains("type", "date", "description", "amount", "referenceId"));
        assertNonIncreasingDates(entries);
        assertTieBreaks(entries);

        Map<String, Object> purchase = byType(entries, "PURCHASE");
        assertThat(purchase.get("description")).isEqualTo("TestShop");
        assertThat(((Number) purchase.get("amount")).doubleValue()).isEqualTo(20000.0);
        assertThat(((Number) purchase.get("referenceId")).longValue()).isEqualTo(purchaseId);
        assertThat(LocalDateTime.parse(String.valueOf(purchase.get("date"))).toLocalTime())
                .as("Purchase.date.atStartOfDay()").isEqualTo(LocalTime.MIDNIGHT);

        Map<String, Object> rent = byType(entries, "RENT");
        assertThat(rent.get("description")).isEqualTo("Аренда #" + rentId);
        assertThat(rent.get("amount")).as("цены аренды нет").isNull();
        assertThat(((Number) rent.get("referenceId")).longValue()).isEqualTo(rentId);

        Map<String, Object> repair = byType(entries, "REPAIR");
        assertThat(repair.get("description")).isEqualTo("Трещина на канте");
        assertThat(((Number) repair.get("amount")).doubleValue()).isEqualTo(3000.0);
        assertThat(((Number) repair.get("referenceId")).longValue()).isEqualTo(repairId);

        Map<String, Object> writeOff = byType(entries, "WRITE_OFF");
        assertThat(writeOff.get("description")).as("reason в UPPERCASE").isEqualTo("OVER_WORN");
        assertThat(writeOff.get("amount")).isNull();
        assertThat(((Number) writeOff.get("referenceId")).longValue()).isEqualTo(writeOffId);

        assertThat(body.raw())
                .as("REQ §3.1: деньги — ровно 2 знака / null")
                .containsPattern("\"amount\"\\s*:\\s*20000\\.00(?![0-9])")
                .containsPattern("\"amount\"\\s*:\\s*3000\\.00(?![0-9])")
                .contains("\"amount\":null");
    }

    // Covers §14.5: пустая история допустима ([]), предмет своей точки.
    @Test
    void historyOfItemWithoutRecordsIsEmpty() {
        JsonBody body = api().withToken(cashier()).getJson("/inventory/5/history", 200);

        assertThat(body.maps("$")).isEmpty();
    }

    // Covers §14.5: менеджер видит историю любой точки; заявка 1 с price=0 даёт amount 0.00.
    @Test
    void managerReadsHistoryWithZeroPricedRepair() {
        JsonBody body = api().withToken(manager()).getJson("/inventory/4/history", 200);

        List<Map<String, Object>> entries = body.maps("$");
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).get("type")).isEqualTo("REPAIR");
        assertThat(((Number) entries.get(0).get("amount")).doubleValue()).isZero();
        assertThat(String.valueOf(entries.get(0).get("description"))).isNotBlank();
        assertThat(body.raw()).containsPattern("\"amount\"\\s*:\\s*0\\.00(?![0-9])");
    }

    // Covers §14.5 / OI-7: не-MANAGER и предмет не на его точке → 403.
    @Test
    void foreignSpotHistoryIsForbidden() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/inventory/3/history", 403),
                403, "FORBIDDEN");
    }

    // Covers §14.5 / OI-7: fail-closed — предмет без размещения не-менеджеру недоступен.
    @Test
    void unplacedItemHistoryIsForbiddenForEmployee() {
        long inventoryId = purchase(191.0, 1000.0, 1L);
        api().withToken(manager()).post("/inventory/" + inventoryId + "/write-off",
                Map.of("reason", "LOST"), 204);

        ProblemAssertions.problem(api().withToken(cashier())
                .get("/inventory/" + inventoryId + "/history", 403), 403, "FORBIDDEN");
        assertThat(api().withToken(manager()).getJson("/inventory/" + inventoryId + "/history", 200)
                .maps("$")).hasSize(2);
    }

    // Covers FR-INV-6: несуществующий предмет → 404.
    @Test
    void unknownItemIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).get("/inventory/999999/history", 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: история требует аутентификации.
    @Test
    void historyRequiresAuthentication() {
        ProblemAssertions.problem(api().get("/inventory/5/history", 401), 401, "UNAUTHORIZED");
    }

    private long purchase(double size, double price, long spotId) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", 1L);
        item.put("size", size);
        item.put("bookingPercent", 0.0);
        item.put("purchasePrice", price);
        item.put("source", "TestShop");
        item.put("spotId", spotId);
        item.put("rentalPrice", 1500.0);

        JsonBody response = JsonBody.of(api().withToken(manager())
                .post("/inventory/purchases", Map.of("items", List.of(item)), 201));
        return ((Number) response.maps("$.items").get(0).get("inventoryId")).longValue();
    }

    private long issueRent(long inventoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("clientId", TestTokens.CLIENT_ID);
        body.put("inventoryId", inventoryId);
        body.put("spotId", 1L);
        body.put("durationHours", 4);

        return JsonBody.of(api().withToken(cashier()).post("/rents", body, 201)).longValue("$.id");
    }

    private static List<String> types(List<Map<String, Object>> entries) {
        return entries.stream().map(entry -> String.valueOf(entry.get("type"))).toList();
    }

    private static Map<String, Object> byType(List<Map<String, Object>> entries, String type) {
        return entries.stream()
                .filter(entry -> type.equals(entry.get("type")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет записи типа " + type));
    }

    private static void assertNonIncreasingDates(List<Map<String, Object>> entries) {
        List<LocalDateTime> dates = entries.stream()
                .map(entry -> LocalDateTime.parse(String.valueOf(entry.get("date"))))
                .toList();
        assertThat(dates).as("date desc").isSortedAccordingTo((left, right) -> right.compareTo(left));
    }

    /** §14.5: при равных датах — {@code type asc}, затем {@code referenceId desc}. */
    private static void assertTieBreaks(List<Map<String, Object>> entries) {
        for (int i = 1; i < entries.size(); i++) {
            Map<String, Object> previous = entries.get(i - 1);
            Map<String, Object> current = entries.get(i);

            LocalDateTime previousDate = LocalDateTime.parse(String.valueOf(previous.get("date")));
            LocalDateTime currentDate = LocalDateTime.parse(String.valueOf(current.get("date")));
            if (!previousDate.equals(currentDate)) {
                continue;
            }

            String previousType = String.valueOf(previous.get("type"));
            String currentType = String.valueOf(current.get("type"));
            if (!previousType.equals(currentType)) {
                assertThat(previousType).as("type asc при одинаковой дате").isLessThan(currentType);
            } else {
                assertThat(((Number) previous.get("referenceId")).longValue())
                        .as("referenceId desc при равных дате и типе")
                        .isGreaterThan(((Number) current.get("referenceId")).longValue());
            }
        }
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}