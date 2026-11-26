package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-INV-2, AC-INV-2, OI-7, OQ-15, Module M4 (PLAYBOOK §8.4, §8.5, §9/M4).
 */
class InventoryGetIT extends AbstractIntegrationTest {

    // Covers FR-INV-2 / §8.4: карточка предмета своей точки.
    @Test
    void cashierReadsOwnSpotItem() {
        var response = api().withToken(cashier()).get("/inventory/5", 200);

        JsonBody body = JsonBody.of(response);
        assertThat(body.longValue("$.id")).isEqualTo(5L);
        assertThat(body.longValue("$.typeId")).isEqualTo(1L);
        assertThat(body.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(body.doubleValue("$.size")).isEqualTo(155.0);
        assertThat(body.text("$.state")).isEqualTo("AVAILABLE");
        assertThat(body.text("$.condition")).isEqualTo("GOOD");
        assertThat(body.doubleValue("$.wearPercent")).isEqualTo(5.0);
        assertThat(body.longValue("$.spotId")).isEqualTo(1L);
        assertThat(body.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(body.doubleValue("$.price")).isEqualTo(1500.0);
        assertThat(body.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака после запятой")
                .containsPattern("\"price\"\\s*:\\s*1500\\.00(?![0-9])");
    }

    // Covers AC-INV-2: предмет другой точки под не-менеджером → 403 FORBIDDEN.
    @Test
    void cashierCannotReadForeignSpotItem() {
        var response = api().withToken(cashier()).get("/inventory/3", 403);

        ProblemAssertions.problem(response, 403, "FORBIDDEN");
    }

    // Covers AC-INV-2: несуществующий предмет → 404 NOT_FOUND.
    @Test
    void unknownItemIsNotFound() {
        var response = api().withToken(manager()).get("/inventory/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/inventory/999999");
    }

    // Covers FR-INV-2: менеджер читает предмет любой точки.
    @Test
    void managerReadsForeignSpotItem() {
        JsonBody body = api().withToken(manager()).getJson("/inventory/3", 200);

        assertThat(body.text("$.typeName")).isEqualTo("Лыжи горные");
        assertThat(body.doubleValue("$.size")).isEqualTo(170.0);
        assertThat(body.text("$.state")).isEqualTo("BOOKED");
        assertThat(body.longValue("$.spotId")).isEqualTo(2L);
        assertThat(body.text("$.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(body.doubleValue("$.price")).isEqualTo(2000.0);
    }

    // Covers §8.4 + OI-7: без InStock/Pricing — null-поля (и они присутствуют), сотрудник → 403.
    @Test
    void itemWithoutPlacementHasNullFields() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (2, 191.0, 'in_transfer', 'good', 0.0) RETURNING id", Long.class);

        JsonBody managerView = api().withToken(manager()).getJson("/inventory/" + inventoryId, 200);
        assertThat(managerView.value("$.spotId")).as("OI-7: нет InStock → spotId = null").isNull();
        assertThat(managerView.value("$.spotAddress")).isNull();
        assertThat(managerView.value("$.price")).as("нет Pricing → price = null").isNull();
        assertThat(managerView.raw()).contains("\"spotId\":null");
        assertThat(managerView.raw()).contains("\"price\":null");

        var cashierView = api().withToken(cashier()).get("/inventory/" + inventoryId, 403);
        ProblemAssertions.problem(cashierView, 403, "FORBIDDEN");
    }

    // Covers OQ-15: Condition = NULL в БД трактуется как GOOD.
    @Test
    void nullConditionIsReportedAsGood() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 192.0, 'available', NULL, 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);

        JsonBody body = api().withToken(cashier()).getJson("/inventory/" + inventoryId, 200);

        assertThat(body.text("$.condition")).as("OQ-15: NULL → GOOD").isEqualTo("GOOD");
        assertThat(body.longValue("$.spotId")).isEqualTo(1L);
    }

    // Covers REQ A-5 / §6.1: карточка предмета требует аутентификации.
    @Test
    void readingRequiresAuthentication() {
        var response = api().get("/inventory/5", 401);

        ProblemAssertions.problem(response, 401, "UNAUTHORIZED");
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}